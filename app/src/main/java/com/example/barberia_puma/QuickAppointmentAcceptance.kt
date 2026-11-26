package com.example.barberia_puma

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.Date

/** Both the home action and Agenda use this transaction and its conflict checks. */
internal fun aceptarReservaBarbero(database: FirebaseFirestore, cita: CitaBarberia,
    barberoUid: String, barberoNombre: String, barberoCorreo: String,
    resultado: (Boolean, String) -> Unit) {
    val citaRef = database.collection("citas").document(cita.id)
        database.runTransaction { transaccion ->
            val citaActual = transaccion.get(citaRef)
            check(citaActual.exists()) { "CITA_NO_EXISTE" }
            check(citaActual.getString("estado") == "pendiente") { "CITA_CAMBIO" }

            val barberoAsignado = citaActual.getString("barberoUid").orEmpty()
            check(barberoAsignado.isBlank() || barberoAsignado == barberoUid) { "OTRO_BARBERO" }

            val clienteUid = citaActual.getString("clienteUid").orEmpty()
            check(clienteUid.isNotBlank()) { "CLIENTE_INVALIDO" }

            val horario = horarioDesdeDatos(transaccion.get(database.collection("configuracion").document("horarios")).data)
            val duracion = citaActual.getLong("duracionMinutos") ?: cita.duracionMinutos
            check(duracion in 15L..105L && duracion % 15L == 0L) { "DURACION_INVALIDA" }

            val fechaGuardada = citaActual.getString("fecha").orEmpty().trim()
            val horaGuardada = citaActual.getString("hora").orEmpty().trim()
            val inicioTexto = fechaHora(fechaGuardada, horaGuardada)
            val inicioTimestamp = citaActual.getTimestamp("inicio")?.toDate()
            if (inicioTexto != null && inicioTimestamp != null) {
                check(kotlin.math.abs(inicioTexto.time - inicioTimestamp.time) < 60_000L) { "FECHA_INCONSISTENTE" }
            }
            val inicio = inicioTexto ?: inicioTimestamp
            check(inicio != null) { "FECHA_INVALIDA" }

            val fechaInterna = fechaEnLima(inicio)
            val horaInterna = horaEnLima(inicio)
            check(esHoraEnIntervalo15(horaInterna) && inicio.time % 60_000L == 0L) { "INTERVALO_INVALIDO" }
            check(inicio.after(Date())) { "FECHA_PASADA" }
            check(diaSemanaEnLima(inicio) in horario.diasAbiertos) { "DIA_CERRADO" }
            check(
                citaCabeEnHorario(
                    horaInicio = horaInterna,
                    duracionMinutos = duracion,
                    apertura = horario.apertura,
                    cierre = horario.cierre
                )
            ) { "FUERA_HORARIO" }

            val fin = Date(inicio.time + duracion * 60_000L)
            val slotsEsperados = construirSlots(barberoUid, inicio, duracion)
            check(slotsEsperados.size == (duracion / 15L).toInt()) { "SLOTS_INVALIDOS" }
            val slotsAnteriores = (citaActual.get("slotIds") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val todosLosSlots = (slotsEsperados + slotsAnteriores).distinct()
            val referencias = todosLosSlots.associateWith { slotId ->
                database.collection("disponibilidad").document(slotId)
            }
            val documentos = referencias.mapValues { (_, referencia) -> transaccion.get(referencia) }

            val existeCruce = slotsEsperados.any { slotId ->
                val documento = documentos.getValue(slotId)
                documento.exists() &&
                    documento.getBoolean("activo") != false &&
                    documento.getString("citaId") != cita.id
            }
            check(!existeCruce) { "HORARIO_OCUPADO" }

            slotsAnteriores.filter { it !in slotsEsperados }.forEach { slotId ->
                val documento = documentos[slotId]
                if (documento != null && documento.exists() && documento.getString("citaId") == cita.id) {
                    transaccion.set(
                        referencias.getValue(slotId),
                        mapOf(
                            "activo" to false,
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
            }
            slotsEsperados.forEachIndexed { indice, slotId ->
                transaccion.set(
                    referencias.getValue(slotId),
                    mapOf(
                        "barberoUid" to barberoUid,
                        "citaId" to cita.id,
                        "reservadoPor" to clienteUid,
                        "inicioSlot" to Timestamp(Date(inicio.time + indice * 15L * 60_000L)),
                        "activo" to true,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                )
            }
            transaccion.update(
                citaRef,
                mapOf(
                    "estado" to "confirmada",
                    "barberoUid" to barberoUid,
                    "barberoNombre" to barberoNombre,
                    "barberoCorreo" to barberoCorreo,
                    "fecha" to fechaInterna,
                    "hora" to horaInterna,
                    "horaVisible" to horaParaMostrar("", horaInterna),
                    "inicio" to Timestamp(inicio),
                    "fin" to Timestamp(fin),
                    "duracionMinutos" to duracion,
                    "slotIds" to slotsEsperados,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                )
            )

        }.addOnSuccessListener { resultado(true, "Reserva aceptada. La cita ya está confirmada en tu agenda.") }
            .addOnFailureListener { resultado(false, mensajeErrorAceptarCita(it)) }
}

internal fun solicitudesPendientes(citas: List<CitaBarberia>, barberoUid: String, ahora: Long): List<CitaBarberia> =
    citas.filter { it.barberoUid == barberoUid && it.estado == "pendiente" && !esCitaHistorica(it, ahora) }
        .sortedWith(compareBy<CitaBarberia> { it.inicioMillis.takeIf { time -> time > 0L } ?: Long.MAX_VALUE }.thenBy { it.id })
