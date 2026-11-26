package com.example.barberia_puma

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PumaNotificationTest {
    @Test fun reservationSoundsOnceAndOpensTheApplication() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        val uid = "test-notifications"
        val id = "test-reservation-sound"
        val preferences = context.getSharedPreferences("avisos_reserva_$uid", Context.MODE_PRIVATE)
        val manager = context.getSystemService(NotificationManager::class.java)
        preferences.edit().clear().commit()
        try {
            mostrarNuevaReservaUnaVez(context, uid, id, "Nueva reserva de prueba", "Primer aviso")
            mostrarNuevaReservaUnaVez(context, uid, id, "Aviso repetido", "Segundo aviso")
            val notification = manager.activeNotifications.single { it.id == id.hashCode() }.notification
            assertEquals("Primer aviso", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
            assertNotNull(notification.contentIntent)
            val channel = manager.getNotificationChannel(notification.channelId)
            assertNotNull(channel.sound)
            assertTrue(channel.shouldVibrate())
            assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        } finally {
            manager.cancel(id.hashCode())
            preferences.edit().clear().commit()
        }
    }
}
