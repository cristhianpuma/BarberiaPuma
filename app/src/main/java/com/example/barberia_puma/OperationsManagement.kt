package com.example.barberia_puma

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.google.firebase.firestore.SetOptions

data class GastoBarberia(
    val id: String = "",
    val concepto: String = "",
    val monto: Double = 0.0
)

data class ProductoInventario(
    val id: String = "",
    val nombre: String = "",
    val cantidad: Long = 0,
    val costoUnitario: Double = 0.0,
    val precioVenta: Double = 0.0,
    val imagenUrl: String = "",
    val archivado: Boolean = false
)

@Composable
fun OperationsManagementScreen(modo: String, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var gastos by remember { mutableStateOf(emptyList<GastoBarberia>()) }
    var productos by remember { mutableStateOf(emptyList<ProductoInventario>()) }
    var totalVentas by remember { mutableStateOf(0.0) }
    var mostrarFormulario by remember { mutableStateOf(false) }
    var productoEditando by remember { mutableStateOf<ProductoInventario?>(null) }
    var mensaje by remember { mutableStateOf("") }
    var gastoEliminar by remember { mutableStateOf<GastoBarberia?>(null) }
    var productoEliminar by remember { mutableStateOf<ProductoInventario?>(null) }
    var guardandoFormulario by remember { mutableStateOf(false) }

    val nombreEliminar = gastoEliminar?.concepto ?: productoEliminar?.nombre
    if (nombreEliminar != null) {
        AlertDialog(
            onDismissRequest = { gastoEliminar = null; productoEliminar = null },
            title = { Text("Confirmar eliminación") },
            text = { Text("¿Deseas eliminar \"$nombreEliminar\"? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    val gasto = gastoEliminar
                    val producto = productoEliminar
                    if (gasto != null) {
                        database.collection("gastos").document(gasto.id).delete()
                            .addOnSuccessListener {
                                mensaje = "Registro eliminado correctamente."
                                gastoEliminar = null
                            }
                            .addOnFailureListener { mensaje = "No se pudo eliminar el registro." }
                    } else if (producto != null) {
                        val lote = database.batch()
                        lote.update(
                            database.collection("inventario").document(producto.id),
                            mapOf("archivado" to true, "actualizadoEn" to FieldValue.serverTimestamp())
                        )
                        lote.set(
                            database.collection("productos").document(producto.id),
                            mapOf("activo" to false, "actualizadoEn" to FieldValue.serverTimestamp()),
                            SetOptions.merge()
                        )
                        lote.commit().addOnSuccessListener {
                            mensaje = "Producto retirado del catálogo. Los pedidos existentes se conservan."
                            productoEliminar = null
                        }.addOnFailureListener { mensaje = "No se pudo retirar el producto." }
                    }
                }) { Text("Eliminar", color = Color(0xFFB71C1C)) }
            },
            dismissButton = {
                TextButton(onClick = { gastoEliminar = null; productoEliminar = null }) { Text("Cancelar") }
            }
        )
    }

    DisposableEffect(Unit) {
        val gastosListener = database.collection("gastos").addSnapshotListener { resultado, _ ->
            gastos = resultado?.documents?.map { d ->
                GastoBarberia(d.id, d.getString("concepto").orEmpty(), d.getDouble("monto") ?: 0.0)
            }.orEmpty()
        }
        val productosListener = database.collection("inventario").addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudo cargar el inventario."
                return@addSnapshotListener
            }
            productos = resultado?.documents?.map { d ->
                ProductoInventario(
                    d.id,
                    d.getString("nombre").orEmpty(),
                    d.getLong("cantidad") ?: 0L,
                    d.getDouble("costoUnitario") ?: 0.0,
                    d.getDouble("precioVenta") ?: 0.0,
                    d.getString("imagenUrl").orEmpty(),
                    d.getBoolean("archivado") == true
                )
            }?.filterNot { it.archivado }.orEmpty()
            if (!resultado?.documents.isNullOrEmpty()) {
                database.collection("productos").get().addOnSuccessListener { publicos ->
                    val publicosPorId = publicos.documents.associateBy { it.id }
                    val lotePublico = database.batch()
                    var operaciones = 0

                    resultado!!.documents.forEach { inventario ->
                        val publicoAnterior = publicosPorId[inventario.id]
                        val publicoRef = database.collection("productos").document(inventario.id)
                        if (inventario.getBoolean("archivado") == true) {
                            if (publicoAnterior != null && publicoAnterior.getBoolean("activo") != false) {
                                lotePublico.set(
                                    publicoRef,
                                    mapOf(
                                        "activo" to false,
                                        "actualizadoEn" to FieldValue.serverTimestamp()
                                    ),
                                    SetOptions.merge()
                                )
                                operaciones++
                            }
                        } else {
                            val cantidad = inventario.getLong("cantidad") ?: 0L
                            val precio = inventario.getDouble("precioVenta") ?: 0.0
                            val stockPublico = publicoAnterior?.getLong("stock") ?: cantidad
                            val datosPublicos = mutableMapOf<String, Any>(
                                "nombre" to inventario.getString("nombre").orEmpty(),
                                "precio" to precio,
                                "imagenUrl" to inventario.getString("imagenUrl").orEmpty(),
                                "activo" to (precio > 0),
                                "actualizadoEn" to FieldValue.serverTimestamp()
                            )
                            if (publicoAnterior == null || publicoAnterior.get("stock") == null) {
                                datosPublicos["stock"] = cantidad
                            }
                            lotePublico.set(publicoRef, datosPublicos, SetOptions.merge())
                            operaciones++
                        }
                    }

                    if (operaciones > 0) {
                        lotePublico.commit().addOnFailureListener {
                            mensaje = "El inventario cargó, pero no se pudo sincronizar el catálogo de productos."
                        }
                    }
                }
            }
        }
        val ventasListener = database.collection("ventas").addSnapshotListener { resultado, _ ->
            totalVentas = resultado?.documents?.sumOf { it.getDouble("monto") ?: 0.0 } ?: 0.0
        }
        onDispose { gastosListener.remove(); productosListener.remove(); ventasListener.remove() }
    }

    if (mostrarFormulario) {
        if (modo == "gastos") {
            GastoDialog(
                guardando = guardandoFormulario,
                cerrar = { mostrarFormulario = false },
                guardar = { concepto, monto ->
                    if (guardandoFormulario) return@GastoDialog
                    guardandoFormulario = true
                    database.collection("gastos").add(
                        mapOf("concepto" to concepto, "monto" to monto, "creadoEn" to FieldValue.serverTimestamp())
                    ).addOnSuccessListener {
                        mensaje = "Gasto registrado."
                        guardandoFormulario = false
                        mostrarFormulario = false
                    }.addOnFailureListener {
                        mensaje = "No se pudo registrar el gasto."
                        guardandoFormulario = false
                    }
                }
            )
        } else {
            InventarioDialog(
                producto = productoEditando,
                guardando = guardandoFormulario,
                cerrar = { mostrarFormulario = false; productoEditando = null },
                guardar = { nombre, cantidad, costo, precioVenta, imagenUrl ->
                    if (guardandoFormulario) return@InventarioDialog
                    guardandoFormulario = true
                    val datos = mapOf(
                        "nombre" to nombre,
                        "cantidad" to cantidad,
                        "costoUnitario" to costo,
                        "precioVenta" to precioVenta,
                        "imagenUrl" to imagenUrl,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                    val inventarioRef = productoEditando?.let {
                        database.collection("inventario").document(it.id)
                    } ?: database.collection("inventario").document()
                    val publicoRef = database.collection("productos").document(inventarioRef.id)
                    database.runTransaction { transaccion ->
                        val inventarioAnterior = transaccion.get(inventarioRef)
                        val publicoAnterior = transaccion.get(publicoRef)
                        val cantidadAnterior = inventarioAnterior.getLong("cantidad") ?: 0L
                        val disponibleAnterior = publicoAnterior.getLong("stock") ?: cantidadAnterior
                        val unidadesReservadas = (cantidadAnterior - disponibleAnterior).coerceAtLeast(0L)
                        check(cantidad >= unidadesReservadas) { "STOCK_RESERVADO" }
                        val nuevoDisponible = cantidad - unidadesReservadas

                        val datosInventario = datos.toMutableMap().apply {
                            if (!inventarioAnterior.exists()) put("creadoEn", FieldValue.serverTimestamp())
                            put("archivado", false)
                        }
                        transaccion.set(inventarioRef, datosInventario, SetOptions.merge())
                        transaccion.set(publicoRef, mapOf(
                            "nombre" to nombre,
                            "precio" to precioVenta,
                            "stock" to nuevoDisponible,
                            "imagenUrl" to imagenUrl,
                            "activo" to (precioVenta > 0),
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        ), SetOptions.merge())
                    }.addOnSuccessListener {
                        mensaje = "Inventario actualizado."
                        guardandoFormulario = false
                        mostrarFormulario = false
                        productoEditando = null
                    }.addOnFailureListener { error ->
                        mensaje = if (error.message?.contains("STOCK_RESERVADO") == true) {
                            "La cantidad no puede ser menor que las unidades ya reservadas por clientes."
                        } else {
                            "No se pudo guardar el producto."
                        }
                        guardandoFormulario = false
                    }
                }
            )
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver al panel", color = Color(0xFFD4AF37)) }
            Text(if (modo == "gastos") "Gastos" else "Inventario", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                if (modo == "gastos") "Registra egresos y calcula la ganancia neta." else "Controla productos y materiales.",
                color = Color.LightGray
            )
            Button(
                onClick = { productoEditando = null; mostrarFormulario = true },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
            ) { Text(if (modo == "gastos") "NUEVO GASTO" else "NUEVO PRODUCTO") }
        }

        if (modo == "gastos") {
            val totalGastos = gastos.sumOf { it.monto }
            item {
                OperationsCard("Resumen", "Ventas: S/ ${"%.2f".format(totalVentas)}\nGastos: S/ ${"%.2f".format(totalGastos)}\nGanancia neta: S/ ${"%.2f".format(totalVentas - totalGastos)}")
            }
            if (gastos.isEmpty()) item { Text("Todavía no hay gastos.", color = Color.LightGray, modifier = Modifier.padding(24.dp)) }
            else items(gastos, key = { it.id }) { gasto ->
                Column(Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)) {
                    Text(gasto.concepto, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("S/ ${"%.2f".format(gasto.monto)}", color = Color(0xFFD4AF37))
                    TextButton(onClick = { gastoEliminar = gasto }) { Text("Eliminar") }
                }
            }
        } else {
            if (productos.isEmpty()) item { Text("Todavía no hay productos.", color = Color.LightGray, modifier = Modifier.padding(24.dp)) }
            else items(productos, key = { it.id }) { producto ->
                Column(Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)) {
                    Text(producto.nombre, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Cantidad: ${producto.cantidad}", color = Color(0xFFD4AF37))
                    Text("Costo unitario: S/ ${"%.2f".format(producto.costoUnitario)}", color = Color.LightGray)
                    Text("Precio de venta: S/ ${"%.2f".format(producto.precioVenta)}", color = Color(0xFFD4AF37))
                    Text(
                        if (producto.imagenUrl.isBlank()) "Sin imagen" else "Imagen configurada",
                        color = Color.LightGray
                    )
                    TextButton(onClick = { productoEditando = producto; mostrarFormulario = true }) { Text("Editar") }
                    TextButton(onClick = { productoEliminar = producto }) { Text("Eliminar", color = Color(0xFFFF8A80)) }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFD4AF37)) }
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
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(concepto, { concepto = it }, label = { Text("Concepto") })
            OutlinedTextField(monto, { monto = it }, label = { Text("Monto") })
            if (error.isNotBlank()) Text(error, color = Color(0xFFB71C1C))
        } },
        confirmButton = { TextButton(enabled = !guardando, onClick = {
            val valor = monto.replace(",", ".").toDoubleOrNull()
            if (concepto.isBlank()) error = "Escribe el concepto del gasto."
            else if (valor == null || !valor.isFinite() || valor <= 0.0) {
                error = "El monto debe ser un número finito mayor que cero."
            }
            else guardar(concepto.trim(), valor)
        }) { Text(if (guardando) "Guardando…" else "Guardar") } },
        dismissButton = { TextButton(enabled = !guardando, onClick = cerrar) { Text("Cancelar") } }
    )
}

