package com.example.barberia_puma

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private data class ProductoCliente(
    val id: String,
    val nombre: String,
    val precio: Double,
    val cantidad: Long,
    val imagenUrl: String
)
private data class PedidoCliente(
    val id: String,
    val productoId: String,
    val producto: String,
    val precio: Double,
    val estado: String
)

@Composable
fun ClientProductsScreen(uid: String, nombre: String, correo: String, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var productos by remember { mutableStateOf(emptyList<ProductoCliente>()) }
    var mensaje by remember { mutableStateOf("") }
    var procesandoId by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val listener = database.collection("productos").whereEqualTo("activo", true)
            .addSnapshotListener { resultado, error ->
                if (error != null) {
                    mensaje = "No se pudieron cargar los productos."
                    cargando = false
                    return@addSnapshotListener
                }
                productos = resultado?.documents?.mapNotNull { d ->
                    val stock = d.getLong("stock") ?: 0L
                    val precio = d.getDouble("precio") ?: 0.0
                    if (stock <= 0 || precio <= 0) null else ProductoCliente(
                        id = d.id,
                        nombre = d.getString("nombre").orEmpty(),
                        precio = precio,
                        cantidad = stock,
                        imagenUrl = d.getString("imagenUrl").orEmpty()
                    )
                }.orEmpty()
                cargando = false
            }
        onDispose { listener.remove() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = Color(0xFFD4AF37)) }
            Text("Productos", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Reserva productos y paga al recogerlos en la barbería.", color = Color.LightGray)
        }
        if (cargando) {
            item { Text("Cargando productos…", color = Color.LightGray) }
        } else if (productos.isEmpty()) {
            item { Text("Todavía no hay productos disponibles.", color = Color.LightGray) }
        } else {
            items(productos, key = { it.id }) { producto ->
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)
                ) {
                    ImagenProductoRemota(producto.imagenUrl, producto.nombre)
                    Text(producto.nombre.uppercase(), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("S/ ${"%.2f".format(producto.precio)} · Stock: ${producto.cantidad}", color = Color(0xFFD4AF37))
                    Button(
                        enabled = procesandoId == null,
                        onClick = {
                            if (procesandoId != null) return@Button
                            procesandoId = producto.id
                            mensaje = ""
                            val productoRef = database.collection("productos").document(producto.id)
                            val pedidoRef = database.collection("pedidos").document()
                            database.runTransaction { transaccion ->
                                val documento = transaccion.get(productoRef)
                                val stock = documento.getLong("stock") ?: 0L
                                val precioActual = documento.getDouble("precio") ?: 0.0
                                val nombreActual = documento.getString("nombre").orEmpty()
                                check(documento.getBoolean("activo") == true && stock > 0 && precioActual > 0) { "SIN_STOCK" }
                                transaccion.set(pedidoRef, mapOf(
                                    "clienteUid" to uid,
                                    "clienteNombre" to nombre,
                                    "clienteCorreo" to correo,
                                    "productoId" to producto.id,
                                    "productoNombre" to nombreActual,
                                    "precio" to precioActual,
                                    "cantidad" to 1L,
                                    "estado" to "pendiente",
                                    "creadoEn" to FieldValue.serverTimestamp(),
                                    "actualizadoEn" to FieldValue.serverTimestamp()
                                ))
                                transaccion.update(productoRef, mapOf(
                                    "stock" to stock - 1,
                                    "ultimoMovimientoPedidoId" to pedidoRef.id,
                                    "ultimoMovimientoTipo" to "reserva",
                                    "actualizadoEn" to FieldValue.serverTimestamp()
                                ))
                            }.addOnSuccessListener {
                                mensaje = "Producto reservado. Revisa Mis pedidos."
                                procesandoId = null
                            }.addOnFailureListener { error ->
                                mensaje = if (error.message?.contains("SIN_STOCK") == true) {
                                    "El producto acaba de agotarse."
                                } else {
                                    "No se pudo registrar el pedido."
                                }
                                procesandoId = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                    ) { Text(if (procesandoId == producto.id) "RESERVANDO…" else "RESERVAR PARA RECOGER") }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFD4AF37)) }
    }
}

