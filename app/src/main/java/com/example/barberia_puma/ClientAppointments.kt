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
fun ClientAppointmentsScreen(uid: String, soloHistorial: Boolean = false, volver: () -> Unit) {
    val contexto = LocalContext.current
    val database = remember { FirebaseFirestore.getInstance() }
    var citas by remember { mutableStateOf(emptyList<CitaBarberia>()) }
    var mensaje by remember { mutableStateOf("") }
    var citaCancelar by remember { mutableStateOf<CitaBarberia?>(null) }
    var cancelando by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(true) }
    var errorCarga by remember { mutableStateOf(false) }
    var intentoCarga by remember { mutableStateOf(0) }

    citaCancelar?.let { cita ->
        AlertDialog(
            onDismissRequest = { if (!cancelando) citaCancelar = null },
            title = { Text("Cancelar cita") },
            text = { Text("¿Confirmas que deseas cancelar esta cita?") },
            confirmButton = {
                TextButton(enabled = !cancelando, onClick = {
                    cancelando = true
                    cancelarReservaCliente(database, cita.id, uid) { exito, detalle ->
                        cancelando = false
                        mensaje = detalle
                        if (exito) {
                            cancelarRecordatoriosCita(contexto.applicationContext, cita.id)
                            cancelarRevisionDeCita(contexto.applicationContext, uid, cita.id)
                            citaCancelar = null
                        }
                    }
                }) { Text(if (cancelando) "Cancelando…" else "Sí, cancelar") }
            },
            dismissButton = { TextButton(enabled = !cancelando, onClick = { citaCancelar = null }) { Text("Volver") } }
        )
    }

    DisposableEffect(uid, intentoCarga) {
        val listener = database.collection("citas").whereEqualTo("clienteUid", uid)
            .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { resultado, error ->
                if (error != null) {
                    errorCarga = true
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
                errorCarga = false
                if (resultado != null && !resultado.metadata.isFromCache && !resultado.metadata.hasPendingWrites()) {
                    sincronizarRecordatoriosCitas(contexto.applicationContext, citas)
                }
                mensaje = ""
                cargando = false
            }
        onDispose { listener.remove() }
    }

    val ahora = System.currentTimeMillis()
    val citasVisibles = citas.filter { esCitaHistorica(it, ahora) == soloHistorial }
    LazyColumn(
        Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text(if (soloHistorial) "Mi historial" else "Mis citas", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(if (soloHistorial) "Tus servicios y atenciones anteriores." else "Consulta el estado de tus reservas.", color = PumaPalette.Muted)
        }
        if (cargando) {
            item { Text("Cargando tus citas…", color = PumaPalette.Muted, modifier = Modifier.padding(24.dp)) }
        } else if (errorCarga) {
            item {
                Text("No se pudieron cargar tus citas.", color = PumaPalette.Muted)
                TextButton(onClick = { cargando = true; intentoCarga++ }) {
                    Text("Reintentar", color = PumaPalette.Accent)
                }
            }
        } else if (citasVisibles.isEmpty()) {
            item { Text(if (soloHistorial) "Todavía no tienes citas anteriores." else "Todavía no tienes citas.", color = PumaPalette.Muted, modifier = Modifier.padding(24.dp)) }
        } else {
            items(citasVisibles, key = { it.id }) { cita ->
                Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
                    Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = PumaPalette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (cita.barberoNombre.isNotBlank()) Text("Barbero: ${cita.barberoNombre}", color = PumaPalette.Text)
                    Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = PumaPalette.Accent)
                    if (cita.creadoEnMillis > 0L) Text("Reservada el ${fechaHoraVisibleEnLima(cita.creadoEnMillis)}", color = PumaPalette.Muted)
                    Text("Estado: ${cita.estado}", color = PumaPalette.Muted, modifier = Modifier.padding(top = 8.dp))
                    if (!soloHistorial && (cita.estado == "pendiente" || cita.estado == "confirmada")) {
                        Button(
                            onClick = { citaCancelar = cita },
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.SurfaceAlt, contentColor = PumaPalette.Text)
                        ) { Text("CANCELAR CITA") }
                    }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = PumaPalette.Error) }
    }
}
