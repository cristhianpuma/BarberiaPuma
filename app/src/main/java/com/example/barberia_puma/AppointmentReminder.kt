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
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

private const val CANAL_CITAS = "recordatorios_citas"

fun programarRecordatoriosCita(context: Context, cita: CitaBarberia) {
    if (cita.inicioMillis <= System.currentTimeMillis() || cita.estado != "confirmada") return
    val alarmas = listOf(
        24L * 60L * 60L * 1000L to "Tu cita es mañana",
        60L * 60L * 1000L to "Tu cita es en 1 hora"
    )
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarmas.forEachIndexed { indice, (anticipacion, titulo) ->
        val momento = cita.inicioMillis - anticipacion
        if (momento <= System.currentTimeMillis()) return@forEachIndexed
        val intent = Intent(context, AppointmentReminderReceiver::class.java).apply {
            putExtra("titulo", titulo)
            putExtra("detalle", "${cita.corteNombre.ifBlank { cita.servicioNombre }} con ${cita.barberoNombre}, ${cita.fecha} a las ${horaParaMostrar(cita.horaVisible, cita.hora)}")
            putExtra("notificacionId", (cita.id.hashCode() * 31) + indice)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            (cita.id.hashCode() * 31) + indice,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, momento, pending)
    }
}

class AppointmentReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CANAL_CITAS, "Recordatorios de citas", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val abrir = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificacion = NotificationCompat.Builder(context, CANAL_CITAS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(intent.getStringExtra("titulo") ?: "Recordatorio de cita")
            .setContentText(intent.getStringExtra("detalle").orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(intent.getStringExtra("detalle").orEmpty()))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(abrir)
            .build()
        NotificationManagerCompat.from(context)
            .notify(intent.getIntExtra("notificacionId", 1), notificacion)
    }
}
