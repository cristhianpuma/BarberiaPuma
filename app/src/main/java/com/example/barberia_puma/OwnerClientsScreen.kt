package com.example.barberia_puma

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore

/** Owner-only destination; Firestore retains authorization for all reads. */
@Composable
internal fun OwnerClientsScreen(volver: () -> Unit) {
    var clients by remember { mutableStateOf(emptyList<Pair<String, List<CitaBarberia>>>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val listener = FirebaseFirestore.getInstance().collection("citas").addSnapshotListener { result, failure ->
            loading = false
            error = failure != null
            if (failure == null) clients = result?.documents.orEmpty().map { d ->
                CitaBarberia(id = d.id, clienteUid = d.getString("clienteUid").orEmpty(), clienteNombre = d.getString("clienteNombre").orEmpty(),
                    clienteCorreo = d.getString("clienteCorreo").orEmpty(), servicioNombre = d.getString("servicioNombre").orEmpty(),
                    corteNombre = d.getString("corteNombre").orEmpty(), fecha = d.getString("fecha").orEmpty(),
                    hora = d.getString("hora").orEmpty(), estado = d.getString("estado").orEmpty(),
                    inicioMillis = d.getTimestamp("inicio")?.toDate()?.time ?: 0L)
            }.groupBy { it.clienteUid.ifBlank { it.clienteCorreo.ifBlank { it.clienteNombre } } }
                .map { (key, visits) -> key to visits.sortedByDescending { it.inicioMillis } }
                .sortedBy { it.second.first().clienteNombre.lowercase() }
        }
        onDispose { listener.remove() }
    }
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(onClick = volver) { Text("← Volver") }
            PumaSection("Clientes")
            Text("Clientes con reservas y su historial de atención", color = PumaPalette.Muted)
            OutlinedTextField(search, { search = it }, label = { Text("Buscar cliente") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        if (loading) item { CircularProgressIndicator() }
        if (error) item { Text("No se pudieron cargar los clientes. Revisa tu conexión y vuelve a abrir esta sección.", color = PumaPalette.Error) }
        val visible = clients.filter { (_, visits) -> visits.first().clienteNombre.contains(search, true) || visits.first().clienteCorreo.contains(search, true) }
        if (!loading && !error && visible.isEmpty()) item { Text("No hay clientes para mostrar.", color = PumaPalette.Muted) }
        items(visible, key = { it.first }) { (key, visits) ->
            Card(colors = CardDefaults.cardColors(containerColor = PumaCard)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(visits.first().clienteNombre.ifBlank { "Cliente" }, color = PumaPalette.Text, style = MaterialTheme.typography.titleMedium)
                    Text("${visits.count { it.estado == "atendida" }} atenciones realizadas", color = PumaPalette.Accent)
                    TextButton(onClick = { expanded = if (expanded == key) null else key }) { Text(if (expanded == key) "Ocultar historial" else "Ver historial") }
                    if (expanded == key) visits.filter { it.estado == "atendida" }.let { history ->
                        if (history.isEmpty()) Text("Todavía no tiene atenciones terminadas.", color = PumaPalette.Muted)
                        history.forEach { visit -> Text("${visit.fecha} · ${visit.corteNombre.ifBlank { visit.servicioNombre }}", color = PumaPalette.Muted) }
                    }
                }
            }
        }
    }
}
