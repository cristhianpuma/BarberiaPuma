package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions

@Composable
fun ClientAppointmentsScreen(uid: String, volver: () -> Unit) {
    val contexto = LocalContext.current
    val database = remember { FirebaseFirestore.getInstance() }
    var citas by remember { mutableStateOf(emptyList<CitaBarberia>()) }
    var mensaje by remember { mutableStateOf("") }
    var citaCancelar by remember { mutableStateOf<CitaBarberia?>(null) }
    var cancelando by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(true) }

    citaCancelar?.let { cita ->
        AlertDialog(
            onDismissRequest = { if (!cancelando) citaCancelar = null },
            title = { Text("Cancelar cita") },
            text = { Text("¿Confirmas que deseas cancelar esta cita?") },
            confirmButton = {
                TextButton(enabled = !cancelando, onClick = {
                    cancelando = true
                    val citaRef = database.collection("citas").document(cita.id)
                    database.runTransaction { transaccion ->
                        val citaActual = transaccion.get(citaRef)
                        if (!citaActual.exists()) {
                            throw IllegalStateException("La cita ya no existe.")
                        }
                        if (citaActual.getString("clienteUid") != uid) {
                            throw IllegalStateException("No puedes cancelar esta cita.")
                        }
                        if (citaActual.getString("estado") !in setOf("pendiente", "confirmada")) {
                            throw IllegalStateException("La cita ya cambió de estado.")
                        }

                        val slotIdsActuales = (citaActual.get("slotIds") as? List<*>)
                            ?.mapNotNull { it as? String }
                            .orEmpty()
                        transaccion.update(
                            citaRef,
                            mapOf("estado" to "cancelada", "actualizadoEn" to FieldValue.serverTimestamp())
                        )
                        slotIdsActuales.forEach { slotId ->
                            transaccion.set(
                                database.collection("disponibilidad").document(slotId),
                                mapOf("activo" to false, "actualizadoEn" to FieldValue.serverTimestamp()),
                                SetOptions.merge()
                            )
                        }
                    }.addOnSuccessListener {
                        mensaje = "Cita cancelada correctamente."
                        cancelando = false
                        citaCancelar = null
                    }.addOnFailureListener { error ->
                        mensaje = error.message ?: "No se pudo cancelar la cita."
                        cancelando = false
                    }
                }) { Text(if (cancelando) "Cancelando…" else "Sí, cancelar") }
            },
            dismissButton = { TextButton(enabled = !cancelando, onClick = { citaCancelar = null }) { Text("Volver") } }
        )
    }

    DisposableEffect(uid) {
        val listener = database.collection("citas").whereEqualTo("clienteUid", uid)
            .addSnapshotListener { resultado, error ->
                if (error != null) {
                    mensaje = "No se pudieron cargar tus citas."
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
                        estado = documento.getString("estado") ?: "pendiente",
                        barberoUid = documento.getString("barberoUid").orEmpty(),
                        barberoNombre = documento.getString("barberoNombre").orEmpty(),
                        barberoCorreo = documento.getString("barberoCorreo").orEmpty()
                    )
                }?.sortedWith(compareBy<CitaBarberia> { if (it.inicioMillis > 0L) 0 else 1 }.thenBy { it.inicioMillis }).orEmpty()
                citas.filter { it.estado == "confirmada" }.forEach {
                    programarRecordatoriosCita(contexto.applicationContext, it)
                }
                mensaje = ""
                cargando = false
            }
        onDispose { listener.remove() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = Color(0xFFD4AF37)) }
            Text("Mis citas", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Consulta el estado de tus reservas.", color = Color.LightGray)
        }
        if (cargando) {
            item { Text("Cargando tus citas…", color = Color.LightGray, modifier = Modifier.padding(24.dp)) }
        } else if (citas.isEmpty()) {
            item { Text("Todavía no tienes citas.", color = Color.LightGray, modifier = Modifier.padding(24.dp)) }
        } else {
            items(citas, key = { it.id }) { cita ->
                Column(Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)) {
                    Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (cita.corteNombre.isNotBlank()) Text("Corte: ${nombreCorteParaMostrar(cita.corteNombre)}", color = Color.White)
                    if (cita.barberoNombre.isNotBlank()) Text("Barbero: ${cita.barberoNombre}", color = Color.White)
                    Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = Color(0xFFD4AF37))
                    if (cita.creadoEnMillis > 0L) Text("Reservada el ${fechaHoraVisibleEnLima(cita.creadoEnMillis)}", color = Color.LightGray)
                    Text("Estado: ${cita.estado}", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp))
                    if (cita.estado == "pendiente" || cita.estado == "confirmada") {
                        Button(
                            onClick = { citaCancelar = cita },
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                        ) { Text("CANCELAR CITA") }
                    }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFFF8A80)) }
    }
}