@Composable
private fun ImagenProductoRemota(imagenUrl: String, nombreProducto: String) {
    var imagen by remember(imagenUrl) { mutableStateOf<ImageBitmap?>(null) }
    var cargando by remember(imagenUrl) { mutableStateOf(imagenUrl.isNotBlank()) }

    LaunchedEffect(imagenUrl) {
        imagen = if (esUrlHttpsValida(imagenUrl)) {
            withContext(Dispatchers.IO) { descargarImagenProducto(imagenUrl) }
        } else {
            null
        }
        cargando = false
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF252525)),
        contentAlignment = Alignment.Center
    ) {
        val imagenLista = imagen
        if (imagenLista != null) {
            Image(
                bitmap = imagenLista,
                contentDescription = "Imagen de $nombreProducto",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                if (cargando) "Cargando imagen…" else "🛍️ Sin imagen",
                color = Color.LightGray
            )
        }
    }
}

private fun esUrlHttpsValida(valor: String): Boolean = runCatching {
    val uri = Uri.parse(valor.trim())
    uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
}.getOrDefault(false)

private fun descargarImagenProducto(urlTexto: String): ImageBitmap? {
    if (!esUrlHttpsValida(urlTexto)) return null
    val conexion = (URL(urlTexto).openConnection() as? HttpsURLConnection) ?: return null
    return try {
        conexion.connectTimeout = 5_000
        conexion.readTimeout = 5_000
        conexion.instanceFollowRedirects = false
        conexion.setRequestProperty("Accept", "image/*")
        conexion.connect()
        if (conexion.responseCode !in 200..299) return null

        val tipo = conexion.contentType?.substringBefore(';')?.trim().orEmpty()
        if (tipo.isNotEmpty() && !tipo.startsWith("image/", ignoreCase = true)) return null
        if (conexion.contentLengthLong > MAX_IMAGEN_PRODUCTO_BYTES) return null

        val bytes = conexion.inputStream.use { entrada ->
            val salida = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val leidos = entrada.read(buffer)
                if (leidos < 0) break
                total += leidos
                if (total > MAX_IMAGEN_PRODUCTO_BYTES) return null
                salida.write(buffer, 0, leidos)
            }
            salida.toByteArray()
        }

        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, limites)
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return null
        var muestra = 1
        while (limites.outWidth / muestra > MAX_LADO_IMAGEN_PRODUCTO ||
            limites.outHeight / muestra > MAX_LADO_IMAGEN_PRODUCTO
        ) {
            muestra *= 2
        }
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = muestra }
        )?.asImageBitmap()
    } catch (_: Exception) {
        null
    } finally {
        conexion.disconnect()
    }
}

private const val MAX_IMAGEN_PRODUCTO_BYTES = 5 * 1024 * 1024
private const val MAX_LADO_IMAGEN_PRODUCTO = 1_600

