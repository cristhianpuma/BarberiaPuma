package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

@Composable
fun ReportsScreen(volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var ventas by remember { mutableStateOf(emptyList<VentaBarberia>()) }
    var citas by remember { mutableStateOf(emptyList<CitaNegocio>()) }
    var productos by remember { mutableStateOf(emptyList<ProductoInventario>()) }
    var mensaje by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val ventasListener = database.collection("ventas").addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudieron cargar las ventas del reporte."
                return@addSnapshotListener
            }
            ventas = resultado?.documents?.map { d ->
                VentaBarberia(
                    id = d.id,
                    citaId = d.getString("citaId").orEmpty(),
                    servicioNombre = d.getString("servicioNombre").orEmpty(),
                    clienteNombre = d.getString("clienteNombre").orEmpty(),
                    barberoUid = d.getString("barberoUid").orEmpty(),
                    barberoNombre = d.getString("barberoNombre").orEmpty(),
                    metodo = d.getString("metodo").orEmpty(),
                    monto = d.getDouble("monto") ?: 0.0,
                    tipo = d.getString("tipo") ?: "servicio",
                    pedidoId = d.getString("pedidoId").orEmpty()
                )
            }.orEmpty()
        }
        val citasListener = database.collection("citas").addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudieron cargar las citas del reporte."
                return@addSnapshotListener
            }
            citas = resultado?.documents?.map { d ->
                CitaNegocio(
                    id = d.id,
                    clienteNombre = d.getString("clienteNombre").orEmpty(),
                    clienteCorreo = d.getString("clienteCorreo").orEmpty(),
                    servicioNombre = d.getString("servicioNombre").orEmpty(),
                    fecha = d.getString("fecha").orEmpty(),
                    hora = d.getString("hora").orEmpty(),
                    estado = d.getString("estado").orEmpty(),
                    precio = d.getDouble("servicioPrecio") ?: 0.0,
                    barberoUid = d.getString("barberoUid").orEmpty()
                )
            }.orEmpty()
        }
        val inventarioListener = database.collection("inventario").addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudo cargar el inventario del reporte."
                return@addSnapshotListener
            }
            productos = resultado?.documents?.mapNotNull { d ->
                if (d.getBoolean("archivado") == true) {
                    null
                } else {
                    ProductoInventario(
                        id = d.id,
                        nombre = d.getString("nombre").orEmpty(),
                        cantidad = d.getLong("cantidad") ?: 0L,
                        costoUnitario = d.getDouble("costoUnitario") ?: 0.0
                    )
                }
            }.orEmpty()
        }
        onDispose { ventasListener.remove(); citasListener.remove(); inventarioListener.remove() }
    }

    val total = ventas.sumOf { it.monto }
    val ventasServicios = ventas.filter { it.tipo != "producto" }
    val ventasProductos = ventas.filter { it.tipo == "producto" }
    val metodos = ventas.groupBy { it.metodo.ifBlank { "Sin método" } }
    val barberos = ventasServicios.groupBy { it.barberoNombre.ifBlank { "Sin asignar" } }
    val stockBajo = productos.filter { it.cantidad <= 5 }

    LazyColumn(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver al panel", color = Color(0xFFD4AF37)) }
            Text("Reportes", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Resumen general de Barbería Puma.", color = Color.LightGray)
        }
        if (mensaje.isNotBlank()) {
            item { Text(mensaje, color = Color(0xFFFF8A80)) }
        }
        item {
            ReportCard(
                "Resumen",
                "Ventas: S/ ${"%.2f".format(total)}\n" +
                    "Servicios cobrados: ${ventasServicios.size} · S/ ${"%.2f".format(ventasServicios.sumOf { it.monto })}\n" +
                    "Productos entregados: ${ventasProductos.size} · S/ ${"%.2f".format(ventasProductos.sumOf { it.monto })}\n" +
                    "Citas totales: ${citas.size}\n" +
                    "Pendientes: ${citas.count { it.estado == "pendiente" }}\n" +
                    "Confirmadas: ${citas.count { it.estado == "confirmada" }}\n" +
                    "Atendidas: ${citas.count { it.estado == "atendida" }}\n" +
                    "Canceladas o rechazadas: ${citas.count { it.estado in listOf("cancelada", "rechazada") }}"
            )
        }
        item { Text("VENTAS POR MÉTODO", color = Color.White, fontWeight = FontWeight.Bold) }
        if (metodos.isEmpty()) item { Text("Sin ventas registradas.", color = Color.LightGray) }
        else items(metodos.entries.toList(), key = { it.key }) { grupo ->
            ReportCard(grupo.key, "${grupo.value.size} cobros · S/ ${"%.2f".format(grupo.value.sumOf { it.monto })}")
        }
        item { Text("RENDIMIENTO POR BARBERO", color = Color.White, fontWeight = FontWeight.Bold) }
        if (barberos.isEmpty()) item { Text("Sin actividad registrada.", color = Color.LightGray) }
        else items(barberos.entries.toList(), key = { it.key }) { grupo ->
            ReportCard(grupo.key, "${grupo.value.size} servicios · S/ ${"%.2f".format(grupo.value.sumOf { it.monto })}")
        }
        item { Text("ALERTA DE INVENTARIO", color = Color.White, fontWeight = FontWeight.Bold) }
        if (stockBajo.isEmpty()) item { Text("No hay productos con poco stock.", color = Color.LightGray) }
        else items(stockBajo, key = { it.id }) { producto ->
            ReportCard(producto.nombre, "Quedan ${producto.cantidad} unidades")
        }
    }
}

@Composable
private fun ReportCard(titulo: String, detalle: String) {
    Column(
        Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)
    ) {
        Text(titulo, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(detalle, color = Color(0xFFD4AF37), modifier = Modifier.padding(top = 6.dp))
    }
}
