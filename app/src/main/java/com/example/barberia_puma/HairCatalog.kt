package com.example.barberia_puma

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class CorteCatalogo(
    val nombre: String,
    val categoria: String,
    val descripcion: String,
    @DrawableRes val imagen: Int
) {
    val precio: Double
        get() = when (categoria) {
            "Niños" -> 20.0
            "Clásicos" -> 15.0
            "Degradados", "Jugadores" -> 25.0
            "Diseños" -> 30.0
            else -> 0.0
        }
    val duracionMinutos: Long
        get() = when (categoria) {
            "Niños", "Clásicos" -> 30L
            "Degradados", "Jugadores" -> 45L
            "Diseños" -> 60L
            else -> 60L
        }
}

internal val cortesCatalogo = listOf(
    CorteCatalogo("Low Fade infantil", "Niños", "Degradado bajo con volumen y textura en la parte superior.", R.drawable.catalogo_corte_nino),
    CorteCatalogo("Taper Fade escolar", "Niños", "Transición suave, limpia y apropiada para el colegio.", R.drawable.catalogo_corte_escolar),
    CorteCatalogo("Degradado infantil con textura", "Niños", "Laterales degradados y volumen peinado en la parte superior.", R.drawable.catalogo_nino_textura),
    CorteCatalogo("Degradado infantil con línea", "Niños", "Corte corto con degradado y línea lateral marcada.", R.drawable.catalogo_nino_linea),
    CorteCatalogo("Clásico infantil peinado", "Niños", "Estilo elegante con peinado lateral y degradado suave.", R.drawable.catalogo_nino_clasico),
    CorteCatalogo("Degradado escolar infantil", "Niños", "Corte limpio, cómodo y apropiado para el colegio.", R.drawable.catalogo_nino_escolar),
    CorteCatalogo("Buzz Fade infantil", "Niños", "Parte superior corta con degradado alto y definido.", R.drawable.catalogo_nino_buzz_fade),
    CorteCatalogo("Crop Fade infantil", "Niños", "Flequillo corto, contornos marcados y laterales degradados.", R.drawable.catalogo_nino_crop_fade),
    CorteCatalogo("Corte clásico", "Clásicos", "Acabado elegante para cualquier ocasión.", R.drawable.catalogo_corte_clasico),
    CorteCatalogo("Corte cuadrado", "Clásicos", "Contornos rectos y acabado masculino.", R.drawable.catalogo_corte_cuadrado),
    CorteCatalogo("Corte militar", "Clásicos", "Muy corto, práctico y uniforme.", R.drawable.catalogo_corte_militar),
    CorteCatalogo("Buzz Cut", "Clásicos", "Corte corto uniforme y de bajo mantenimiento.", R.drawable.catalogo_buzz_cut),
    CorteCatalogo("Side Part suave", "Clásicos", "Peinado lateral tradicional con transición suave y limpia.", R.drawable.catalogo_clasico_side_part_suave),
    CorteCatalogo("Side Part marcado", "Clásicos", "Raya lateral definida con contornos precisos.", R.drawable.catalogo_clasico_side_part_marcado),
    CorteCatalogo("Side Part con Fade", "Clásicos", "Peinado clásico con degradado lateral y acabado pulido.", R.drawable.catalogo_clasico_side_part_fade),
    CorteCatalogo("Corte ejecutivo clásico", "Clásicos", "Estilo formal peinado de lado para una apariencia elegante.", R.drawable.catalogo_clasico_ejecutivo),
    CorteCatalogo("Low Fade", "Degradados", "Degradado bajo y suave cerca de la nuca.", R.drawable.catalogo_low_fade),
    CorteCatalogo("Mid Fade", "Degradados", "Degradado equilibrado a media altura.", R.drawable.catalogo_mid_fade),
    CorteCatalogo("High Fade", "Degradados", "Contraste alto con laterales muy limpios.", R.drawable.catalogo_high_fade),
    CorteCatalogo("Taper Fade", "Degradados", "Transición gradual en patillas y nuca.", R.drawable.catalogo_taper_fade),
    CorteCatalogo("French Crop texturizado", "Clásicos", "Parte superior texturizada con flequillo corto.", R.drawable.catalogo_french_crop),
    CorteCatalogo("Pompadour con Fade", "Degradados", "Volumen superior peinado con laterales degradados.", R.drawable.catalogo_pompadour),
    CorteCatalogo("Side Part con Taper", "Clásicos", "Peinado lateral con transición gradual en patillas y nuca.", R.drawable.catalogo_side_part),
    CorteCatalogo("Burst Fade", "Degradados", "Transición redondeada alrededor de la oreja.", R.drawable.catalogo_burst_fade),
    CorteCatalogo("Mid Fade con barba", "Degradados", "Degradado medio limpio con acabado conectado a la barba.", R.drawable.catalogo_deg_mid_barba),
    CorteCatalogo("Burst Fade rizado", "Degradados", "Degradado semicircular con volumen y textura rizada.", R.drawable.catalogo_deg_burst_rizado),
    CorteCatalogo("High Skin Fade", "Degradados", "Degradado alto a piel con parte superior corta y definida.", R.drawable.catalogo_deg_high_skin),
    CorteCatalogo("Low Taper rizado", "Degradados", "Transición baja y suave con rizos abundantes.", R.drawable.catalogo_deg_low_taper_rizado),
    CorteCatalogo("Taper rizado posterior", "Degradados", "Acabado natural en nuca con volumen rizado.", R.drawable.catalogo_deg_taper_rizado_posterior),
    CorteCatalogo("Mid Fade texturizado", "Degradados", "Degradado medio con textura marcada en la parte superior.", R.drawable.catalogo_deg_mid_texturizado),
    CorteCatalogo("Drop Fade posterior", "Degradados", "Degradado curvo que desciende hacia la nuca.", R.drawable.catalogo_deg_drop_posterior),
    CorteCatalogo("Low Fade texturizado", "Degradados", "Degradado bajo con textura corta y contornos limpios.", R.drawable.catalogo_deg_low_texturizado),
    CorteCatalogo("Mid Fade clásico", "Degradados", "Transición media equilibrada con acabado tradicional.", R.drawable.catalogo_deg_mid_clasico),
    CorteCatalogo("Mid Fade peinado", "Degradados", "Degradado medio con parte superior peinada y pulida.", R.drawable.catalogo_deg_mid_peinado),
    CorteCatalogo("Low Fade lateral", "Degradados", "Degradado bajo visto de perfil con acabado preciso.", R.drawable.catalogo_deg_low_lateral),
    CorteCatalogo("Low Taper texturizado", "Degradados", "Taper bajo con volumen y textura natural.", R.drawable.catalogo_deg_low_taper_texturizado),
    CorteCatalogo("Taper Fade clásico", "Degradados", "Transición suave con contornos definidos.", R.drawable.catalogo_deg_taper_clasico),
    CorteCatalogo("Taper con volumen", "Degradados", "Taper bajo con mayor volumen peinado en la parte superior.", R.drawable.catalogo_deg_taper_volumen),
    CorteCatalogo("Corte de jugador", "Jugadores", "Estilo inspirado en futbolistas actuales.", R.drawable.catalogo_jugadores),
    CorteCatalogo("Mohawk Fade de Neymar", "Jugadores", "Mohawk corto con laterales degradados.", R.drawable.catalogo_jugador_neymar_mohawk),
    CorteCatalogo("Rizado Fade de Bellingham", "Jugadores", "Rizos cortos con degradado limpio en los laterales.", R.drawable.catalogo_jugador_bellingham_rizado),
    CorteCatalogo("Mohawk corto de Neymar", "Jugadores", "Franja rizada corta con transición alta.", R.drawable.catalogo_jugador_neymar_mohawk_corto),
    CorteCatalogo("Crop Fade de Messi", "Jugadores", "Parte superior corta y texturizada con degradado bajo.", R.drawable.catalogo_jugador_messi_crop),
    CorteCatalogo("Peinado Fade de Cristiano", "Jugadores", "Peinado hacia atrás con laterales cortos.", R.drawable.catalogo_jugador_ronaldo_peinado),
    CorteCatalogo("Buzz con línea de Cristiano", "Jugadores", "Corte corto con degradado alto y línea lateral.", R.drawable.catalogo_jugador_ronaldo_linea),
    CorteCatalogo("Clásico Fade de Cristiano", "Jugadores", "Peinado clásico corto con transición suave.", R.drawable.catalogo_jugador_ronaldo_clasico),
    CorteCatalogo("Side Part de Cristiano", "Jugadores", "Raya lateral marcada con volumen peinado.", R.drawable.catalogo_jugador_ronaldo_side_part),
    CorteCatalogo("Texturizado Fade de Messi", "Jugadores", "Textura corta superior con laterales degradados.", R.drawable.catalogo_jugador_messi_texturizado),
    CorteCatalogo("French Crop de Enzo", "Jugadores", "Flequillo recto y corto con degradado medio.", R.drawable.catalogo_jugador_enzo_crop),
    CorteCatalogo("Side Part de Ramos", "Jugadores", "Peinado lateral elegante con laterales cortos.", R.drawable.catalogo_jugador_ramos_side_part),
    CorteCatalogo("Skin Fade de Foden", "Jugadores", "Degradado a piel con acabado superior definido.", R.drawable.catalogo_jugador_foden_skin_fade),
    CorteCatalogo("Rizado de Lamine Yamal", "Jugadores", "Rizos con puntas claras y volumen natural.", R.drawable.catalogo_jugador_yamal_rizado),
    CorteCatalogo("Buzz Fade de Mbappé", "Jugadores", "Corte muy corto con ondas y degradado limpio.", R.drawable.catalogo_jugador_mbappe_buzz),
    CorteCatalogo("Taper de Dybala", "Jugadores", "Parte superior corta con transición baja y limpia.", R.drawable.catalogo_jugador_dybala_taper),
    CorteCatalogo("Buzz Fade de Foden", "Jugadores", "Corte uniforme corto con degradado medio.", R.drawable.catalogo_jugador_foden_buzz),
    CorteCatalogo("Rizado Fade de Neymar", "Jugadores", "Rizos definidos con laterales degradados.", R.drawable.catalogo_jugador_neymar_rizado),
    CorteCatalogo("Mullet húmedo de jugador", "Jugadores", "Cabello húmedo con longitud posterior y laterales cortos.", R.drawable.catalogo_jugador_mullet_humedo),
    CorteCatalogo("Crop texturizado de Gavi", "Jugadores", "Volumen frontal texturizado con laterales rebajados.", R.drawable.catalogo_jugador_gavi_texturizado),
    CorteCatalogo("Mohawk rizado de Vinícius", "Jugadores", "Volumen rizado central con degradado alto.", R.drawable.catalogo_jugador_vinicius_mohawk),
    CorteCatalogo("Mohawk rizado de Neymar", "Jugadores", "Rizos cortos en franja central con laterales a piel.", R.drawable.catalogo_jugador_neymar_rizado_mohawk),
    CorteCatalogo("Fade rizado de Bellingham", "Jugadores", "Rizos cortos definidos con degradado progresivo.", R.drawable.catalogo_jugador_bellingham_fade),
    CorteCatalogo("Degradado con diseño", "Diseños", "Degradado personalizado con líneas artísticas.", R.drawable.catalogo_diseno),
    CorteCatalogo("Diseño en V posterior", "Diseños", "Doble contorno en V marcado sobre la nuca.", R.drawable.catalogo_diseno_v_posterior),
    CorteCatalogo("Doble curva posterior", "Diseños", "Dos líneas curvas que recorren el degradado posterior.", R.drawable.catalogo_diseno_doble_curva_posterior),
    CorteCatalogo("Triple línea diagonal", "Diseños", "Tres líneas diagonales sobre un degradado bajo.", R.drawable.catalogo_diseno_triple_linea),
    CorteCatalogo("Línea lateral larga", "Diseños", "Línea curva continua sobre un degradado alto.", R.drawable.catalogo_diseno_linea_lateral),
    CorteCatalogo("Curva con flechas", "Diseños", "Diseño curvo lateral terminado en líneas tipo flecha.", R.drawable.catalogo_diseno_curva_flechas),
    CorteCatalogo("Doble diagonal", "Diseños", "Dos líneas diagonales limpias junto al degradado.", R.drawable.catalogo_diseno_doble_diagonal)
)

