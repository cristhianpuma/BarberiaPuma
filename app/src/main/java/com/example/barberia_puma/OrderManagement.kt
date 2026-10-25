package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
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

private data class PedidoAdmin(
    val id: String,
    val clienteUid: String,
    val cliente: String,
    val correo: String,
    val productoId: String,
    val producto: String,
    val precio: Double,
    val estado: String
)

@Composable
fun OrderManagementScreen(
    duenoUid: String,
    duenoNombre: String,
    duenoCorreo: String,
    volver: () -> Unit
) {
    val database = remember { FirebaseFirestore.getInstance() }
    var pedidos by remember { mutableStateOf(emptyList<PedidoAdmin>()) }
    var filtro by remember { mutableStateOf("pendiente") }
    var procesando by remember { mutableStateOf<String?>(null) }
    var mensaje by remember { mutableStateOf("") }
    var cargando by remember { mutableStateOf(true) }
    var pedidoPorEntregar by remember { mutableStateOf<PedidoAdmin?>(null) }

    DisposableEffect(Unit) {
        val listener = database.collection("pedidos").addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudieron cargar los pedidos."
                cargando = false
                return@addSnapshotListener
            }
            pedidos = resultado?.documents
                ?.sortedByDescending { it.getTimestamp("creadoEn")?.seconds ?: 0L }
                ?.map { d ->
                    PedidoAdmin(
                        id = d.id,
                        clienteUid = d.getString("clienteUid").orEmpty(),
                        cliente = d.getString("clienteNombre").orEmpty(),
                        correo = d.getString("clienteCorreo").orEmpty(),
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

    fun cambiarEstado(pedido: PedidoAdmin, nuevoEstado: String, metodoPago: String = "") {
        if (procesando != null) return
        procesando = pedido.id
        mensaje = ""
        val pedidoRef = database.collection("pedidos").document(pedido.id)
        if (nuevoEstado == "cancelado") {
            val productoRef = database.collection("productos").document(pedido.productoId)
            database.runTransaction { transaccion ->
                val pedidoDoc = transaccion.get(pedidoRef)
                val productoDoc = transaccion.get(productoRef)
                check(pedidoDoc.getString("estado") !in listOf("entregado", "cancelado"))
                transaccion.update(pedidoRef, mapOf(
                    "estado" to "cancelado",
                    "actualizadoEn" to FieldValue.serverTimestamp()
                ))
                transaccion.update(productoRef, mapOf(
                    "stock" to ((productoDoc.getLong("stock") ?: 0L) + 1L),
                    "ultimoMovimientoPedidoId" to pedido.id,
                    "ultimoMovimientoTipo" to "cancelacion",
                    "actualizadoEn" to FieldValue.serverTimestamp()
                ))
            }.addOnSuccessListener {
                mensaje = "Pedido cancelado y stock restaurado."
                procesando = null
            }.addOnFailureListener {
                mensaje = "No se pudo cancelar el pedido."
                procesando = null
            }
        } else if (nuevoEstado == "entregado") {
            val inventarioRef = database.collection("inventario").document(pedido.productoId)
            val ventaRef = database.collection("ventas").document("pedido_${pedido.id}")
            database.runTransaction { transaccion ->
                val pedidoDoc = transaccion.get(pedidoRef)
                val inventarioDoc = transaccion.get(inventarioRef)
                check(pedidoDoc.getString("estado") == "listo")
                val cantidad = inventarioDoc.getLong("cantidad") ?: 0L
                check(cantidad > 0L) { "SIN_STOCK_FISICO" }
                transaccion.update(pedidoRef, mapOf(
                    "estado" to "entregado",
                    "actualizadoEn" to FieldValue.serverTimestamp()
                ))
                transaccion.update(inventarioRef, mapOf(
                    "cantidad" to cantidad - 1L,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                ))
                transaccion.set(ventaRef, mapOf(
                    "pedidoId" to pedido.id,
                    "citaId" to "",
                    "tipo" to "producto",
                    "servicioNombre" to pedido.producto,
                    "clienteNombre" to pedido.cliente,
                    "clienteUid" to pedido.clienteUid,
                    "barberoUid" to duenoUid,
                    "barberoNombre" to duenoNombre,
                    "barberoCorreo" to duenoCorreo,
                    "metodo" to metodoPago,
                    "monto" to pedido.precio,
                    "porcentajeComision" to 0.0,
                    "comisionMonto" to 0.0,
                    "creadoEn" to FieldValue.serverTimestamp()
                ))
            }.addOnSuccessListener {
                mensaje = "Pedido entregado e inventario actualizado."
                procesando = null
            }.addOnFailureListener { error ->
                mensaje = if (error.message?.contains("SIN_STOCK_FISICO") == true) {
                    "No hay stock físico para entregar este pedido."
                } else "No se pudo entregar el pedido."
                procesando = null
            }
        } else {
            val estadoEsperado = when (nuevoEstado) {
                "preparando" -> "pendiente"
                "listo" -> "preparando"
                else -> ""
            }
            database.runTransaction { transaccion ->
                val pedidoActual = transaccion.get(pedidoRef)
                check(estadoEsperado.isNotBlank() && pedidoActual.getString("estado") == estadoEsperado) {
                    "ESTADO_CAMBIO"
                }
                transaccion.update(pedidoRef, mapOf(
                    "estado" to nuevoEstado,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                ))
            }.addOnSuccessListener {
                mensaje = "Estado del pedido actualizado."
                procesando = null
            }.addOnFailureListener {
                mensaje = "El pedido cambió de estado. Actualiza la pantalla e inténtalo nuevamente."
                procesando = null
            }
        }
    }

    pedidoPorEntregar?.let { pedido ->
        AlertDialog(
            onDismissRequest = { if (procesando == null) pedidoPorEntregar = null },
            title = { Text("Registrar entrega") },
            text = { Text("Selecciona cómo pagó ${pedido.cliente} por ${pedido.producto}.") },
            confirmButton = {
                Column {
                    listOf("Efectivo", "Yape", "Plin", "Tarjeta").chunked(2).forEach { fila ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            fila.forEach { metodo ->
                                Button(
                                    enabled = procesando == null,
                                    onClick = {
                                        pedidoPorEntregar = null
                                        cambiarEstado(pedido, "entregado", metodo)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text(metodo) }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = procesando == null,
                    onClick = { pedidoPorEntregar = null }
                ) { Text("Cancelar") }
            }
        )
    }

    val visibles = if (filtro == "todos") pedidos else pedidos.filter { it.estado == filtro }
    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver al panel", color = Color(0xFFD4AF37)) }
            Text("Pedidos", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Prepara y entrega las reservas de productos.", color = Color.LightGray)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("pendiente", "preparando", "listo", "todos").forEach { estado ->
                    Button(
                        onClick = { filtro = estado },
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (filtro == estado) Color(0xFFD4AF37) else Color(0xFF2A2A2A),
                            contentColor = if (filtro == estado) Color.Black else Color.White
                        )
                    ) { Text(estado.uppercase(), fontSize = 9.sp) }
                }
            }
        }
        if (cargando) {
            item { Text("Cargando pedidos…", color = Color.LightGray) }
        } else if (visibles.isEmpty()) {
            item { Text("No hay pedidos en esta sección.", color = Color.LightGray) }
        } else {
            items(visibles, key = { it.id }) { pedido ->
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)
                ) {
                    Text(pedido.producto, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("${pedido.cliente} · ${pedido.correo}", color = Color.LightGray)
                    Text("S/ ${"%.2f".format(pedido.precio)} · ${pedido.estado.uppercase()}", color = Color(0xFFD4AF37))
                    when (pedido.estado) {
                        "pendiente" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = procesando == null,
                                onClick = { cambiarEstado(pedido, "preparando") },
                                modifier = Modifier.weight(1f)
                            ) { Text("PREPARAR") }
                            Button(
                                enabled = procesando == null,
                                onClick = { cambiarEstado(pedido, "cancelado") },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                            ) { Text("CANCELAR") }
                        }
                        "preparando" -> Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = procesando == null,
                                onClick = { cambiarEstado(pedido, "listo") },
                                modifier = Modifier.weight(1f)
                            ) { Text("MARCAR LISTO") }
                            Button(
                                enabled = procesando == null,
                                onClick = { cambiarEstado(pedido, "cancelado") },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                            ) { Text("CANCELAR") }
                        }
                        "listo" -> Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = procesando == null,
                                onClick = { if (procesando == null) pedidoPorEntregar = pedido },
                                modifier = Modifier.weight(1f)
                            ) { Text("ENTREGAR") }
                            Button(
                                enabled = procesando == null,
                                onClick = { cambiarEstado(pedido, "cancelado") },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF555555))
                            ) { Text("CANCELAR") }
                        }
                    }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFD4AF37)) }
    }
}
