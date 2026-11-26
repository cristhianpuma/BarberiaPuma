package com.example.barberia_puma

import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

@Composable
internal fun PumaAppEntry() {
    var presenting by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(1500); presenting = false }
    Crossfade(targetState = presenting, label = "Presentación de Barbería Puma") { splash ->
        if (splash) PumaSplashScreen() else GoogleAccessApp()
    }
}

@Composable
internal fun PumaSplashScreen() {
    EntrySystemBars()
    EntryBackground() {
        Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(210.dp).entrySurface(52).padding(24.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.puma_brand), "Logo de Barbería Puma", modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(30.dp))
            Text("BARBERÍA", color = EntryMuted, fontSize = 17.sp, letterSpacing = 5.sp)
            Text("PUMA", color = EntryInk, fontSize = 52.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Spacer(Modifier.height(12.dp))
            Text("Tu estilo, nuestra pasión.", color = EntryMuted, fontSize = 15.sp)
        }
        CircularProgressIndicator(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 36.dp).size(24.dp),
            color = EntryGold, strokeWidth = 2.dp)
    }
}

@Composable
internal fun PumaLoginScreen(role: String, busy: Boolean, message: String, onRole: (String) -> Unit, onGoogle: () -> Unit) {
    var business by remember { mutableStateOf(DatosNegocio()) }
    var loading by remember { mutableStateOf(true) }
    DisposableEffect(Unit) {
        val registration = FirebaseFirestore.getInstance().collection("configuracion").document("negocio")
            .addSnapshotListener { d, _ ->
                loading = false
                if (d != null && d.exists()) business = DatosNegocio(
                    facebook = d.getString("facebook").orEmpty().ifBlank { PUMA_FACEBOOK }, instagram = d.getString("instagram").orEmpty().ifBlank { PUMA_INSTAGRAM },
                    tiktok = d.getString("tiktok").orEmpty(), mensaje = d.getString("mensaje") ?: "Tu estilo, nuestra pasión.")
            }
        onDispose { registration.remove() }
    }
    PumaLoginContent(role, busy, message, business, loading, onRole, onGoogle)
}

private val EntryGold get() = PumaPalette.Primary
private val EntryInk get() = PumaPalette.Text
private val EntryMuted get() = PumaPalette.Muted
private val EntryCloud get() = PumaPalette.Background

@Composable
internal fun EntrySystemBars() {
    val activity = androidx.activity.compose.LocalActivity.current
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        activity?.let {
            androidx.core.view.WindowCompat.getInsetsController(it.window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
        onDispose { }
    }
}

@Composable
private fun EntryBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().clipToBounds().background(PumaPalette.Background)) {
        Canvas(Modifier.fillMaxSize()) {
            val top = Offset(-25.dp.toPx(), -35.dp.toPx())
            val bottom = Offset(size.width + 80.dp.toPx(), size.height + 30.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(PumaPalette.Surface, PumaPalette.Primary), top, 150.dp.toPx()), 150.dp.toPx(), top)
            drawCircle(Color.White.copy(alpha = 0.65f), 151.dp.toPx(), top, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawCircle(Brush.radialGradient(listOf(PumaPalette.PrimaryContainer, PumaPalette.Primary), bottom, 200.dp.toPx()), 200.dp.toPx(), bottom)
            drawCircle(Color.White.copy(alpha = 0.65f), 201.dp.toPx(), bottom, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        }
        content()
    }
}

private fun Modifier.entrySurface(radius: Int = 24): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return shadow(12.dp, shape, ambientColor = PumaPalette.Shadow, spotColor = PumaPalette.Shadow)
        .background(Brush.linearGradient(listOf(PumaPalette.Surface, PumaPalette.SurfaceAlt)), shape)
        .border(1.dp, Color.White.copy(alpha = 0.95f), shape)
}

