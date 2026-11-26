package com.example.barberia_puma

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

private const val CANAL_CITAS = "recordatorios_citas"
internal const val PREF_RECORDATORIOS = "recordatorios_citas_guardados"
internal fun etiquetaRecordatorioCita(id: String) = "recordatorio-cita:$id"

@Synchronized
fun cancelarRecordatoriosCita(context: Context, id: String) {
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    repeat(3) { indice ->
        val intent = Intent(context, AppointmentReminderReceiver::class.java).setData(Uri.parse("puma://recordatorio/$id/$indice"))
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        listOf(intent, Intent(context, AppointmentReminderReceiver::class.java)).forEach { target ->
            PendingIntent.getBroadcast(context, id.hashCode() * 31 + indice, target, flags)?.let {
                manager.cancel(it); it.cancel()
            }
        }
        NotificationManagerCompat.from(context).cancel(id.hashCode() * 31 + indice)
    }
    WorkManager.getInstance(context).cancelAllWorkByTag(etiquetaRecordatorioCita(id))
    context.getSharedPreferences(PREF_RECORDATORIOS, Context.MODE_PRIVATE).edit().remove(id).apply()
}

fun limpiarRecordatoriosDeOtrasSesiones(context: Context, uid: String?) {
    context.getSharedPreferences(PREF_RECORDATORIOS, Context.MODE_PRIVATE).all.forEach { (id, valor) ->
        val anterior = runCatching { JSONObject(valor as String).getString("clienteUid") }.getOrNull()
        if (uid == null || anterior != uid) {
            cancelarRecordatoriosCita(context, id)
            if (!anterior.isNullOrBlank()) cancelarRevisionDeCita(context, anterior, id)
        }
    }
}

fun sincronizarRecordatoriosCitas(context: Context, citas: List<CitaBarberia>) {
    val futuras = citas.filter { it.estado == "confirmada" && it.inicioMillis > System.currentTimeMillis() }
    val guardadas = context.getSharedPreferences(PREF_RECORDATORIOS, Context.MODE_PRIVATE).all.keys.toSet()
    (guardadas - futuras.map { it.id }.toSet()).forEach { cancelarRecordatoriosCita(context, it) }
    futuras.forEach {
        programarRecordatoriosCita(context, it)
        programarRevisionDeCita(context, it.clienteUid, it.id)
    }
}

@Synchronized
fun programarRecordatoriosCita(context: Context, cita: CitaBarberia, detalle: String? = null, forzar: Boolean = false) {
    if (cita.inicioMillis <= System.currentTimeMillis() || cita.estado != "confirmada" || cita.clienteUid.isBlank()) {
        cancelarRecordatoriosCita(context, cita.id); return
    }
    val preferencias = context.getSharedPreferences(PREF_RECORDATORIOS, Context.MODE_PRIVATE)
    val texto = detalle ?: detalleRecordatorioCliente(cita)
    val previo = runCatching { JSONObject(preferencias.getString(cita.id, "")!!) }.getOrNull()
    if (!forzar && previo?.optInt("version") == 2 && previo.optLong("inicio") == cita.inicioMillis &&
        previo.optString("clienteUid") == cita.clienteUid && previo.optString("detalle") == texto) return
    cancelarRecordatoriosCita(context, cita.id)
    preferencias.edit().putString(cita.id, JSONObject().put("version", 2).put("inicio", cita.inicioMillis)
        .put("clienteUid", cita.clienteUid).put("detalle", texto).toString()).apply()
    val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    planRecordatoriosCliente(cita.inicioMillis, System.currentTimeMillis()).forEach { aviso ->
        val intent = Intent(context, AppointmentReminderReceiver::class.java).apply {
            data = Uri.parse("puma://recordatorio/${cita.id}/${aviso.indice}")
            putExtra("citaId", cita.id); putExtra("inicio", cita.inicioMillis)
            putExtra("clienteUid", cita.clienteUid); putExtra("indice", aviso.indice)
        }
        val pending = PendingIntent.getBroadcast(context, cita.id.hashCode() * 31 + aviso.indice, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, aviso.instante, pending)
    }
}

@Synchronized
internal fun recordatorioGuardadoCoincide(context: Context, id: String, uid: String, inicio: Long): Boolean {
    val record = runCatching { JSONObject(context.getSharedPreferences(PREF_RECORDATORIOS, Context.MODE_PRIVATE).getString(id, "")!!) }.getOrNull()
    return record?.optString("clienteUid") == uid && record.optLong("inicio") == inicio
}

@Synchronized
internal fun cancelarRecordatorioSiCoincide(context: Context, id: String, uid: String, inicio: Long) {
    if (recordatorioGuardadoCoincide(context, id, uid, inicio)) cancelarRecordatoriosCita(context, id)
}