@Composable
fun HairCatalogScreen(
    volver: () -> Unit,
    onAgendar: ((CorteCatalogo) -> Unit)? = null
) {
    val dorado = PumaPalette.Primary
    val categorias = remember { listOf("Niños", "Clásicos", "Degradados", "Jugadores", "Diseños", "Todos") }
    var categoria by rememberSaveable { mutableStateOf("Niños") }
    var corteSeleccionado by remember { mutableStateOf<CorteCatalogo?>(null) }
    val visibles = remember(categoria) {
        if (categoria == "Todos") cortesCatalogo else cortesCatalogo.filter { it.categoria == categoria }
    }

    corteSeleccionado?.let { corte ->
        AlertDialog(
            onDismissRequest = { corteSeleccionado = null },
            title = { Text(corte.nombre, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painter = painterResource(corte.imagen),
                        contentDescription = corte.nombre,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        contentScale = ContentScale.Crop
                    )
                    Text(corte.descripcion)
                    if (corte.precio > 0) {
                        Text(
                            "S/ ${"%.2f".format(corte.precio)} · ${corte.duracionMinutos} minutos",
                            color = PumaPalette.Accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            confirmButton = {
                if (onAgendar != null) {
                    Button(
                        onClick = { corteSeleccionado = null; onAgendar(corte) },
                        colors = ButtonDefaults.buttonColors(containerColor = dorado, contentColor = PumaPalette.OnPrimary)
                    ) { Text("RESERVAR CITA") }
                }
            },
            dismissButton = { TextButton(onClick = { corteSeleccionado = null }) { Text("Cerrar") } }
        )
    }

    Column(Modifier.fillMaxSize().background(PumaPalette.Background)) {
        Column(Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text("Catálogo de cortes", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Explora estilos y elige tu favorito.", color = PumaPalette.Muted)
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categorias.size) { indice ->
                    val item = categorias[indice]
                    FilterChip(
                        selected = categoria == item,
                        onClick = { categoria = item },
                        label = { Text(item) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = dorado,
                            selectedLabelColor = PumaPalette.OnPrimary,
                            labelColor = PumaPalette.Text
                        )
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(visibles, key = { it.nombre }) { corte ->
                Column(
                    Modifier.background(PumaPalette.Surface, RoundedCornerShape(14.dp))
                        .border(1.dp, dorado.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable { corteSeleccionado = corte }
                        .padding(8.dp)
                ) {
                    Image(
                        painter = painterResource(corte.imagen),
                        contentDescription = corte.nombre,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        contentScale = ContentScale.Crop
                    )
                    Text(corte.nombre, color = PumaPalette.Text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(6.dp))
                    Text(corte.categoria, color = PumaPalette.Accent, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
                    Text(
                        "S/ ${"%.2f".format(corte.precio)} · ${corte.duracionMinutos} min",
                        color = PumaPalette.Text,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
            if (onAgendar != null) {
                item {
                    Column(
                        Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(14.dp)).padding(14.dp)
                    ) {
                        Text("¿Tienes otro corte?", color = PumaPalette.Text, fontWeight = FontWeight.Bold)
                        Text("Puedes llevar una imagen de referencia.", color = PumaPalette.Muted, fontSize = 13.sp)
                        OutlinedButton(
                            onClick = { onAgendar(CorteCatalogo("Otro corte / Llevar referencia", "Personalizado", "", R.drawable.barberia_icon)) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) { Text("OTRO CORTE", color = PumaPalette.Accent) }
                    }
                }
            }
        }
    }
}
