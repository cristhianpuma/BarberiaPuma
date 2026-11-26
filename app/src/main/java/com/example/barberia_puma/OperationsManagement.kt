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
import androidx.compose.material3.AlertDialog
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
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

data class GastoBarberia(val id: String = "", val concepto: String = "", val monto: Double = 0.0)

@Composable
fun OperationsManagementScreen(modo: String, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var gastos by remember { mutableStateOf(emptyList<GastoBarberia>()) }
    var totalServicios by remember { mutableStateOf(0.0) }
    var nuevoGasto by remember { mutableStateOf(false) }
    var gastoEliminar by remember { mutableStateOf<GastoBarberia?>(null) }
    var mensaje by remember { mutableStateOf("") }
    var guardando by remember { mutableStateOf(false) }

    gastoEliminar?.let { gasto ->
        AlertDialog(
            onDismissRequest = { gastoEliminar = null },
            title = { Text("Eliminar gasto") },
            text = { Text("¿Deseas eliminar \"${gasto.concepto}\"? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    database.collection("gastos").document(gasto.id).delete()
                        .addOnSuccessListener { mensaje = "Gasto eliminado."; gastoEliminar = null }
                        .addOnFailureListener { mensaje = "No se pudo eliminar el gasto." }
                }) { Text("Eliminar", color = PumaPalette.Error) }
            },
            dismissButton = { TextButton(onClick = { gastoEliminar = null }) { Text("Cancelar") } }
        )
    }

    DisposableEffect(Unit) {
        val gastosListener = database.collection("gastos").addSnapshotListener { resultado, _ ->
            gastos = resultado?.documents?.map { documento ->
                GastoBarberia(documento.id, documento.getString("concepto").orEmpty(), documento.getDouble("monto") ?: 0.0)
            }.orEmpty()
        }
        val ventasListener = database.collection("ventas").addSnapshotListener { resultado, _ ->
            totalServicios = resultado?.documents
                ?.filter { it.getString("tipo").orEmpty() != "producto" }
                ?.sumOf { it.getDouble("monto") ?: 0.0 } ?: 0.0
        }
        onDispose { gastosListener.remove(); ventasListener.remove() }
    }

    if (nuevoGasto) {
        GastoDialog(
            guardando = guardando,
            cerrar = { if (!guardando) nuevoGasto = false },
            guardar = { concepto, monto ->
                guardando = true
                database.collection("gastos").add(mapOf("concepto" to concepto, "monto" to monto, "creadoEn" to FieldValue.serverTimestamp()))
                    .addOnSuccessListener { mensaje = "Gasto registrado."; guardando = false; nuevoGasto = false }
                    .addOnFailureListener { mensaje = "No se pudo registrar el gasto."; guardando = false }
            }
        )
    }

    val totalGastos = gastos.sumOf { it.monto }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text("Gastos", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Registra los egresos de la barbería.", color = PumaPalette.Muted)
            Button(
                onClick = { nuevoGasto = true },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)
            ) { Text("NUEVO GASTO") }
        }
        item {
            SummaryCard(
                "Resumen",
                "Servicios cobrados: S/ ${"%.2f".format(totalServicios)}\nGastos: S/ ${"%.2f".format(totalGastos)}\nGanancia neta: S/ ${"%.2f".format(totalServicios - totalGastos)}"
            )
        }
        if (gastos.isEmpty()) item { Text("Todavía no hay gastos registrados.", color = PumaPalette.Muted, modifier = Modifier.padding(24.dp)) }
        else items(gastos, key = { it.id }) { gasto ->
            Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
                Text(gasto.concepto, color = PumaPalette.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("S/ ${"%.2f".format(gasto.monto)}", color = PumaPalette.Accent)
                TextButton(onClick = { gastoEliminar = gasto }) { Text("Eliminar", color = PumaPalette.Error) }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = PumaPalette.Accent) }
    }
}

@Composable
private fun GastoDialog(guardando: Boolean, cerrar: () -> Unit, guardar: (String, Double) -> Unit) {
    var concepto by remember { mutableStateOf("") }
    var monto by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Nuevo gasto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(concepto, { concepto = it }, label = { Text("Concepto") })
                OutlinedTextField(monto, { monto = it }, label = { Text("Monto") })
                if (error.isNotBlank()) Text(error, color = PumaPalette.Error)
            }
        },
        confirmButton = {
            TextButton(enabled = !guardando, onClick = {
                val valor = monto.replace(",", ".").toDoubleOrNull()
                when {
                    concepto.isBlank() -> error = "Escribe el concepto del gasto."
                    valor == null || !valor.isFinite() || valor <= 0.0 -> error = "Escribe un monto válido."
                    else -> guardar(concepto.trim(), valor)
                }
            }) { Text(if (guardando) "Guardando…" else "Guardar") }
        },
        dismissButton = { TextButton(enabled = !guardando, onClick = cerrar) { Text("Cancelar") } }
    )
}

@Composable
private fun SummaryCard(titulo: String, detalle: String) {
    Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
        Text(titulo, color = PumaPalette.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(detalle, color = PumaPalette.Accent, modifier = Modifier.padding(top = 6.dp))
    }
}
