package com.example.barberia_puma

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.Intent
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class ClientReminderTest {
    private val context: Context by lazy {
        val prefix = "test-reminders-${UUID.randomUUID()}-"
        object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = super.getSharedPreferences(prefix + name, mode)
        }
    }
    private fun appointment() = CitaBarberia(id = "test-reminder-${UUID.randomUUID()}", clienteUid = "test-reminder-client",
        servicioNombre = "Corte clásico", barberoNombre = "Barbero de prueba", fecha = "30/11/2026", hora = "15:00",
        estado = "confirmada", inicioMillis = System.currentTimeMillis() + 3L * 24 * 60 * 60 * 1000)
    private fun pending(cita: CitaBarberia, index: Int) = PendingIntent.getBroadcast(context, cita.id.hashCode() * 31 + index,
        Intent(context, AppointmentReminderReceiver::class.java).setData(Uri.parse("puma://recordatorio/${cita.id}/$index")),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

    @Test fun repeatSynchronizationDoesNotReplaceTheSameAlarmsAndCancellationClearsThem() {
        val cita = appointment()
        try {
            programarRecordatoriosCita(context, cita)
            val first = pending(cita, 0)
            assertNotNull(first)
            assertNotNull(pending(cita, 1))
            programarRecordatoriosCita(context, cita)
            assertEquals(first, pending(cita, 0))
            cancelarRecordatoriosCita(context, cita.id)
            assertNull(pending(cita, 0))
            assertNull(pending(cita, 1))
            assertFalse(context.getSharedPreferences(PREF_RECORDATORIOS, Context.MODE_PRIVATE).contains(cita.id))
        } finally { cancelarRecordatoriosCita(context, cita.id) }
    }

    @Test fun oldAlarmCannotEraseNewlyRescheduledReminders() {
        val original = appointment()
        val updated = original.copy(inicioMillis = original.inicioMillis + 60 * 60_000)
        try {
            programarRecordatoriosCita(context, original)
            programarRecordatoriosCita(context, updated)
            assertFalse(recordatorioGuardadoCoincide(context, original.id, original.clienteUid, original.inicioMillis))
            cancelarRecordatorioSiCoincide(context, original.id, original.clienteUid, original.inicioMillis)
            assertTrue(recordatorioGuardadoCoincide(context, updated.id, updated.clienteUid, updated.inicioMillis))
            assertNotNull(pending(updated, 1))
        } finally { cancelarRecordatoriosCita(context, original.id) }
    }

    @Test fun aReminderHasSoundServiceAndDateAndIsNotShownTwice() {
        val cita = appointment()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        try {
            assertTrue(publicarRecordatorioCliente(context, cita, 1))
            assertFalse(publicarRecordatorioCliente(context, cita, 1))
            val manager = context.getSystemService(NotificationManager::class.java)
            val notification = manager.activeNotifications.single { it.id == cita.id.hashCode() * 31 + 1 }.notification
            assertTrue(notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("Corte clásico"))
            assertTrue(notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("3:00 PM"))
            assertNotNull(notification.contentIntent)
            assertNotNull(manager.getNotificationChannel(notification.channelId).sound)
            assertTrue(manager.getNotificationChannel(notification.channelId).shouldVibrate())
            assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED, context.checkSelfPermission(android.Manifest.permission.VIBRATE))
        } finally {
            cancelarRecordatoriosCita(context, cita.id)
            context.getSharedPreferences("recordatorios_enviados_${cita.clienteUid}", Context.MODE_PRIVATE)
                .edit().remove("${cita.id}|${cita.inicioMillis}|1").commit()
        }
    }

    @Test fun aShortNoticeAppointmentHasItsOwnCancelableAlarm() {
        val cita = appointment().copy(inicioMillis = System.currentTimeMillis() + 45 * 60_000)
        try {
            programarRecordatoriosCita(context, cita)
            assertNull(pending(cita, 0))
            assertNull(pending(cita, 1))
            assertNotNull(pending(cita, 2))
            cancelarRecordatoriosCita(context, cita.id)
            assertNull(pending(cita, 2))
        } finally { cancelarRecordatoriosCita(context, cita.id) }
    }

    @Test fun remindersSurviveSameAccountResumeAndAreRemovedForAnotherAccount() {
        val cita = appointment()
        try {
            programarRecordatoriosCita(context, cita)
            limpiarRecordatoriosDeOtrasSesiones(context, cita.clienteUid)
            assertTrue(recordatorioGuardadoCoincide(context, cita.id, cita.clienteUid, cita.inicioMillis))
            limpiarRecordatoriosDeOtrasSesiones(context, "otra-cuenta-de-prueba")
            assertFalse(recordatorioGuardadoCoincide(context, cita.id, cita.clienteUid, cita.inicioMillis))
            assertNull(pending(cita, 0))
        } finally { cancelarRecordatoriosCita(context, cita.id) }
    }
}