@Composable
private fun InventarioDialog(
    producto: ProductoInventario?,
    guardando: Boolean,
    cerrar: () -> Unit,
    guardar: (String, Long, Double, Double, String) -> Unit
) {
    var nombre by remember(producto?.id) { mutableStateOf(producto?.nombre.orEmpty()) }
    var cantidad by remember(producto?.id) { mutableStateOf(producto?.cantidad?.toString().orEmpty()) }
    var costo by remember(producto?.id) { mutableStateOf(producto?.costoUnitario?.toString().orEmpty()) }
    var precioVenta by remember(producto?.id) { mutableStateOf(producto?.precioVenta?.toString().orEmpty()) }
    var imagenUrl by remember(producto?.id) { mutableStateOf(producto?.imagenUrl.orEmpty()) }
    var error by remember(producto?.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(if (producto == null) "Nuevo producto" else "Editar producto") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(nombre, { nombre = it }, label = { Text("Producto") })
            OutlinedTextField(cantidad, { cantidad = it.filter(Char::isDigit) }, label = { Text("Cantidad") })
            OutlinedTextField(costo, { costo = it }, label = { Text("Costo unitario") })
            OutlinedTextField(precioVenta, { precioVenta = it }, label = { Text("Precio de venta") })
            OutlinedTextField(
                imagenUrl,
                { imagenUrl = it },
                label = { Text("URL HTTPS de la imagen (opcional)") },
                supportingText = { Text("Usa un enlace directo a una imagen pública.") }
            )
            if (error.isNotBlank()) Text(error, color = Color(0xFFB71C1C))
        } },
        confirmButton = { TextButton(enabled = !guardando, onClick = {
            val cantidadNumero = cantidad.toLongOrNull()
            val costoNumero = costo.replace(",", ".").toDoubleOrNull()
            val precioNumero = precioVenta.replace(",", ".").toDoubleOrNull()
            when {
                nombre.isBlank() -> error = "Escribe el nombre del producto."
                cantidadNumero == null || cantidadNumero < 0 -> error = "Escribe una cantidad válida."
                costoNumero == null || !costoNumero.isFinite() || costoNumero < 0 -> {
                    error = "Escribe un costo finito válido."
                }
                precioNumero == null || !precioNumero.isFinite() || precioNumero <= 0 -> {
                    error = "El precio de venta debe ser un número finito mayor que cero."
                }
                imagenUrl.isNotBlank() && !esUrlImagenSegura(imagenUrl) -> {
                    error = "La imagen debe usar una URL HTTPS válida."
                }
                else -> guardar(nombre.trim(), cantidadNumero, costoNumero, precioNumero, imagenUrl.trim())
            }
        }) { Text(if (guardando) "Guardando…" else "Guardar") } },
        dismissButton = { TextButton(enabled = !guardando, onClick = cerrar) { Text("Cancelar") } }
    )
}

private fun esUrlImagenSegura(valor: String): Boolean = runCatching {
    val uri = Uri.parse(valor.trim())
    uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
}.getOrDefault(false)

@Composable
private fun OperationsCard(titulo: String, detalle: String) {
    Column(Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)) {
        Text(titulo, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(detalle, color = Color(0xFFD4AF37), modifier = Modifier.padding(top = 6.dp))
    }
}
