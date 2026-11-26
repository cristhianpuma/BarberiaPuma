package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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

internal const val PUMA_FACEBOOK = "https://www.facebook.com/share/1GPGEUzm4T/"
internal const val PUMA_INSTAGRAM = "https://www.instagram.com/x.deadnote/"

data class DatosNegocio(
    val direccion: String = "",
    val telefono: String = "",
    val mensaje: String = "Tu estilo, nuestra pasión.",
    val instagram: String = PUMA_INSTAGRAM,
    val facebook: String = PUMA_FACEBOOK,
    val tiktok: String = ""
)

@Composable
fun BusinessSettingsScreen(volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var direccion by remember { mutableStateOf("") }
    var telefono by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf(DatosNegocio().mensaje) }
    var instagram by remember { mutableStateOf(PUMA_INSTAGRAM) }
    var facebook by remember { mutableStateOf(PUMA_FACEBOOK) }
    var tiktok by remember { mutableStateOf("") }
    var aviso by remember { mutableStateOf("") }
    var guardando by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = database.collection("configuracion").document("negocio")
            .addSnapshotListener { documento, _ ->
                if (documento != null && documento.exists()) {
                    direccion = documento.getString("direccion").orEmpty()
                    telefono = documento.getString("telefono").orEmpty()
                    mensaje = documento.getString("mensaje") ?: mensaje
                    instagram = documento.getString("instagram").orEmpty().ifBlank { PUMA_INSTAGRAM }
                    facebook = documento.getString("facebook").orEmpty().ifBlank { PUMA_FACEBOOK }
                    tiktok = documento.getString("tiktok").orEmpty()
                }
            }
        onDispose { listener.remove() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text("Mi barbería", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Configura la información que verá el cliente.", color = PumaPalette.Muted)
            OutlinedTextField(
                value = direccion,
                onValueChange = { direccion = it },
                label = { Text("Dirección") },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            )
            OutlinedTextField(
                value = telefono,
                onValueChange = { telefono = it.filter { caracter -> caracter.isDigit() || caracter == '+' || caracter == ' ' } },
                label = { Text("Teléfono") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mensaje,
                onValueChange = { mensaje = it.take(120) },
                label = { Text("Mensaje para clientes") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            OutlinedTextField(instagram, { instagram = it }, label = { Text("Instagram") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(facebook, { facebook = it }, label = { Text("Facebook") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(tiktok, { tiktok = it }, label = { Text("TikTok") }, modifier = Modifier.fillMaxWidth())
            Button(
                enabled = !guardando,
                onClick = {
                    guardando = true
                    aviso = ""
                    database.collection("configuracion").document("negocio").set(
                        mapOf(
                            "direccion" to direccion.trim(),
                            "telefono" to telefono.trim(),
                            "mensaje" to mensaje.trim(),
                            "instagram" to instagram.trim(),
                            "facebook" to facebook.trim(),
                            "tiktok" to tiktok.trim(),
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        )
                    ).addOnSuccessListener {
                        aviso = "Información guardada."
                        guardando = false
                    }.addOnFailureListener {
                        aviso = "No se pudo guardar."
                        guardando = false
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)
            ) { Text(if (guardando) "GUARDANDO…" else "GUARDAR INFORMACIÓN") }
            if (aviso.isNotBlank()) Text(aviso, color = PumaPalette.Accent, modifier = Modifier.padding(top = 10.dp))
        }
    }
}
