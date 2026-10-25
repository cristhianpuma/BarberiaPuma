package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import java.util.Date

data class CitaBarberia(
    val id: String = "",
    val clienteUid: String = "",
    val clienteNombre: String = "",
    val clienteCorreo: String = "",
    val servicioNombre: String = "",
    val corteNombre: String = "",
    val fecha: String = "",
    val hora: String = "",
    val horaVisible: String = "",
    val creadoEnMillis: Long = 0L,
    val inicioMillis: Long = 0L,
    val duracionMinutos: Long = 30L,
    val slotIds: List<String> = emptyList(),
    val estado: String = "pendiente",
    val barberoUid: String = "",
    val barberoNombre: String = "",
    val barberoCorreo: String = ""
)

@Composable
fun AppointmentManagementScreen(volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var citas by remember { mutableStateOf(emptyList<CitaBarberia>()) }
    var cargando by remember { mutableStateOf(true) }
    var mensaje by remember { mutableStateOf("") }
    var barberos by remember { mutableStateOf(emptyList<UsuarioBarberia>()) }
    var procesandoId by remember { mutableStateOf<String?>(null) }
    var citaPendienteCancelar by remember { mutableStateOf<CitaBarberia?>(null) }

    citaPendienteCancelar?.let { cita ->
        AlertDialog(
            onDismissRequest = { if (procesandoId == null) citaPendienteCancelar = null },
            title = { Text("Cancelar cita") },
            text = { Text("¿Confirmas que deseas cancelar la cita de ${cita.clienteNombre}?") },
            confirmButton = {
                TextButton(
                    enabled = procesandoId == null,
                    onClick = {
                        citaPendienteCancelar = null
                        cancelarCitaSegura(database, cita) { exito, detalle ->
                            procesandoId = null
                            mensaje = detalle
                        }.also { procesandoId = cita.id }
                    }
                ) { Text("Sí, cancelar") }
            },
            dismissButton = {
                TextButton(enabled = procesandoId == null, onClick = { citaPendienteCancelar = null }) {
                    Text("Volver")
                }
            }
        )
    }

    DisposableEffect(Unit) {
        val listener = database.collection("citas")
            .addSnapshotListener { resultado, error ->
                if (error != null) {
                    mensaje = "No se pudieron cargar las citas."
                    cargando = false
                    return@addSnapshotListener
                }
                citas = resultado?.documents?.map { documento ->
                    CitaBarberia(
                        id = documento.id,
                        clienteUid = documento.getString("clienteUid").orEmpty(),
                        clienteNombre = documento.getString("clienteNombre").orEmpty(),
                        clienteCorreo = documento.getString("clienteCorreo").orEmpty(),
                        servicioNombre = documento.getString("servicioNombre").orEmpty(),
                        corteNombre = documento.getString("corteNombre").orEmpty(),
                        fecha = documento.getString("fecha").orEmpty(),
                        hora = documento.getString("hora").orEmpty(),
                        horaVisible = documento.getString("horaVisible").orEmpty(),
                        creadoEnMillis = documento.getTimestamp("creadoEn")?.toDate()?.time ?: 0L,
                        inicioMillis = documento.getTimestamp("inicio")?.toDate()?.time ?: 0L,
                        duracionMinutos = documento.getLong("duracionMinutos") ?: 30L,
                        slotIds = (documento.get("slotIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        estado = documento.getString("estado") ?: "pendiente"
                        ,barberoUid = documento.getString("barberoUid").orEmpty()
                        ,barberoNombre = documento.getString("barberoNombre").orEmpty()
                        ,barberoCorreo = documento.getString("barberoCorreo").orEmpty()
                    )
                }?.sortedWith(
                    compareBy<CitaBarberia> { if (it.inicioMillis > 0L) 0 else 1 }
                        .thenBy { it.inicioMillis }
                ).orEmpty()
                cargando = false
                mensaje = ""
            }
        onDispose { listener.remove() }
    }

    fun asignarYConfirmar(cita: CitaBarberia, barbero: UsuarioBarberia) {
        if (procesandoId != null) return
        val citaRef = database.collection("citas").document(cita.id)
        procesandoId = cita.id
        database.runTransaction { transaccion ->
            val citaActual = transaccion.get(citaRef)
            check(citaActual.exists()) { "CITA_NO_EXISTE" }
            check(citaActual.getString("estado") in listOf("pendiente", "confirmada")) { "CITA_CAMBIO" }
            val inicio = citaActual.getTimestamp("inicio")?.toDate()
                ?: fechaHora(citaActual.getString("fecha").orEmpty(), citaActual.getString("hora").orEmpty())
            check(inicio != null) { "FECHA_INVALIDA" }
            check(inicio.after(Date())) { "FECHA_PASADA" }
            val duracion = citaActual.getLong("duracionMinutos") ?: 30L
            check(duracion in 30L..105L && duracion % 15L == 0L) { "DURACION_INVALIDA" }
            val clienteUid = citaActual.getString("clienteUid").orEmpty()
            check(clienteUid.isNotBlank()) { "CLIENTE_INVALIDO" }
            val slotsActuales = (citaActual.get("slotIds") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val nuevosSlots = construirSlots(barbero.uid, inicio, duracion)
            val todosLosSlots = (nuevosSlots + slotsActuales).distinct()
            val referencias = todosLosSlots.associateWith { slotId ->
                database.collection("disponibilidad").document(slotId)
            }
            val documentos = referencias.mapValues { (_, referencia) -> transaccion.get(referencia) }
            val existeCruce = nuevosSlots.any { slotId ->
                val documento = documentos.getValue(slotId)
                documento.exists() && documento.getBoolean("activo") != false && documento.getString("citaId") != cita.id
            }
            check(!existeCruce) { "HORARIO_OCUPADO" }

            slotsActuales.filter { it !in nuevosSlots }.forEach { slotId ->
                val documento = documentos.getValue(slotId)
                if (documento.exists() && documento.getString("citaId") == cita.id) {
                    transaccion.set(
                        referencias.getValue(slotId),
                        mapOf("activo" to false, "actualizadoEn" to FieldValue.serverTimestamp()),
                        SetOptions.merge()
                    )
                }
            }
            nuevosSlots.forEachIndexed { indice, slotId ->
                transaccion.set(
                    referencias.getValue(slotId),
                    mapOf(
                        "barberoUid" to barbero.uid,
                        "citaId" to cita.id,
                        "reservadoPor" to clienteUid,
                        "inicioSlot" to com.google.firebase.Timestamp(Date(inicio.time + indice * 15L * 60_000L)),
                        "activo" to true,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                )
            }
            transaccion.update(
                citaRef,
                mapOf(
                    "estado" to "confirmada",
                    "barberoUid" to barbero.uid,
                    "barberoNombre" to barbero.nombre,
                    "barberoCorreo" to barbero.correo,
                    "fecha" to fechaEnLima(inicio),
                    "hora" to horaEnLima(inicio),
                    "horaVisible" to horaParaMostrar("", horaEnLima(inicio)),
                    "inicio" to com.google.firebase.Timestamp(inicio),
                    "fin" to com.google.firebase.Timestamp(Date(inicio.time + duracion * 60_000L)),
                    "duracionMinutos" to duracion,
                    "slotIds" to nuevosSlots,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                )
            )
        }.addOnSuccessListener {
            procesandoId = null
            mensaje = "Cita confirmada con ${barbero.nombre}."
        }.addOnFailureListener { error ->
            procesandoId = null
            val detalle = error.message.orEmpty()
            mensaje = when {
                "HORARIO_OCUPADO" in detalle -> "${barbero.nombre} ya tiene una cita que se cruza con este horario."
                "FECHA_INVALIDA" in detalle -> "Esta cita antigua no tiene una fecha y hora válidas."
                "FECHA_PASADA" in detalle -> "La fecha y hora de esta cita ya pasaron."
                "DURACION_INVALIDA" in detalle -> "La duración de esta cita no es válida."
                "CITA_CAMBIO" in detalle || "CITA_NO_EXISTE" in detalle -> "La cita cambió. Actualiza la lista e inténtalo nuevamente."
                else -> "No se pudo confirmar la cita. Revisa la conexión e inténtalo nuevamente."
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = database.collection("usuarios").addSnapshotListener { resultado, _ ->
            barberos = resultado?.documents?.mapNotNull { d ->
                val activo = d.getBoolean("activo") ?: false
                val rol = d.getString("rol").orEmpty()
                if ((rol == "barbero" && activo) || rol == "dueno") UsuarioBarberia(
                    uid = d.id,
                    nombre = d.getString("nombre").orEmpty(),
                    correo = d.getString("correo").orEmpty(),
                    rol = rol,
                    activo = true
                ) else null
            }.orEmpty()
        }
        onDispose { listener.remove() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver al panel", color = Color(0xFFD4AF37)) }
            Text("Administrar citas", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Consulta y actualiza las reservas.", color = Color.LightGray)
            Spacer(Modifier.height(12.dp))
        }
        if (cargando) {
            item { Column(Modifier.fillMaxWidth().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(color = Color(0xFFD4AF37)) } }
        } else if (citas.isEmpty()) {
            item { Text("Todavía no hay citas registradas.", color = Color.LightGray, modifier = Modifier.padding(24.dp)) }
        } else {
            items(citas, key = { it.id }) { cita ->
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)
                ) {
                    Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (cita.corteNombre.isNotBlank()) Text("Corte: ${nombreCorteParaMostrar(cita.corteNombre)}", color = Color.White)
                    Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = Color(0xFFD4AF37))
                    if (cita.creadoEnMillis > 0L) Text("Reservada el ${fechaHoraVisibleEnLima(cita.creadoEnMillis)}", color = Color.LightGray)
                    Text(cita.clienteNombre, color = Color.White)
                    Text(cita.clienteCorreo, color = Color.LightGray)
                    Text("Estado: ${cita.estado}", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp))
                    if (cita.barberoNombre.isNotBlank()) Text("Barbero: ${cita.barberoNombre}", color = Color(0xFFD4AF37))
                    if (cita.estado == "pendiente" || cita.estado == "confirmada") {
                        Text(
                            if (cita.estado == "pendiente") "Asignar y confirmar con:" else "Cambiar barbero:",
                            color = Color.White,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                        if (barberos.isEmpty()) Text("No hay barberos activos.", color = Color.LightGray)
                        barberos.forEach { barbero ->
                            Button(
                                enabled = procesandoId == null && !(cita.estado == "confirmada" && barbero.uid == cita.barberoUid),
                                onClick = { asignarYConfirmar(cita, barbero) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) { Text(if (barbero.uid == cita.barberoUid) "${barbero.nombre.uppercase()} · ACTUAL" else barbero.nombre.uppercase()) }
                        }
                    }
                    if (cita.estado == "confirmada") {
                        Button(
                            enabled = procesandoId == null,
                            onClick = {
                                procesandoId = cita.id
                                database.collection("citas").document(cita.id).update(
                                    mapOf(
                                        "estado" to "atendida",
                                        "actualizadoEn" to FieldValue.serverTimestamp()
                                    )
                                )
                                    .addOnSuccessListener {
                                        procesandoId = null
                                        mensaje = "Cita marcada como atendida."
                                    }
                                    .addOnFailureListener {
                                        procesandoId = null
                                        mensaje = "No se pudo actualizar la cita."
                                    }
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        ) { Text("MARCAR ATENDIDA") }
                    }
                    if (cita.estado == "pendiente" || cita.estado == "confirmada") {
                        Button(
                            enabled = procesandoId == null,
                            onClick = { citaPendienteCancelar = cita },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                        ) { Text("CANCELAR CITA") }
                    }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFFF8A80)) }
    }
}

private fun cancelarCitaSegura(
    database: FirebaseFirestore,
    cita: CitaBarberia,
    resultado: (Boolean, String) -> Unit
) = database.runTransaction { transaccion ->
    val citaRef = database.collection("citas").document(cita.id)
    val actual = transaccion.get(citaRef)
    check(actual.exists()) { "CITA_NO_EXISTE" }
    check(actual.getString("estado") in listOf("pendiente", "confirmada")) { "CITA_CAMBIO" }
    val slots = (actual.get("slotIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
    val referencias = slots.associateWith { database.collection("disponibilidad").document(it) }
    val documentos = referencias.mapValues { (_, referencia) -> transaccion.get(referencia) }
    val slotAjeno = documentos.values.any { it.exists() && it.getString("citaId") != cita.id }
    check(!slotAjeno) { "SLOT_INVALIDO" }

    transaccion.update(
        citaRef,
        mapOf("estado" to "cancelada", "actualizadoEn" to FieldValue.serverTimestamp())
    )
    documentos.forEach { (slotId, documento) ->
        if (documento.exists() && documento.getBoolean("activo") != false) {
            transaccion.set(
                referencias.getValue(slotId),
                mapOf("activo" to false, "actualizadoEn" to FieldValue.serverTimestamp()),
                SetOptions.merge()
            )
        }
    }
}.addOnSuccessListener {
    resultado(true, "Cita cancelada.")
}.addOnFailureListener { error ->
    val detalle = error.message.orEmpty()
    resultado(
        false,
        if ("CITA_CAMBIO" in detalle || "CITA_NO_EXISTE" in detalle) {
            "La cita cambió. Actualiza la lista e inténtalo nuevamente."
        } else {
            "No se pudo cancelar la cita. Revisa la conexión."
        }
    )
}

