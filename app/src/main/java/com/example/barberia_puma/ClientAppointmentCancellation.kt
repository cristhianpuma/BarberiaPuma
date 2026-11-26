package com.example.barberia_puma

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/** Cancellation and release of all occupied intervals commit together, never as separate requests. */
internal fun cancelarReservaCliente(database: FirebaseFirestore, citaId: String, uid: String,
    resultado: (Boolean, String) -> Unit) {
    val reference = database.collection("citas").document(citaId)
    database.runTransaction { transaction ->
        val current = transaction.get(reference)
        check(current.exists()) { "La cita ya no existe." }
        check(current.getString("clienteUid") == uid) { "No puedes cancelar esta cita." }
        if (current.getString("estado") == "cancelada") return@runTransaction
        check(current.getString("estado") in setOf("pendiente", "confirmada")) { "La cita ya cambió de estado." }
        val slots = (current.get("slotIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty().distinct()
        val references = slots.associateWith { database.collection("disponibilidad").document(it) }
        val documents = references.mapValues { (_, ref) -> transaction.get(ref) }
        check(documents.values.all { it.exists() && it.getString("citaId") == citaId }) {
            "No se pudo verificar el horario de esta cita. Vuelve a intentarlo."
        }
        transaction.update(reference, mapOf("estado" to "cancelada", "actualizadoEn" to FieldValue.serverTimestamp()))
        slots.forEach { slot ->
            transaction.set(references.getValue(slot), mapOf("activo" to false,
                "actualizadoEn" to FieldValue.serverTimestamp()), SetOptions.merge())
        }
    }.addOnSuccessListener { resultado(true, "Cita cancelada. El horario ya está disponible para otra reserva.") }
        .addOnFailureListener { resultado(false, "No se pudo cancelar la cita. Revisa tu conexión y vuelve a intentarlo.") }
}
