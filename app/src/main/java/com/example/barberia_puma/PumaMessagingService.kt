package com.example.barberia_puma

import android.content.Context
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.util.UUID

/** Data messages are handled here both in the foreground and in the background. */
class PumaMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        FirebaseAuth.getInstance().currentUser?.uid?.let { registrarDispositivoPuma(this, it, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (!esAvisoReservaParaSesion(message.data, uid)) return
        mostrarNuevaReservaUnaVez(this, uid!!, message.data.getValue("citaId"),
            message.data["titulo"] ?: "Nueva reserva · Barbería Puma",
            message.data["mensaje"] ?: "Tienes una nueva solicitud. Abre la aplicación para aceptarla.")
    }
}

internal fun esAvisoReservaParaSesion(data: Map<String, String>, uid: String?): Boolean =
    !uid.isNullOrBlank() && data["tipo"] == "nueva_reserva" && data["destinatarioUid"] == uid &&
        !data["citaId"].isNullOrBlank()

private fun dispositivoId(context: Context): String {
    val preferences = context.getSharedPreferences("puma_push", Context.MODE_PRIVATE)
    return synchronized(PumaMessagingService::class.java) {
        preferences.getString("dispositivo", null) ?: UUID.randomUUID().toString().also {
            preferences.edit().putString("dispositivo", it).apply()
        }
    }
}

internal fun registrarNotificacionesPuma(context: Context, uid: String) {
    crearCanalCambiosCitas(context)
    FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
        registrarDispositivoPuma(context, uid, token)
    }.addOnFailureListener { Log.w("PumaPush", "No se pudo obtener el registro de notificaciones", it) }
}

private fun registrarDispositivoPuma(context: Context, uid: String, token: String) {
    if (FirebaseAuth.getInstance().currentUser?.uid != uid) return
    FirebaseFirestore.getInstance().collection("usuarios").document(uid)
        .collection("dispositivos").document(dispositivoId(context)).set(mapOf(
            "token" to token, "plataforma" to "android", "actualizadoEn" to FieldValue.serverTimestamp()
        )).addOnFailureListener { Log.w("PumaPush", "No se pudo registrar este dispositivo", it) }
}

internal fun desvincularNotificacionesPuma(context: Context) =
    FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
        FirebaseFirestore.getInstance().collection("usuarios").document(uid)
            .collection("dispositivos").document(dispositivoId(context)).delete()
    }
