package com.example.barberia_puma

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.firestore.FirebaseFirestore

private const val CANAL_CAMBIOS_CITAS = "cambios_citas_sonoros"

@Composable
fun AppointmentChangeNotificationListener(uid: String, esBarbero: Boolean) {
    val context = LocalContext.current.applicationContext
    DisposableEffect(uid, esBarbero) {
        if (uid.isBlank()) return@DisposableEffect onDispose { }
        val campo = if (esBarbero) "barberoUid" else "clienteUid"
        val preferencias = context.getSharedPreferences("estados_citas_$uid", Context.MODE_PRIVATE)
        val listener = FirebaseFirestore.getInstance().collection("citas")
            .whereEqualTo(campo, uid)
            .addSnapshotListener { resultado, _ ->
                resultado?.documents?.forEach { documento ->
                    val estado = documento.getString("estado") ?: "pendiente"
                    val inicio = documento.getTimestamp("inicio")?.toDate()?.time ?: 0L
                    val fecha = documento.getString("fecha").orEmpty()
                    val hora = horaParaMostrar(
                        documento.getString("horaVisible").orEmpty(),
                        documento.getString("hora").orEmpty()
                    )
                    val corte = documento.getString("corteNombre")
                        ?.takeIf { it.isNotBlank() }
                        ?: documento.getString("servicioNombre").orEmpty()
                    val cliente = documento.getString("clienteNombre").orEmpty()
                    val barbero = documento.getString("barberoNombre").orEmpty()
                    val clave = "cita_${documento.id}"
                    val anterior = preferencias.getString(clave, null)
                    val actual = "$estado|$inicio|$fecha|$hora"
                    val creado = documento.getTimestamp("creadoEn")?.toDate()?.time ?: 0L

                    if (anterior == null) {
                        val esReservaReciente = esBarbero && estado == "pendiente" &&
                            creado > 0L && System.currentTimeMillis() - creado < 5L * 60L * 1000L
                        if (esReservaReciente) {
                            mostrarNuevaReservaUnaVez(
                                context,
                                uid,
                                documento.id,
                                "Nueva cita reservada",
                                "$cliente solicitó $corte para $fecha a las $hora."
                            )
                        }
                    } else if (anterior != actual) {
                        val partes = anterior.split("|")
                        val estadoAnterior = partes.getOrNull(0).orEmpty()
                        val inicioAnterior = partes.getOrNull(1)?.toLongOrNull() ?: 0L
                        val horarioCambio = inicioAnterior > 0L && inicio > 0L && inicioAnterior != inicio
                        when {
                            !esBarbero && estado == "confirmada" && estadoAnterior != "confirmada" ->
                                avisarConfirmacionDeCita(context, uid, documento.id, corte, barbero, fecha, hora)
                            !esBarbero && estado in setOf("rechazada", "cancelada") && estadoAnterior != estado ->
                                mostrarNotificacionCita(context, "Cita cancelada", "Tu cita de $corte fue ${if (estado == "rechazada") "rechazada" else "cancelada"}.", documento.id.hashCode())
                            !esBarbero && horarioCambio ->
                                mostrarNotificacionCita(context, "Cita reprogramada", "Tu cita de $corte cambió al $fecha a las $hora.", documento.id.hashCode())
                            esBarbero && estado == "cancelada" && estadoAnterior != "cancelada" ->
                                mostrarNotificacionCita(context, "Cita cancelada por el cliente", "$cliente canceló la cita de $corte.", documento.id.hashCode())
                            esBarbero && horarioCambio ->
                                mostrarNotificacionCita(context, "Cita reprogramada", "La cita de $cliente cambió al $fecha a las $hora.", documento.id.hashCode())
                        }
                    }
                    preferencias.edit().putString(clave, actual).apply()
                }
            }
        onDispose { listener.remove() }
    }
}

internal fun crearCanalCambiosCitas(context: Context) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val sonido = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(CANAL_CAMBIOS_CITAS, "Cambios y reservas de citas", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisos sonoros cuando una cita se reserva, acepta, cancela o reprograma"
                enableVibration(true)
                setSound(sonido, null)
            }
        )
    }
}

internal fun mostrarNuevaReservaUnaVez(context: Context, uid: String, citaId: String, titulo: String, mensaje: String) {
    synchronized(PumaMessagingService::class.java) {
        val preferences = context.getSharedPreferences("avisos_reserva_$uid", Context.MODE_PRIVATE)
        if (preferences.getBoolean(citaId, false)) return
        if (mostrarNotificacionCita(context, titulo, mensaje, citaId.hashCode())) {
            preferences.edit().putBoolean(citaId, true).apply()
        }
    }
}

internal fun mostrarNotificacionCita(context: Context, titulo: String, mensaje: String, id: Int): Boolean {
    crearCanalCambiosCitas(context)
    val sonido = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    val abrir = PendingIntent.getActivity(
        context,
        id,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notificacion = NotificationCompat.Builder(context, CANAL_CAMBIOS_CITAS)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(titulo)
        .setContentText(mensaje)
        .setStyle(NotificationCompat.BigTextStyle().bigText(mensaje))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setSound(sonido)
        .setVibrate(longArrayOf(0, 300, 180, 300))
        .setOnlyAlertOnce(true)
        .setAutoCancel(true)
        .setContentIntent(abrir)
        .build()
    NotificationManagerCompat.from(context).notify(id, notificacion)
    return true
}
