package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar

@Composable
fun CutsSummaryScreen(volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var citas by remember { mutableStateOf(emptyList<CitaBarberia>()) }
    var mensaje by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val listener = database.collection("citas").addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudieron cargar los cortes realizados."
                return@addSnapshotListener
            }
            citas = resultado?.documents?.map { documento ->
                CitaBarberia(
                    id = documento.id,
                    servicioNombre = documento.getString("servicioNombre").orEmpty(),
                    corteNombre = documento.getString("corteNombre").orEmpty(),
                    inicioMillis = documento.getTimestamp("inicio")?.toDate()?.time ?: 0L,
                    estado = documento.getString("estado") ?: "pendiente"
                )
            }.orEmpty()
        }
        onDispose { listener.remove() }
    }

    val cortesAtendidos = citas.filter {
        it.estado == "atendida" &&
            (it.corteNombre.isNotBlank() || it.servicioNombre.contains("corte", ignoreCase = true)) &&
            it.inicioMillis > 0L
    }
    val hoy = inicioDelDia()
    val ultimosSieteDias = inicioHaceDias(6)
    val semanaActual = inicioDeSemana()
    val mesActual = inicioDeMes()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver al panel", color = Color(0xFFD4AF37)) }
            Text("Cortes realizados", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Solo se cuentan las citas que ya fueron atendidas.", color = Color.LightGray)
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFFF8A80)) }
        item { CutSummaryCard("HOY", cortesAtendidos.count { it.inicioMillis >= hoy }) }
        item { CutSummaryCard("ÚLTIMOS 7 DÍAS", cortesAtendidos.count { it.inicioMillis >= ultimosSieteDias }) }
        item { CutSummaryCard("ESTA SEMANA", cortesAtendidos.count { it.inicioMillis >= semanaActual }) }
        item { CutSummaryCard("ESTE MES", cortesAtendidos.count { it.inicioMillis >= mesActual }) }
    }
}

@Composable
private fun CutSummaryCard(periodo: String, cantidad: Int) {
    Column(
        Modifier.fillMaxWidth()
            .background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp))
            .padding(18.dp)
    ) {
        Text(periodo, color = Color(0xFFD4AF37), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("$cantidad", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(if (cantidad == 1) "corte realizado" else "cortes realizados", color = Color.LightGray)
    }
}

private fun inicioDelDia(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun inicioHaceDias(dias: Int): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, -dias)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun inicioDeSemana(): Long = Calendar.getInstance().apply {
    firstDayOfWeek = Calendar.MONDAY
    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun inicioDeMes(): Long = Calendar.getInstance().apply {
    set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis
