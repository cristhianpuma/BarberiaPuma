package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

data class HorarioBarberia(
    val apertura: String = "08:00",
    val cierre: String = "22:00",
    val diasAbiertos: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
)

@Composable
fun ScheduleManagementScreen(volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var apertura by remember { mutableStateOf("08:00") }
    var cierre by remember { mutableStateOf("22:00") }
    var dias by remember { mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7)) }
    var mensaje by remember { mutableStateOf("") }
    var guardando by remember { mutableStateOf(false) }
    val nombres = listOf(2 to "Lunes", 3 to "Martes", 4 to "Miércoles", 5 to "Jueves", 6 to "Viernes", 7 to "Sábado", 1 to "Domingo")

    androidx.compose.runtime.LaunchedEffect(Unit) {
        database.collection("configuracion").document("horarios").get()
            .addOnSuccessListener { documento ->
                if (documento.exists()) {
                    apertura = documento.getString("apertura") ?: "08:00"
                    cierre = documento.getString("cierre") ?: "22:00"
                    dias = (documento.get("diasAbiertos") as? List<*>)
                        ?.mapNotNull { (it as? Number)?.toInt() }
                        ?.toSet()
                        ?.takeIf { it.isNotEmpty() }
                        ?: setOf(1, 2, 3, 4, 5, 6, 7)
                }
            }.addOnFailureListener { mensaje = "No se pudo cargar el horario actual." }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text("Horarios", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Define el horario de atención, descansos semanales y días cerrados.", color = PumaPalette.Muted)
            OutlinedTextField(
                value = apertura,
                onValueChange = { apertura = it.filter { caracter -> caracter.isDigit() || caracter == ':' }.take(5) },
                label = { Text("Hora de apertura (HH:MM)") },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            )
            OutlinedTextField(
                value = cierre,
                onValueChange = { cierre = it.filter { caracter -> caracter.isDigit() || caracter == ':' }.take(5) },
                label = { Text("Hora de cierre (HH:MM)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Text("Días de atención", color = PumaPalette.Text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
        }
        nombres.forEach { (numero, nombre) ->
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(nombre, color = PumaPalette.Text, modifier = Modifier.padding(top = 12.dp))
                    Checkbox(
                        checked = numero in dias,
                        onCheckedChange = { activo -> dias = if (activo) dias + numero else dias - numero }
                    )
                }
            }
        }
        item {
            Button(
                enabled = !guardando,
                onClick = {
                    if (!horaValida(apertura) || !horaValida(cierre) || minutos(cierre) <= minutos(apertura)) {
                        mensaje = "Escribe un horario válido. La hora de cierre debe ser posterior a la apertura."
                    } else if (dias.isEmpty()) {
                        mensaje = "Selecciona por lo menos un día de atención."
                    } else {
                        guardando = true
                        database.collection("configuracion").document("horarios").set(
                            mapOf(
                                "apertura" to apertura,
                                "cierre" to cierre,
                                "diasAbiertos" to dias.sorted(),
                                "actualizadoEn" to FieldValue.serverTimestamp()
                            )
                        ).addOnSuccessListener {
                            mensaje = "Horario guardado correctamente."
                            guardando = false
                        }.addOnFailureListener {
                            mensaje = "No se pudo guardar el horario."
                            guardando = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)
            ) { Text(if (guardando) "GUARDANDO…" else "GUARDAR HORARIO") }
            if (mensaje.isNotBlank()) Text(mensaje, color = PumaPalette.Accent, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

fun horaValida(valor: String): Boolean {
    if (!Regex("^(?:[01]\\d|2[0-3]):[0-5]\\d$").matches(valor)) return false
    return true
}

fun minutos(valor: String): Int {
    val partes = valor.split(":")
    return (partes.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (partes.getOrNull(1)?.toIntOrNull() ?: 0)
}

fun horarioDesdeDatos(datos: Map<String, Any>?): HorarioBarberia {
    if (datos == null) return HorarioBarberia()
    val formato = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    val apertura = datos["apertura"] as? String ?: "08:00"
    val cierre = datos["cierre"] as? String ?: "22:00"
    if (!formato.matches(apertura) || !formato.matches(cierre) || apertura >= cierre)
        return HorarioBarberia(diasAbiertos = emptySet())
    val dias = (datos["diasAbiertos"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt()?.takeIf { dia -> dia in 1..7 } }?.toSet()
        ?: HorarioBarberia().diasAbiertos
    return HorarioBarberia(apertura, cierre, dias)
}