@Composable
internal fun PumaLoginContent(role: String, busy: Boolean, message: String, business: DatosNegocio,
    loadingLinks: Boolean = false, onRole: (String) -> Unit, onGoogle: () -> Unit) {
    val context = LocalContext.current
    var socialMessage by remember { mutableStateOf("") }
    val ink = PumaPalette.Text
    val muted = PumaPalette.Muted
    EntrySystemBars()
    EntryBackground() {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.size(142.dp).entrySurface(40).padding(16.dp), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.puma_brand), "Logo de Barbería Puma", modifier = Modifier.fillMaxSize())
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("BARBERÍA PUMA", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                Text("Bienvenido", color = ink, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Text("Inicia sesión para continuar", color = muted, fontSize = 13.sp, letterSpacing = 1.sp)
            }
            Column(Modifier.fillMaxWidth().entrySurface(24).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Inicio de sesión", color = ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Selecciona tu tipo de acceso", color = muted, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Cliente" to "Cliente", "Barbero" to "Barbero / Dueño").forEach { (value, label) ->
                        FilterChip(selected = role == value, onClick = { onRole(value) }, enabled = !busy,
                            label = { Text(label, fontSize = 12.sp) }, modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent,
                                selectedContainerColor = EntryGold, selectedLabelColor = PumaPalette.OnPrimary,
                                labelColor = ink, disabledLabelColor = muted))
                    }
                }
                Text("Usa tu cuenta de Google para acceder de forma segura.", color = muted, fontSize = 13.sp, lineHeight = 19.sp)
                if (role == "Barbero") Text("Acceso sujeto a autorización del dueño.", color = PumaPalette.Accent, fontSize = 12.sp)
            }
            val buttonShape = RoundedCornerShape(22.dp)
            Button(onClick = onGoogle, enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp)
                    .shadow(12.dp, buttonShape, ambientColor = EntryGold, spotColor = EntryGold)
                    .background(Brush.horizontalGradient(listOf(Color(0xFFFFE59A), PumaPalette.Primary, Color(0xFFC89F27))), buttonShape),
                shape = buttonShape, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent,
                    disabledContainerColor = PumaPalette.SurfaceAlt, contentColor = PumaPalette.OnPrimary)) {
                if (busy) CircularProgressIndicator(Modifier.size(21.dp), color = PumaPalette.OnPrimary, strokeWidth = 2.dp)
                else Icon(painterResource(R.drawable.ic_social_google), null, tint = PumaPalette.OnPrimary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(if (busy) "Conectando…" else "Continuar con Google", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            if (message.isNotBlank()) Text(message, color = PumaPalette.Accent, fontSize = 13.sp, textAlign = TextAlign.Center)
            Text("¿Primera visita? Tu cuenta se crea al continuar.", color = muted, fontSize = 12.sp, textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(Modifier.weight(1f), color = muted.copy(alpha = 0.3f))
                Text("NUESTRAS REDES", color = muted, fontSize = 10.sp, letterSpacing = 2.sp)
                HorizontalDivider(Modifier.weight(1f), color = muted.copy(alpha = 0.3f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(Triple("Facebook", R.drawable.ic_social_facebook, business.facebook),
                    Triple("Instagram", R.drawable.ic_social_instagram, business.instagram),
                    Triple("TikTok", R.drawable.ic_social_tiktok, business.tiktok)).forEach { (name, icon, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        IconButton(onClick = {
                            val uri = normalizarRedSocial(name, value)
                            if (uri == null) socialMessage = "El enlace de $name todavía no está configurado."
                            else runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                .onFailure { socialMessage = "No se pudo abrir $name en este dispositivo." }
                        }, enabled = !busy && !loadingLinks, modifier = Modifier.size(62.dp).entrySurface(20)) {
                            Icon(painterResource(icon), "Abrir $name de Barbería Puma",
                                tint = when (name) { "Facebook" -> Color(0xFF1877F2); "Instagram" -> Color(0xFFC13584); else -> ink },
                                modifier = Modifier.size(27.dp))
                        }
                        Text(name, color = muted, fontSize = 11.sp)
                    }
                }
            }
            if (socialMessage.isNotBlank()) Text(socialMessage, color = PumaPalette.Accent, fontSize = 12.sp, textAlign = TextAlign.Center)
            Text("TU ESTILO · NUESTRA PASIÓN", color = muted, fontSize = 9.sp, letterSpacing = 2.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
        }
    }
}
