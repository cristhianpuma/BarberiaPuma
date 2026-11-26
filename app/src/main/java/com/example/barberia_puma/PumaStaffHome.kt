package com.example.barberia_puma

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** Shared staff home; destination menus are defined once in PumaPanelMenus. */
@Composable
internal fun PumaStaffHome(title: String, subtitle: String, today: String, pending: String,
    next: CitaBarberia?, error: String, pendingRequests: List<CitaBarberia> = emptyList(),
    processingId: String? = null, feedback: String = "", feedbackError: Boolean = false,
    onAccept: ((CitaBarberia) -> Unit)? = null, onViewPending: (() -> Unit)? = null,
    onNavigate: (String) -> Unit) {
    PumaPanelHome(title, subtitle) {
        if (error.isNotBlank()) Text(error, color = PumaPalette.Error)
        if (feedback.isNotBlank()) Text(feedback, color = if (feedbackError) PumaPalette.Error else PumaPalette.Success)
        if (onAccept != null && onViewPending != null) PumaPendingRequests(pendingRequests, processingId, onAccept, onViewPending)
        PumaStats(today, pending)
        PumaSection("Próxima atención")
        if (next != null) PumaTarjetaProximaCita(next, next.clienteNombre)
        else Text("No hay próximas citas en la agenda.", color = PumaPalette.Muted)
        PumaSection("Asesoría de estilos")
        PumaPanelMenus.styles.forEach { action -> PumaTile(action.title, action.icon) { onNavigate(action.route) } }
    }
}
