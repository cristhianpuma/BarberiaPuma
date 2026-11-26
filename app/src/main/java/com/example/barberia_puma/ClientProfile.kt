package com.example.barberia_puma

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun ClientProfileScreen(uid: String, nombreInicial: String, correo: String, onBeneficios: (() -> Unit)? = null, cerrarSesion: (() -> Unit)? = null, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var nombre by remember { mutableStateOf(nombreInicial) }
    var telefono by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }
    var guardando by remember { mutableStateOf(false) }

    DisposableEffect(uid) {
        val listener = database.collection("usuarios").document(uid).addSnapshotListener { documento, error ->
            if (error != null) {
                mensaje = "No se pudo cargar el perfil."
                return@addSnapshotListener
            }
            nombre = documento?.getString("nombre") ?: nombreInicial
            telefono = documento?.getString("telefono").orEmpty()
        }
        onDispose { listener.remove() }
    }

    Column(
        Modifier.fillMaxSize().background(PumaPalette.Background).imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
        Text("Mi perfil", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Mantén tus datos de contacto actualizados.", color = PumaPalette.Muted)
        OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(correo, {}, enabled = false, label = { Text("Correo") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            telefono,
            { telefono = it.filter { caracter -> caracter.isDigit() || caracter == '+' || caracter == ' ' }.take(16) },
            label = { Text("Teléfono") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = !guardando,
            onClick = {
                if (nombre.isBlank() || nombre.trim().length > 100) mensaje = "Escribe un nombre de entre 1 y 100 caracteres."
                else {
                    guardando = true
                    database.collection("usuarios").document(uid)
                        .update(mapOf("nombre" to nombre.trim(), "telefono" to telefono.trim()))
                        .addOnSuccessListener { mensaje = "Perfil actualizado."; guardando = false }
                        .addOnFailureListener { mensaje = "No se pudo actualizar el perfil."; guardando = false }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)
        ) { Text(if (guardando) "GUARDANDO…" else "GUARDAR PERFIL") }
        if (mensaje.isNotBlank()) Text(mensaje, color = PumaPalette.Accent)
        onBeneficios?.let { action -> PumaTile("Mis beneficios", PumaNavigationIcon.PROFILE, onClick = action) }
        cerrarSesion?.let { action -> TextButton(onClick = action, enabled = !guardando) { Text("Cerrar sesión") } }
    }
}
