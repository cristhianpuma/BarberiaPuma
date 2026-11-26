package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore

private val FondoBarberos get() = PumaPalette.Background
private val DoradoBarberos get() = PumaPalette.Primary
private val TarjetaBarberos get() = PumaPalette.Surface
data class UsuarioBarberia(
    val uid: String = "",
    val nombre: String = "",
    val correo: String = "",
    val rol: String = "cliente",
    val activo: Boolean = true
)

@Composable
fun BarberManagementScreen(
    volver: () -> Unit
) {
    val database = remember {
        FirebaseFirestore.getInstance()
    }

    var usuarios by remember {
        mutableStateOf<List<UsuarioBarberia>>(emptyList())
    }

    var cargando by remember {
        mutableStateOf(true)
    }

    var mensaje by remember {
        mutableStateOf("")
    }

    var procesandoUid by remember {
        mutableStateOf<String?>(null)
    }

    DisposableEffect(Unit) {
        val listener = database
            .collection("usuarios")
            .addSnapshotListener { resultado, error ->
                if (error != null) {
                    mensaje = "No se pudieron cargar los usuarios."
                    cargando = false
                    return@addSnapshotListener
                }

                usuarios = resultado
                    ?.documents
                    ?.mapNotNull { documento ->
                        val rol = documento.getString("rol") ?: "cliente"

                        if (rol == "dueno") {
                            null
                        } else {
                            UsuarioBarberia(
                                uid = documento.id,
                                nombre = documento.getString("nombre")
                                    ?: "Sin nombre",
                                correo = documento.getString("correo")
                                    ?: "",
                                rol = rol,
                                activo = documento.getBoolean("activo")
                                    ?: true
                            )
                        }
                    }
                    ?.sortedBy { it.nombre.lowercase() }
                    ?: emptyList()

                cargando = false
            }

        onDispose {
            listener.remove()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoBarberos)
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(28.dp))

            TextButton(
                onClick = volver
            ) {
                Text(
                    text = "← Volver",
                    color = PumaPalette.Accent
                )
            }

            Text(
                text = "Administrar barberos",
                color = PumaPalette.Text,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Autoriza las cuentas que podrán gestionar citas.",
                color = PumaPalette.Muted,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 7.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
        }

        if (cargando) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = PumaPalette.Accent
                    )

                    Text(
                        text = "Cargando usuarios…",
                        color = PumaPalette.Muted,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        } else if (usuarios.isEmpty()) {
            item {
                Text(
                    text = "Todavía no hay clientes registrados.",
                    color = PumaPalette.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(30.dp)
                )
            }
        } else {
            items(
                items = usuarios,
                key = { usuario -> usuario.uid }
            ) { usuario ->
                TarjetaUsuario(
                    usuario = usuario,
                    procesando = procesandoUid == usuario.uid,
                    actualizar = { nuevoRol, nuevoEstado ->
                        if (procesandoUid != null) return@TarjetaUsuario
                        procesandoUid = usuario.uid
                        mensaje = "Guardando cambios…"

                        fun guardarCambio() {
                            database.collection("usuarios").document(usuario.uid)
                                .update(mapOf("rol" to nuevoRol, "activo" to nuevoEstado))
                                .addOnSuccessListener {
                                    procesandoUid = null
                                    mensaje = "Cambios guardados correctamente."
                                }
                                .addOnFailureListener {
                                    procesandoUid = null
                                    mensaje = "No se pudieron guardar los cambios."
                                }
                        }

                        val retiraAcceso = usuario.rol == "barbero" &&
                            (nuevoRol != "barbero" || !nuevoEstado)
                        if (retiraAcceso) {
                            val usuarioRef = database.collection("usuarios").document(usuario.uid)

                            fun restaurarAcceso(detalle: String) {
                                if (usuario.activo) {
                                    usuarioRef.update("activo", true)
                                        .addOnCompleteListener {
                                            procesandoUid = null
                                            mensaje = detalle
                                        }
                                } else {
                                    procesandoUid = null
                                    mensaje = detalle
                                }
                            }

                            fun comprobarCitas() {
                                database.collection("citas")
                                    .whereEqualTo("barberoUid", usuario.uid)
                                    .get()
                                    .addOnSuccessListener { resultado ->
                                        val activas = resultado.documents.count { documento ->
                                            documento.getString("estado") in listOf("pendiente", "confirmada")
                                        }
                                        if (activas > 0) {
                                            restaurarAcceso(
                                                "No se puede retirar a ${usuario.nombre}: tiene $activas cita(s) activa(s). Reasígnalas o cancélalas primero en CITAS."
                                            )
                                        } else {
                                            guardarCambio()
                                        }
                                    }
                                    .addOnFailureListener {
                                        restaurarAcceso("No se pudieron comprobar las citas del barbero; no se cambió su acceso.")
                                    }
                            }

                            // Primero se cierra la entrada a reservas nuevas. Después se
                            // verifica la agenda y, si está libre, se completa el cambio.
                            if (usuario.activo) {
                                usuarioRef.update("activo", false)
                                    .addOnSuccessListener { comprobarCitas() }
                                    .addOnFailureListener {
                                        procesandoUid = null
                                        mensaje = "No se pudo bloquear temporalmente el acceso del barbero."
                                    }
                            } else {
                                comprobarCitas()
                            }
                        } else {
                            guardarCambio()
                        }
                    }
                )
            }
        }

        if (mensaje.isNotBlank()) {
            item {
                Text(
                    text = mensaje,
                    color = PumaPalette.Accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(25.dp))
        }
    }
}

