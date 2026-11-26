package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

private val FondoServicios get() = PumaPalette.Background
private val DoradoServicios get() = PumaPalette.Primary
private val TarjetaServicios get() = PumaPalette.Surface
data class ServicioBarberia(
    val id: String = "",
    val nombre: String = "",
    val precio: Double = 0.0,
    val duracionMinutos: Long = 30,
    val activo: Boolean = true
)

@Composable
fun ServiceManagementScreen(
    volver: () -> Unit
) {
    val database = remember {
        FirebaseFirestore.getInstance()
    }

    var servicios by remember {
        mutableStateOf<List<ServicioBarberia>>(emptyList())
    }

    var cargando by remember {
        mutableStateOf(true)
    }

    var mensaje by remember {
        mutableStateOf("")
    }

    var mostrarFormulario by remember {
        mutableStateOf(false)
    }

    var servicioEditando by remember {
        mutableStateOf<ServicioBarberia?>(null)
    }
    var guardandoServicio by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = database
            .collection("servicios")
            .addSnapshotListener { resultado, error ->
                if (error != null) {
                    mensaje = "No se pudieron cargar los servicios."
                    cargando = false
                    return@addSnapshotListener
                }

                servicios = resultado
                    ?.documents
                    ?.map { documento ->
                        ServicioBarberia(
                            id = documento.id,
                            nombre = documento.getString("nombre") ?: "",
                            precio = documento.getDouble("precio") ?: 0.0,
                            duracionMinutos =
                                documento.getLong("duracionMinutos") ?: 30,
                            activo =
                                documento.getBoolean("activo") ?: true
                        )
                    }
                    ?.sortedBy { servicio ->
                        servicio.nombre.lowercase()
                    }
                    ?: emptyList()

                cargando = false
            }

        onDispose {
            listener.remove()
        }
    }

    if (mostrarFormulario) {
        key(servicioEditando?.id ?: "nuevo") {
            FormularioServicio(
                servicio = servicioEditando,
                guardando = guardandoServicio,
                cerrar = {
                    mostrarFormulario = false
                    servicioEditando = null
                },
                guardar = { nombre, precio, duracion ->
                    guardandoServicio = true
                    mensaje = "Guardando servicio…"

                    val datos = mapOf(
                        "nombre" to nombre,
                        "precio" to precio,
                        "duracionMinutos" to duracion,
                        "activo" to (
                                servicioEditando?.activo ?: true
                                ),
                        "actualizadoEn" to
                                FieldValue.serverTimestamp()
                    )

                    if (servicioEditando == null) {
                        database
                            .collection("servicios")
                            .add(
                                datos + mapOf(
                                    "creadoEn" to
                                            FieldValue.serverTimestamp()
                                )
                            )
                            .addOnSuccessListener {
                                mensaje =
                                    "Servicio guardado correctamente."
                                guardandoServicio = false
                                mostrarFormulario = false
                                servicioEditando = null
                            }
                            .addOnFailureListener {
                                mensaje =
                                    "No se pudo guardar el servicio."
                                guardandoServicio = false
                            }
                    } else {
                        database
                            .collection("servicios")
                            .document(servicioEditando!!.id)
                            .update(datos)
                            .addOnSuccessListener {
                                mensaje =
                                    "Servicio actualizado correctamente."
                                guardandoServicio = false
                                mostrarFormulario = false
                                servicioEditando = null
                            }
                            .addOnFailureListener {
                                mensaje =
                                    "No se pudo actualizar el servicio."
                                guardandoServicio = false
                            }
                    }
                }
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FondoServicios)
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
                text = "Servicios",
                color = PumaPalette.Text,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                    text = "Administra los servicios, precios y duración.",
                color = PumaPalette.Muted,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    servicioEditando = null
                    mostrarFormulario = true
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DoradoServicios,
                    contentColor = PumaPalette.OnPrimary
                )
            ) {
                Text(
                    text = "NUEVO SERVICIO",
                    fontWeight = FontWeight.Bold
                )
            }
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
                        text = "Cargando servicios…",
                        color = PumaPalette.Muted,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        } else if (servicios.isEmpty()) {
            item {
                Text(
                    text = "Todavía no hay servicios registrados.",
                    color = PumaPalette.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(30.dp)
                )
            }
        } else {
            items(
                items = servicios,
                key = { servicio ->
                    servicio.id
                }
            ) { servicio ->
                TarjetaServicio(
                    servicio = servicio,
                    editar = {
                        servicioEditando = servicio
                        mostrarFormulario = true
                    },
                    cambiarEstado = { nuevoEstado ->
                        mensaje = "Guardando cambio…"

                        database
                            .collection("servicios")
                            .document(servicio.id)
                            .update(
                                mapOf(
                                    "activo" to nuevoEstado,
                                    "actualizadoEn" to
                                            FieldValue.serverTimestamp()
                                )
                            )
                            .addOnSuccessListener {
                                mensaje = "Cambio guardado."
                            }
                            .addOnFailureListener {
                                mensaje =
                                    "No se pudo guardar el cambio."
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
            Spacer(modifier = Modifier.height(30.dp))
        }
    }
}

@Composable
private fun TarjetaServicio(
    servicio: ServicioBarberia,
    editar: () -> Unit,
    cambiarEstado: (Boolean) -> Unit
) {
    val forma = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TarjetaServicios, forma)
            .border(
                width = 1.dp,
                color = PumaPalette.Accent.copy(alpha = 0.45f),
                shape = forma
            )
            .padding(18.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = servicio.nombre,
                    color = PumaPalette.Text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "S/ %.2f".format(servicio.precio),
                    color = PumaPalette.Accent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 5.dp)
                )

                Text(
                    text = "${servicio.duracionMinutos} minutos",
                    color = PumaPalette.Muted,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }

            Switch(
                checked = servicio.activo,
                onCheckedChange = cambiarEstado
            )
        }

        Text(
            text = if (servicio.activo) {
                "Servicio activo"
            } else {
                "Servicio desactivado"
            },
            color = if (servicio.activo) {
                DoradoServicios
            } else {
                PumaPalette.Muted
            },
            modifier = Modifier.padding(top = 8.dp)
        )

        TextButton(
            onClick = editar,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(
                text = "Editar",
                color = PumaPalette.Accent
            )
        }
    }
}

