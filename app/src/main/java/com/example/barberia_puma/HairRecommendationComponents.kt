package com.example.barberia_puma

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer

private fun nombreNormalizado(nombre: String) = Normalizer.normalize(nombre.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
internal fun referenciaCorte(nombre: String, catalogo: List<CorteCatalogo> = cortesCatalogo): CorteCatalogo? =
    catalogo.firstOrNull { nombreNormalizado(it.nombre) == nombreNormalizado(nombre) }
internal fun enlaceReferenciaCorte(nombre: String) = "https://www.google.com/search?tbm=isch&q=" + java.net.URLEncoder.encode("$nombre corte de cabello", "UTF-8")

@Composable
internal fun TarjetaCorteSugerido(corte: CorteSugerido, principal: Boolean, referencia: CorteCatalogo? = referenciaCorte(corte.nombre)) {
    val context = LocalContext.current
    var error by remember(corte.nombre) { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(16.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (principal) "SUGERENCIA PRINCIPAL" else "OTRA OPCIÓN PARA REVISAR", color = PumaPalette.Accent, fontWeight = FontWeight.Bold)
        Text(corte.nombre, color = PumaPalette.Text, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        if (referencia != null) {
            Image(painterResource(referencia.imagen), contentDescription = "Referencia del catálogo: ${corte.nombre}",
                modifier = Modifier.fillMaxWidth().height(230.dp), contentScale = ContentScale.Crop)
            Text("Imagen de referencia del catálogo; no es una simulación sobre el cliente.", color = PumaPalette.Muted, fontSize = 12.sp)
        } else {
            Text("Este corte aún no tiene una imagen en nuestro catálogo.", color = PumaPalette.Muted)
            OutlinedButton(onClick = {
                try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(enlaceReferenciaCorte(corte.nombre)))) }
                catch (_: ActivityNotFoundException) { error = "No se encontró un navegador para abrir la referencia." }
            }, modifier = Modifier.fillMaxWidth()) { Text("Buscar referencia en Internet") }
            if (error.isNotBlank()) Text(error, color = PumaPalette.Error)
        }
        Text(corte.explicacion, color = PumaPalette.Text)
        if (corte.indicaciones.isNotBlank()) {
            Text("Acabado para el barbero", color = PumaPalette.Accent, fontWeight = FontWeight.Bold)
            Text(corte.indicaciones, color = PumaPalette.Text)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> OpcionesCabello(titulo: String, opciones: List<T>, seleccion: T?, etiqueta: (T) -> String, onSelect: (T) -> Unit) {
    Text(titulo, color = PumaPalette.Text, fontWeight = FontWeight.Bold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opciones.forEach { item -> FilterChip(selected = item == seleccion, onClick = { onSelect(item) }, label = { Text(etiqueta(item)) }) }
    }
}

@Composable
internal fun DatosCabelloFormulario(textura: TexturaCabello?, densidad: DensidadCabello?, largo: LargoCabello?,
    estilo: PreferenciaEstilo?, laterales: PreferenciaLaterales?, peinado: PreferenciaPeinado?,
    onTextura: (TexturaCabello) -> Unit, onDensidad: (DensidadCabello) -> Unit, onLargo: (LargoCabello) -> Unit,
    onEstilo: (PreferenciaEstilo) -> Unit, onLaterales: (PreferenciaLaterales) -> Unit, onPeinado: (PreferenciaPeinado) -> Unit) {
    Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("3. DATOS DEL CABELLO", color = PumaPalette.Text, fontWeight = FontWeight.Bold)
        Text("El barbero confirma estos datos. No se deducen automáticamente de las fotografías.", color = PumaPalette.Muted)
        OpcionesCabello("Textura", TexturaCabello.entries, textura, { it.texto }, onTextura)
        OpcionesCabello("Densidad visual", DensidadCabello.entries, densidad, { it.texto }, onDensidad)
        OpcionesCabello("Longitud disponible arriba", LargoCabello.entries, largo, { it.texto }, onLargo)
        Text("Preferencias del cliente", color = PumaPalette.Text, fontWeight = FontWeight.Bold)
        Text("Pregunta qué acabado desea. Una persona mayor también puede elegir un estilo moderno.", color = PumaPalette.Muted)
        OpcionesCabello("Estilo que desea", PreferenciaEstilo.entries, estilo, { it.texto }, onEstilo)
        OpcionesCabello("Cómo quiere los costados", PreferenciaLaterales.entries, laterales, { it.texto }, onLaterales)
        OpcionesCabello("Cómo desea peinarse", PreferenciaPeinado.entries, peinado, { it.texto }, onPeinado)
    }
}