@Composable
private fun TarjetaUsuario(
    usuario: UsuarioBarberia,
    procesando: Boolean,
    actualizar: (
        nuevoRol: String,
        nuevoEstado: Boolean
    ) -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    var confirmarRetiro by remember(usuario.uid) { mutableStateOf(false) }

    if (confirmarRetiro) {
        AlertDialog(
            onDismissRequest = { if (!procesando) confirmarRetiro = false },
            title = { Text("Quitar acceso de barbero") },
            text = {
                Text(
                    "${usuario.nombre} volverá a ser cliente y ya no podrá ingresar al panel del barbero."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !procesando,
                    onClick = {
                        confirmarRetiro = false
                        actualizar("cliente", true)
                    }
                ) { Text("CONFIRMAR") }
            },
            dismissButton = {
                TextButton(
                    enabled = !procesando,
                    onClick = { confirmarRetiro = false }
                ) { Text("CANCELAR") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TarjetaBarberos, forma)
            .border(
                width = 1.dp,
                color = PumaPalette.Accent.copy(alpha = 0.45f),
                shape = forma
            )
            .padding(18.dp)
    ) {
        Text(
            text = usuario.nombre,
            color = PumaPalette.Text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = usuario.correo,
            color = PumaPalette.Muted,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when {
                    usuario.rol == "barbero" && usuario.activo ->
                        "Barbero activo"

                    usuario.rol == "barbero" && !usuario.activo ->
                        "Barbero desactivado"

                    else ->
                        "Cliente"
                },
                color = if (usuario.activo) {
                    DoradoBarberos
                } else {
                    PumaPalette.Muted
                },
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (usuario.rol != "barbero") {
            Button(
                enabled = !procesando,
                onClick = {
                    actualizar("barbero", true)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DoradoBarberos,
                    contentColor = PumaPalette.OnPrimary
                )
            ) {
                Text(
                    text = "AUTORIZAR COMO BARBERO",
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (usuario.activo) {
            Button(
                enabled = !procesando,
                onClick = {
                    actualizar("barbero", false)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PumaPalette.ErrorContainer, contentColor = PumaPalette.Error
                )
            ) {
                Text(
                    text = "DESACTIVAR BARBERO",
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Button(
                enabled = !procesando,
                onClick = {
                    actualizar("barbero", true)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DoradoBarberos,
                    contentColor = PumaPalette.OnPrimary
                )
            ) {
                Text(
                    text = "ACTIVAR BARBERO",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (usuario.rol == "barbero") {
            TextButton(
                enabled = !procesando,
                onClick = { confirmarRetiro = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("QUITAR ROL DE BARBERO", color = PumaPalette.Muted)
            }
        }
    }
}