@Composable
private fun FormularioServicio(
    servicio: ServicioBarberia?,
    guardando: Boolean,
    cerrar: () -> Unit,
    guardar: (
        nombre: String,
        precio: Double,
        duracion: Long
    ) -> Unit
) {
    var nombre by remember {
        mutableStateOf(servicio?.nombre ?: "")
    }

    var precio by remember {
        mutableStateOf(
            servicio?.precio?.toString() ?: ""
        )
    }

    var duracion by remember {
        mutableStateOf(
            servicio?.duracionMinutos?.toString() ?: "30"
        )
    }

    var error by remember {
        mutableStateOf("")
    }

    AlertDialog(
        onDismissRequest = { if (!guardando) cerrar() },
        containerColor = PumaPalette.Surface,
        title = {
            Text(
                text = if (servicio == null) {
                    "Nuevo servicio"
                } else {
                    "Editar servicio"
                },
                color = PumaPalette.Text
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = {
                        nombre = it
                    },
                    label = {
                        Text("Nombre del servicio")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = precio,
                    onValueChange = {
                        precio = it
                    },
                    label = {
                        Text("Precio en soles")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = duracion,
                    onValueChange = {
                        duracion = it
                    },
                    label = {
                        Text("Duración en minutos")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error.isNotBlank()) {
                    Text(
                        text = error,
                        color = PumaPalette.Error,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val precioNumero = precio
                        .replace(",", ".")
                        .toDoubleOrNull()

                    val duracionNumero = duracion
                        .toLongOrNull()

                    when {
                        nombre.isBlank() -> {
                            error =
                                "Escribe el nombre del servicio."
                        }

                        precioNumero == null ||
                                !precioNumero.isFinite() ||
                                precioNumero <= 0 -> {
                            error =
                                "Escribe un precio válido."
                        }

                        duracionNumero == null ||
                                duracionNumero !in 15L..105L ||
                                duracionNumero % 15L != 0L -> {
                            error =
                                "La duración debe ser de 15 a 105 minutos, en intervalos de 15."
                        }

                        else -> {
                            guardar(
                                nombre.trim(),
                                precioNumero,
                                duracionNumero
                            )
                        }
                    }
                },
                enabled = !guardando
            ) {
                Text(
                    text = if (guardando) "Guardando…" else "Guardar",
                    color = PumaPalette.Accent
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = cerrar,
                enabled = !guardando
            ) {
                Text(
                    text = "Cancelar",
                    color = PumaPalette.Muted
                )
            }
        }
    )
}
