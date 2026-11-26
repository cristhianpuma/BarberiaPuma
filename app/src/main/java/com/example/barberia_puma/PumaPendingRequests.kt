package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PumaPendingRequests(requests: List<CitaBarberia>, processingId: String?,
    onAccept: (CitaBarberia) -> Unit, onViewAgenda: () -> Unit) {
    if (requests.isEmpty()) return
    Column(Modifier.fillMaxWidth().background(PumaPalette.PrimaryContainer, RoundedCornerShape(18.dp))
        .border(1.dp, PumaPalette.Primary, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (requests.size == 1) "Tienes una nueva solicitud" else "Tienes ${requests.size} solicitudes pendientes",
            color = PumaPalette.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("Revisa la reserva y acéptala aquí mismo.", color = PumaPalette.Muted, fontSize = 13.sp)
        requests.take(3).forEach { request ->
            Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onViewAgenda).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(request.clienteNombre.ifBlank { "Cliente" }, color = PumaPalette.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(request.servicioNombre.ifBlank { request.corteNombre }.ifBlank { "Servicio reservado" }, color = PumaPalette.Text, fontSize = 15.sp)
                Text("${request.fecha} · ${horaParaMostrar(request.horaVisible, request.hora)}", color = PumaPalette.Accent, fontSize = 14.sp)
                Button(onClick = { onAccept(request) }, enabled = processingId == null,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)) {
                    Text(if (processingId == request.id) "Aceptando reserva…" else "Aceptar reserva", fontWeight = FontWeight.Bold)
                }
            }
        }
        TextButton(onClick = onViewAgenda, modifier = Modifier.fillMaxWidth()) {
            Text(if (requests.size > 3) "Ver todas las solicitudes en Agenda" else "Ver detalles en Agenda")
        }
    }
}
