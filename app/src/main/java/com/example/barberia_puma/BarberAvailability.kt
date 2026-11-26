package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.Date

private data class BloqueoBarbero(val id: String, val fecha: String, val inicio: String, val fin: String, val motivo: String, val slotIds: List<String>)

@Composable
fun BarberAvailabilityScreen(barberoUid: String, volver: () -> Unit) {
    val db = remember { FirebaseFirestore.getInstance() }
    var fecha by remember { mutableStateOf("") }
    var inicio by remember { mutableStateOf("") }
    var fin by remember { mutableStateOf("") }
    var motivo by remember { mutableStateOf("Descanso") }
    var mensaje by remember { mutableStateOf("") }
    var bloqueos by remember { mutableStateOf(emptyList<BloqueoBarbero>()) }

    DisposableEffect(barberoUid) {
        val listener = db.collection("disponibilidad").whereEqualTo("barberoUid", barberoUid)
            .addSnapshotListener { resultado, _ ->
                bloqueos = resultado?.documents
                    ?.filter { it.getString("tipo") == "bloqueo" && it.getBoolean("activo") != false }
                    ?.groupBy { it.getString("bloqueoId").orEmpty() }
                    ?.mapNotNull { (bloqueoId, documentos) ->
                        if (bloqueoId.isBlank()) null else documentos.first().let { d ->
                            BloqueoBarbero(
                                bloqueoId, d.getString("fecha").orEmpty(), d.getString("inicio").orEmpty(),
                                d.getString("fin").orEmpty(), d.getString("motivo").orEmpty(), documentos.map { it.id }
                            )
                        }
                    }?.sortedBy { it.fecha + it.inicio }.orEmpty()
            }
        onDispose { listener.remove() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text("Mi disponibilidad", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Bloquea almuerzos, descansos, días libres o vacaciones.", color = PumaPalette.Muted)
            OutlinedTextField(fecha, { fecha = it.take(10) }, label = { Text("Fecha (DD/MM/AAAA)") }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(inicio, { inicio = it.take(5) }, label = { Text("Desde HH:MM") }, modifier = Modifier.weight(1f))
                OutlinedTextField(fin, { fin = it.take(5) }, label = { Text("Hasta HH:MM") }, modifier = Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Descanso", "Día libre", "Vacaciones").forEach { opcion ->
                    Button(
                        onClick = { motivo = opcion },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = if (motivo == opcion) PumaPalette.Primary else PumaPalette.SurfaceAlt, contentColor = if (motivo == opcion) PumaPalette.OnPrimary else PumaPalette.Text)
                    ) { Text(opcion, fontSize = 11.sp) }
                }
            }
            Button(
                onClick = {
                    val desde = fechaHora(fecha, inicio)
                    val hasta = fechaHora(fecha, fin)
                    if (desde == null || hasta == null || !hasta.after(desde)) {
                        mensaje = "Revisa la fecha y las horas del bloqueo."
                    } else {
                        val minutosBloqueo = ((hasta.time - desde.time) / 60_000L).coerceAtLeast(15L)
                        val slots = construirSlots(barberoUid, desde, minutosBloqueo)
                        val bloqueoId = db.collection("disponibilidad").document().id
                        db.runBatch { batch ->
                            slots.forEachIndexed { indice, slotId ->
                                batch.set(db.collection("disponibilidad").document(slotId), mapOf("barberoUid" to barberoUid, "bloqueoId" to bloqueoId, "tipo" to "bloqueo", "fecha" to fecha, "inicio" to inicio, "fin" to fin, "motivo" to motivo, "inicioSlot" to Timestamp(Date(desde.time + indice * 15L * 60_000L)), "activo" to true, "actualizadoEn" to FieldValue.serverTimestamp()), SetOptions.merge())
                            }
                        }.addOnSuccessListener { mensaje = "Horario bloqueado correctamente."; fecha = ""; inicio = ""; fin = "" }
                            .addOnFailureListener { mensaje = "No se pudo bloquear el horario." }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)
            ) { Text("BLOQUEAR HORARIO") }
            if (mensaje.isNotBlank()) Text(mensaje, color = PumaPalette.Accent, modifier = Modifier.padding(top = 8.dp))
            Text("Bloqueos activos", color = PumaPalette.Text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
        }
        items(bloqueos, key = { it.id }) { bloqueo ->
            Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text(bloqueo.motivo, color = PumaPalette.Text, fontWeight = FontWeight.Bold)
                Text("${bloqueo.fecha} · ${bloqueo.inicio} a ${bloqueo.fin}", color = PumaPalette.Muted)
                TextButton(onClick = {
                    db.runBatch { batch ->
                        bloqueo.slotIds.forEach { batch.set(db.collection("disponibilidad").document(it), mapOf("activo" to false, "actualizadoEn" to FieldValue.serverTimestamp()), SetOptions.merge()) }
                    }
                }) { Text("LIBERAR HORARIO", color = PumaPalette.Error) }
            }
        }
    }
}