internal fun DocumentSnapshot.citaParaRecordatorio(): CitaBarberia = CitaBarberia(
    id = id, clienteUid = getString("clienteUid").orEmpty(), estado = getString("estado").orEmpty(),
    servicioNombre = getString("servicioNombre").orEmpty(), corteNombre = getString("corteNombre").orEmpty(),
    barberoNombre = getString("barberoNombre").orEmpty(), fecha = getString("fecha").orEmpty(),
    hora = getString("hora").orEmpty(), horaVisible = getString("horaVisible").orEmpty(),
    inicioMillis = getTimestamp("inicio")?.toDate()?.time ?: fechaHora(getString("fecha").orEmpty(), getString("hora").orEmpty())?.time ?: 0L
)

/** Shared by the alarm and its network retry. A stale alarm must never cancel newer reminders. */
internal fun procesarCitaParaRecordatorio(context: Context, cita: CitaBarberia?, id: String, uid: String, inicio: Long, indice: Int) {
    if (FirebaseAuth.getInstance().currentUser?.uid != uid || !recordatorioGuardadoCoincide(context, id, uid, inicio)) return
    if (cita != null && recordatorioClienteVigente(cita, uid, inicio, System.currentTimeMillis())) {
        publicarRecordatorioCliente(context, cita, indice)
    } else if (cita != null && cita.clienteUid == uid && cita.estado == "confirmada" && cita.inicioMillis > System.currentTimeMillis()) {
        programarRecordatoriosCita(context, cita)
    } else cancelarRecordatorioSiCoincide(context, id, uid, inicio)
}

class AppointmentReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("citaId") ?: return
        val uid = intent.getStringExtra("clienteUid") ?: return
        val inicio = intent.getLongExtra("inicio", 0)
        val indice = intent.getIntExtra("indice", intent.data?.lastPathSegment?.toIntOrNull() ?: 0)
        if (indice !in 0..2 || FirebaseAuth.getInstance().currentUser?.uid != uid || !recordatorioGuardadoCoincide(context, id, uid, inicio)) return
        val pending = goAsync()
        val done = AtomicBoolean(false)
        val handler = Handler(Looper.getMainLooper())
        val limit = Runnable {
            if (done.compareAndSet(false, true)) {
                encolarReintentoRecordatorio(context, id, uid, inicio, indice)
                pending.finish()
            }
        }
        handler.postDelayed(limit, 8000)
        FirebaseFirestore.getInstance().collection("citas").document(id).get(Source.SERVER).addOnCompleteListener { task ->
            if (!done.compareAndSet(false, true)) return@addOnCompleteListener
            handler.removeCallbacks(limit)
            try {
                if (task.isSuccessful) {
                    val snapshot = task.result
                    procesarCitaParaRecordatorio(context, snapshot.takeIf { it.exists() }?.citaParaRecordatorio(), id, uid, inicio, indice)
                } else encolarReintentoRecordatorio(context, id, uid, inicio, indice)
            } finally { pending.finish() }
        }
    }
}

@Synchronized
internal fun publicarRecordatorioCliente(context: Context, cita: CitaBarberia, indice: Int): Boolean {
    val preferencias = context.getSharedPreferences("recordatorios_enviados_${cita.clienteUid}", Context.MODE_PRIVATE)
    val clave = "${cita.id}|${cita.inicioMillis}|$indice"
    if (preferencias.getBoolean(clave, false)) return false
    val manager = context.getSystemService(NotificationManager::class.java)
    val sonido = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
        NotificationChannel(CANAL_CITAS, "Recordatorios de citas", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisos antes de tus citas confirmadas en Barbería Puma"
            enableVibration(true); setSound(sonido, null)
        })
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    val id = cita.id.hashCode() * 31 + indice
    val abrir = PendingIntent.getActivity(context, id,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP).setData(Uri.parse("puma://cita/${cita.id}")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val detalle = detalleRecordatorioCliente(cita)
    val notification = NotificationCompat.Builder(context, CANAL_CITAS).setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("Recordatorio de tu cita · Barbería Puma").setContentText(detalle)
        .setStyle(NotificationCompat.BigTextStyle().bigText(detalle)).setPriority(NotificationCompat.PRIORITY_HIGH)
        .setSound(sonido).setVibrate(longArrayOf(0, 300, 180, 300)).setOnlyAlertOnce(true)
        .setContentIntent(abrir).setAutoCancel(true).build()
    NotificationManagerCompat.from(context).notify(id, notification)
    preferencias.edit().putBoolean(clave, true).apply()
    return true
}

class RestoreAppointmentRemindersReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        limpiarRecordatoriosDeOtrasSesiones(context, uid)
        context.getSharedPreferences(PREF_RECORDATORIOS, Context.MODE_PRIVATE).all.forEach { (id, value) ->
            runCatching {
                val data = JSONObject(value as String)
                programarRecordatoriosCita(context, CitaBarberia(id = id, estado = "confirmada",
                    inicioMillis = data.getLong("inicio"), clienteUid = data.getString("clienteUid")),
                    detalle = data.getString("detalle"), forzar = true)
                programarRevisionDeCita(context, data.getString("clienteUid"), id)
            }
        }
    }
}