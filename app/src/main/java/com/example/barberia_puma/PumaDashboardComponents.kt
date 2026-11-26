package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val PumaGold get() = PumaPalette.Primary
internal val PumaBackground get() = PumaPalette.Background
internal val PumaCard get() = PumaPalette.Surface
@Composable
internal fun PumaPanelFrame(items: List<PumaNavigationItem>, selected: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(PumaBackground).safeDrawingPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        PumaBottomNavigation(items, selected)
    }
}

@Composable
internal fun PumaPanelHome(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(PumaPalette.SurfaceAlt, PumaPalette.Surface)), RoundedCornerShape(20.dp))
                    .border(1.dp, PumaPalette.Border, RoundedCornerShape(20.dp)).padding(vertical = 18.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.Image(
                    painterResource(R.drawable.puma_brand), null,
                    modifier = Modifier.width(68.dp).height(88.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                )
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text("BARBERÍA", color = PumaPalette.Muted, fontSize = 12.sp,
                        letterSpacing = 2.sp, fontWeight = FontWeight.Medium)
                    Text("PUMA", color = PumaPalette.Accent, fontSize = 38.sp,
                        letterSpacing = 2.sp, lineHeight = 42.sp, fontWeight = FontWeight.Black)
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(title, color = PumaPalette.Text, fontSize = 30.sp,
                    lineHeight = 36.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = PumaPalette.Muted, fontSize = 14.sp, lineHeight = 21.sp)
            }
        }
        content()
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun PumaSection(title: String) { Text(title, color = PumaPalette.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold) }

@Composable
internal fun PumaTile(text: String, icon: PumaNavigationIcon, modifier: Modifier = Modifier, subtitle: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(modifier.fillMaxWidth().heightIn(min = 66.dp).clip(shape).background(PumaCard)
        .border(1.dp, PumaPalette.Border, shape).clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon.resource), null, tint = PumaPalette.Text, modifier = Modifier.size(25.dp))
        Column(Modifier.weight(1f)) {
            Text(text, color = PumaPalette.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            subtitle?.let { Text(it, color = PumaPalette.Muted, fontSize = 12.sp) }
        }
    }
}

@Composable
internal fun PumaTileRow(left: @Composable (Modifier) -> Unit, right: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        left(Modifier.weight(1f).fillMaxHeight()); right(Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
internal fun PumaStats(today: String, pending: String) {
    PumaTileRow(left = { m -> PumaStat(today, "Citas de hoy", PumaNavigationIcon.CALENDAR, m) },
        right = { m -> PumaStat(pending, "Pendientes", PumaNavigationIcon.HISTORY, m) })
}

@Composable
private fun PumaStat(value: String, label: String, icon: PumaNavigationIcon, modifier: Modifier) {
    Row(modifier.background(PumaCard, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(icon.resource), null, tint = PumaPalette.Text, modifier = Modifier.size(25.dp))
        Column { Text(value, color = PumaPalette.Text, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text(label, color = PumaPalette.Muted, fontSize = 12.sp) }
    }
}

@Composable
internal fun PumaTarjetaProximaCita(cita: CitaBarberia, persona: String, abrirAgenda: (() -> Unit)? = null) {
    val confirmed = cita.estado == "confirmada"
    Column(Modifier.fillMaxWidth().background(PumaCard, RoundedCornerShape(16.dp))
        .border(1.dp, PumaPalette.Border, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Próxima cita", color = PumaPalette.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(if (confirmed) "Confirmada" else "Pendiente", color = if (confirmed) PumaPalette.Success else PumaPalette.Accent,
                fontSize = 11.sp, modifier = Modifier.background(if (confirmed) PumaPalette.SuccessContainer else PumaPalette.PrimaryContainer, RoundedCornerShape(8.dp)).padding(7.dp))
        }
        Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = PumaPalette.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = PumaPalette.Muted, fontSize = 14.sp)
        if (persona.isNotBlank()) Text(persona, color = PumaPalette.Muted, fontSize = 13.sp)
        if (abrirAgenda != null) OutlinedButton(onClick = abrirAgenda, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, PumaGold)) { Text("Ver detalle", color = PumaPalette.Accent) }
    }
}

@Composable
internal fun PumaAccionPrincipal(texto: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PumaGold, contentColor = PumaPalette.OnPrimary)) {
        Icon(painterResource(R.drawable.ic_puma_calendar), null, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(10.dp))
        Text(texto, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}


@Composable
internal fun PumaVisitCard(business: DatosNegocio, hours: String) {
    Column(
        Modifier.fillMaxWidth().background(PumaCard, RoundedCornerShape(18.dp))
            .border(1.dp, PumaPalette.Border, RoundedCornerShape(18.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Visítanos", color = PumaPalette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (business.mensaje.isNotBlank()) Text(business.mensaje, color = PumaPalette.Accent, fontSize = 13.sp)
        HorizontalDivider(color = PumaPalette.Border)
        PumaBusinessDetail("Horario de atención", hours, PumaNavigationIcon.HISTORY)
        if (business.direccion.isNotBlank()) PumaBusinessDetail("Ubicación", business.direccion, PumaNavigationIcon.HOME)
        if (business.telefono.isNotBlank()) PumaBusinessDetail("Contacto", business.telefono, PumaNavigationIcon.PROFILE)
    }
}

@Composable
private fun PumaBusinessDetail(label: String, value: String, icon: PumaNavigationIcon) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon.resource), null, tint = PumaPalette.Accent, modifier = Modifier.size(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = PumaPalette.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = PumaPalette.Muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}
