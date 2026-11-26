package com.example.barberia_puma

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.google.firebase.firestore.FirebaseFirestore

const val SERVICIOS_POR_RECOMPENSA = 10L

data class FidelidadCliente(
    val id: String = "",
    val clienteUid: String = "",
    val nombre: String = "",
    val telefono: String = "",
    val totalServicios: Long = 0,
    val recompensasCanjeadas: Long = 0,
    val actualizadoEn: Timestamp? = null
) {
    val sellosActuales: Long get() = totalServicios % SERVICIOS_POR_RECOMPENSA
    val recompensasDisponibles: Long
        get() = (totalServicios / SERVICIOS_POR_RECOMPENSA - recompensasCanjeadas).coerceAtLeast(0)
    val faltantes: Long
        get() = if (recompensasDisponibles > 0) 0 else SERVICIOS_POR_RECOMPENSA - sellosActuales
}

fun normalizarTelefono(telefono: String): String = telefono.filter(Char::isDigit).takeLast(12)

fun fidelidadId(clienteUid: String, telefono: String): String =
    clienteUid.ifBlank { normalizarTelefono(telefono).takeIf { it.length >= 7 }?.let { "tel_$it" }.orEmpty() }

fun compartirProgresoFidelidad(context: Context, fidelidad: FidelidadCliente) {
    val progreso = if (fidelidad.recompensasDisponibles > 0) 10L else fidelidad.sellosActuales
    val premio = if (fidelidad.recompensasDisponibles > 0) {
        "¡Ya tienes una recompensa disponible! Puedes elegir un corte gratis o una cera, según disponibilidad."
    } else {
        "Te faltan ${fidelidad.faltantes} servicios para obtener tu recompensa."
    }
    val texto = """
        🐆 BARBERÍA PUMA
        Comprobante de fidelidad de ${fidelidad.nombre.ifBlank { "cliente" }}

        Progreso: $progreso de 10 servicios
        Servicios acumulados: ${fidelidad.totalServicios}
        $premio

        Solo cuentan los servicios terminados y pagados.
    """.trimIndent()
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, texto)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir progreso por WhatsApp"))
}

@Composable
fun ClientLoyaltyScreen(uid: String, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var fidelidad by remember { mutableStateOf<FidelidadCliente?>(null) }
    var cargando by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var movimientos by remember { mutableStateOf(emptyList<Pair<String, Timestamp?>>()) }

    DisposableEffect(uid) {
        val fichaListener = database.collection("clientesFidelidad").document(uid)
            .addSnapshotListener { documento, fallo ->
                cargando = false
                if (fallo != null) {
                    error = "No se pudo cargar tu progreso."
                } else if (documento?.exists() == true) {
                    fidelidad = FidelidadCliente(
                        id = documento.id,
                        clienteUid = documento.getString("clienteUid").orEmpty(),
                        nombre = documento.getString("nombre").orEmpty(),
                        telefono = documento.getString("telefono").orEmpty(),
                        totalServicios = documento.getLong("totalServicios") ?: 0,
                        recompensasCanjeadas = documento.getLong("recompensasCanjeadas") ?: 0,
                        actualizadoEn = documento.getTimestamp("actualizadoEn")
                    )
                } else fidelidad = FidelidadCliente(id = uid, clienteUid = uid)
            }
        val movimientosListener = database.collection("movimientosFidelidad")
            .whereEqualTo("fidelidadId", uid)
            .addSnapshotListener { resultado, _ ->
                movimientos = resultado?.documents?.map {
                    val tipo = if (it.getString("tipo") == "canje") "Recompensa canjeada: ${it.getString("recompensa").orEmpty().ifBlank { "beneficio" }}" else
                        "Sello por ${it.getString("servicioNombre").orEmpty().ifBlank { "servicio" }}"
                    tipo to it.getTimestamp("creadoEn")
                }?.sortedByDescending { it.second?.toDate()?.time ?: 0L }.orEmpty()
            }
        onDispose { fichaListener.remove(); movimientosListener.remove() }
    }

    val datos = fidelidad ?: FidelidadCliente(id = uid, clienteUid = uid)
    val progreso = if (datos.recompensasDisponibles > 0) 10L else datos.sellosActuales
    Column(
        Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
        Text("Mis beneficios", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        when {
            cargando -> Text("Cargando tu progreso…", color = PumaPalette.Muted)
            error.isNotBlank() -> Text(error, color = PumaPalette.Error)
            else -> {
                Column(
                    Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(18.dp)).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("PROGRAMA PUMA", color = PumaPalette.Accent, fontWeight = FontWeight.Bold)
                    Text("$progreso de 10 sellos", color = PumaPalette.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(10) { indice -> Text(if (indice < progreso) "🐾" else "○", fontSize = 20.sp) }
                    }
                    Text("Servicios pagados acumulados: ${datos.totalServicios}", color = PumaPalette.Muted)
                    if (datos.recompensasDisponibles > 0) {
                        Text("🎁 Tienes ${datos.recompensasDisponibles} recompensa disponible", color = PumaPalette.Accent, fontWeight = FontWeight.Bold)
                        Text("Muéstrala al barbero para canjear un corte gratis o una cera, según disponibilidad.", color = PumaPalette.Text)
                    } else {
                        Text("Te faltan ${datos.faltantes} servicios para obtener tu premio.", color = PumaPalette.Text)
                    }
                }
                Text("HISTORIAL DE FIDELIDAD", color = PumaPalette.Text, fontWeight = FontWeight.Bold)
                if (movimientos.isEmpty()) Text("Aún no tienes sellos. Se agregan después de terminar y pagar un servicio.", color = PumaPalette.Muted)
                else movimientos.take(12).forEach { (detalle, fecha) ->
                    val fechaTexto = fecha?.toDate()?.let { java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(it) }.orEmpty()
                    Text("• $detalle${if (fechaTexto.isBlank()) "" else " · $fechaTexto"}", color = PumaPalette.Muted)
                }
            }
        }
    }
}