@Composable
fun ClientOrdersScreen(uid: String, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var pedidos by remember { mutableStateOf(emptyList<PedidoCliente>()) }
    var mensaje by remember { mutableStateOf("") }
    var cancelandoId by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(true) }

    DisposableEffect(uid) {
        val listener = database.collection("pedidos").whereEqualTo("clienteUid", uid)
            .addSnapshotListener { resultado, error ->
                if (error != null) {
                    mensaje = "No se pudieron cargar tus pedidos."
                    cargando = false
                    return@addSnapshotListener
                }
                pedidos = resultado?.documents?.sortedByDescending { it.getTimestamp("creadoEn")?.seconds ?: 0L }?.map { d ->
                    PedidoCliente(
                        id = d.id,
                        productoId = d.getString("productoId").orEmpty(),
                        producto = d.getString("productoNombre").orEmpty(),
                        precio = d.getDouble("precio") ?: 0.0,
                        estado = d.getString("estado") ?: "pendiente"
                    )
                }.orEmpty()
                cargando = false
            }
        onDispose { listener.remove() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = Color(0xFFD4AF37)) }
            Text("Mis pedidos", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        if (cargando) {
            item { Text("Cargando tus pedidos…", color = Color.LightGray) }
        } else if (pedidos.isEmpty()) {
            item { Text("Todavía no tienes pedidos.", color = Color.LightGray) }
        } else {
            items(pedidos, key = { it.id }) { pedido ->
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)
                ) {
                    Text(pedido.producto, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("S/ ${"%.2f".format(pedido.precio)}", color = Color(0xFFD4AF37))
                    Text("Estado: ${pedido.estado}", color = Color.LightGray)
                    if (pedido.estado == "pendiente") {
                        TextButton(
                            enabled = cancelandoId == null,
                            onClick = {
                                cancelandoId = pedido.id
                                val pedidoRef = database.collection("pedidos").document(pedido.id)
                                val productoRef = database.collection("productos").document(pedido.productoId)
                                database.runTransaction { transaccion ->
                                    val pedidoDoc = transaccion.get(pedidoRef)
                                    val productoDoc = transaccion.get(productoRef)
                                    check(pedidoDoc.getString("estado") == "pendiente") { "PEDIDO_PROCESADO" }
                                    val stock = productoDoc.getLong("stock") ?: 0L
                                    transaccion.update(pedidoRef, mapOf(
                                        "estado" to "cancelado",
                                        "actualizadoEn" to FieldValue.serverTimestamp()
                                    ))
                                    transaccion.update(productoRef, mapOf(
                                        "stock" to stock + 1,
                                        "ultimoMovimientoPedidoId" to pedido.id,
                                        "ultimoMovimientoTipo" to "cancelacion",
                                        "actualizadoEn" to FieldValue.serverTimestamp()
                                    ))
                                }.addOnSuccessListener {
                                    mensaje = "Pedido cancelado."
                                    cancelandoId = null
                                }.addOnFailureListener {
                                    mensaje = "No se pudo cancelar el pedido."
                                    cancelandoId = null
                                }
                            }
                        ) { Text(if (cancelandoId == pedido.id) "CANCELANDO…" else "CANCELAR PEDIDO") }
                    }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFD4AF37)) }
    }
}

@Composable
fun ClientProfileScreen(uid: String, nombreInicial: String, correo: String, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var nombre by remember { mutableStateOf(nombreInicial) }
    var telefono by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }
    var guardando by remember { mutableStateOf(false) }

    DisposableEffect(uid) {
        val listener = database.collection("usuarios").document(uid).addSnapshotListener { d, error ->
            if (error != null) {
                mensaje = "No se pudo cargar el perfil."
                return@addSnapshotListener
            }
            nombre = d?.getString("nombre") ?: nombreInicial
            telefono = d?.getString("telefono").orEmpty()
        }
        onDispose { listener.remove() }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = volver) { Text("← Volver", color = Color(0xFFD4AF37)) }
        Text("Mi perfil", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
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
                if (nombre.isBlank()) {
                    mensaje = "Escribe tu nombre."
                } else {
                    guardando = true
                    database.collection("usuarios").document(uid)
                        .update(mapOf("nombre" to nombre.trim(), "telefono" to telefono.trim()))
                        .addOnSuccessListener {
                            mensaje = "Perfil actualizado."
                            guardando = false
                        }
                        .addOnFailureListener {
                            mensaje = "No se pudo actualizar el perfil."
                            guardando = false
                        }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
        ) { Text(if (guardando) "GUARDANDO…" else "GUARDAR PERFIL") }
        if (mensaje.isNotBlank()) Text(mensaje, color = Color(0xFFD4AF37))
    }
}
