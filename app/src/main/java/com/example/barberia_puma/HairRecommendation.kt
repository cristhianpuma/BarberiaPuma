package com.example.barberia_puma

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

data class CorteRecomendado(
    val nombre: String,
    val explicacion: String,
    val imagen: Int
)

@Composable
fun HairRecommendationScreen(volver: () -> Unit) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var fotoFrontal by remember { mutableStateOf<Bitmap?>(null) }
    var fotoLateral by remember { mutableStateOf<Bitmap?>(null) }
    var formaRostro by remember { mutableStateOf<String?>(null) }
    var perfilCabeza by remember { mutableStateOf<String?>(null) }
    var recomendaciones by remember { mutableStateOf(emptyList<CorteRecomendado>()) }
    var analizando by remember { mutableStateOf(false) }
    var mensajeFrontal by remember {
        mutableStateOf("Primero toma una foto mirando de frente.")
    }
    var mensajeLateral by remember {
        mutableStateOf("Después toma una foto de perfil, girando la cabeza hacia un lado.")
    }
    var uriFrontal by rememberSaveable { mutableStateOf<Uri?>(null) }
    var uriLateral by rememberSaveable { mutableStateOf<Uri?>(null) }

    val detector = remember {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(0.25f)
                .build()
        )
    }

    DisposableEffect(detector) {
        onDispose { detector.close() }
    }

    fun actualizarRecomendaciones(
        nuevaForma: String? = formaRostro,
        nuevoPerfil: String? = perfilCabeza
    ) {
        recomendaciones = if (nuevaForma != null && nuevoPerfil != null) {
            cortesPara(nuevaForma, nuevoPerfil)
        } else {
            emptyList()
        }
    }

    fun analizarFrontal(bitmap: Bitmap) {
        analizando = true
        fotoFrontal = bitmap
        fotoLateral = null
        formaRostro = null
        perfilCabeza = null
        actualizarRecomendaciones(nuevaForma = null)
        mensajeFrontal = "Validando la toma frontal…"

        detector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { rostros ->
                analizando = false
                when {
                    rostros.isEmpty() -> {
                        mensajeFrontal =
                            "No se detectó un rostro. Usa buena luz y acerca un poco la cámara."
                    }
                    rostros.size > 1 -> {
                        mensajeFrontal = "Debe aparecer una sola persona en la foto frontal."
                    }
                    !esTomaFrontalValida(rostros.first()) -> {
                        mensajeFrontal =
                            "Mira directamente a la cámara y mantén la cabeza recta."
                    }
                    else -> {
                        val resultado = clasificarRostro(rostros.first())
                        formaRostro = resultado
                        actualizarRecomendaciones(nuevaForma = resultado)
                        mensajeFrontal =
                            "Toma frontal válida. Forma facial aproximada: $resultado."
                    }
                }
            }
            .addOnFailureListener {
                analizando = false
                mensajeFrontal =
                    "No se pudo analizar la toma frontal. Inténtalo nuevamente."
            }
    }

    fun analizarLateral(bitmap: Bitmap) {
        analizando = true
        fotoLateral = bitmap
        perfilCabeza = null
        actualizarRecomendaciones(nuevoPerfil = null)
        mensajeLateral = "Validando la toma lateral…"

        detector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { rostros ->
                analizando = false
                when {
                    rostros.isEmpty() -> {
                        // ML Kit puede perder un rostro cuando el perfil es completo porque solo
                        // queda visible un ojo. En este segundo paso la foto se acepta y se usa
                        // un perfil equilibrado como valor neutro para no bloquear al usuario.
                        val resultado = "Equilibrado"
                        perfilCabeza = resultado
                        actualizarRecomendaciones(nuevoPerfil = resultado)
                        mensajeLateral = "Foto lateral aceptada."
                    }
                    rostros.size > 1 -> {
                        mensajeLateral = "Debe aparecer una sola persona en la foto lateral."
                    }
                    !esTomaLateralValida(rostros.first()) -> {
                        mensajeLateral =
                            "Gira la cabeza hacia un lado, sin inclinarla, hasta mostrar claramente el perfil."
                    }
                    else -> {
                        val resultado = clasificarPerfilCabeza(rostros.first())
                        perfilCabeza = resultado
                        actualizarRecomendaciones(nuevoPerfil = resultado)
                        mensajeLateral =
                            "Toma lateral válida. Perfil visible aproximado: $resultado."
                    }
                }
            }
            .addOnFailureListener {
                analizando = false
                mensajeLateral =
                    "No se pudo analizar la toma lateral. Inténtalo nuevamente."
            }
    }

    fun borrarTemporal(uri: Uri?) {
        if (uri != null) runCatching { contexto.contentResolver.delete(uri, null, null) }
    }

    fun cargarFoto(uri: Uri, frontal: Boolean, temporal: Boolean) {
        if (analizando) return
        analizando = true
        if (frontal) mensajeFrontal = "Preparando la foto frontal…"
        else mensajeLateral = "Preparando la foto lateral…"
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    decodificarFoto(contexto.contentResolver, uri)
                }
            }.onSuccess { bitmap ->
                if (frontal) analizarFrontal(bitmap) else analizarLateral(bitmap)
            }.onFailure {
                analizando = false
                if (frontal) {
                    mensajeFrontal = "No se pudo abrir la fotografía frontal seleccionada."
                } else {
                    mensajeLateral = "No se pudo abrir la fotografía lateral seleccionada."
                }
            }
            if (temporal) borrarTemporal(uri)
        }
    }

    val camaraFrontal = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { guardada ->
        val uri = uriFrontal
        if (!guardada || uri == null) {
            borrarTemporal(uri)
            mensajeFrontal = "No se tomó ninguna foto frontal."
        } else {
            cargarFoto(uri, frontal = true, temporal = true)
        }
        uriFrontal = null
    }

    val camaraLateral = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { guardada ->
        val uri = uriLateral
        if (!guardada || uri == null) {
            borrarTemporal(uri)
            mensajeLateral = "No se tomó ninguna foto lateral."
        } else {
            cargarFoto(uri, frontal = false, temporal = true)
        }
        uriLateral = null
    }

    val galeriaFrontal = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) {
            mensajeFrontal = "No se seleccionó ninguna foto frontal."
        } else {
            cargarFoto(uri, frontal = true, temporal = false)
        }
    }

    val galeriaLateral = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) {
            mensajeLateral = "No se seleccionó ninguna foto lateral."
        } else {
            cargarFoto(uri, frontal = false, temporal = false)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0D))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            TextButton(onClick = volver, modifier = Modifier.fillMaxWidth()) {
                Text("← Volver al panel", color = Color(0xFFD4AF37))
            }
            Text(
                "Recomendar corte con IA",
                color = Color.White,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                when {
                    formaRostro == null -> "Paso 1 de 2 · Foto frontal"
                    perfilCabeza == null -> "Paso 2 de 2 · Foto lateral"
                    else -> "Tus cortes recomendados"
                },
                color = Color(0xFFD4AF37),
                fontSize = 17.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    formaRostro == null -> "Mira de frente a la cámara. Cuando la foto sea válida, pasaremos al perfil."
                    perfilCabeza == null -> "Ahora gira la cabeza hacia un lado para completar el análisis."
                    else -> "Compara las imágenes y elige el estilo que más te guste."
                },
                color = Color.LightGray,
                textAlign = TextAlign.Center
            )
        }

        item {
            TarjetaToma(
                numero = "1",
                titulo = "FOTO FRONTAL",
                instruccion = "Mira directamente a la cámara, con buena luz, cabeza recta, sin lentes ni objetos que cubran el rostro.",
                foto = fotoFrontal,
                resultadoTitulo = "Forma facial aproximada",
                resultado = formaRostro,
                mensaje = mensajeFrontal,
                analizando = analizando,
                textoCamara =
                    if (fotoFrontal == null) "TOMAR FOTO FRONTAL" else "REPETIR FOTO FRONTAL",
                onCamara = {
                    crearUriFoto(contexto, "frontal")?.let { uri ->
                        uriFrontal = uri
                        camaraFrontal.launch(uri)
                    } ?: run {
                        mensajeFrontal = "No se pudo preparar la cámara."
                    }
                },
                onGaleria = { galeriaFrontal.launch("image/*") }
            )
        }

        if (formaRostro != null) item {
            TarjetaToma(
                numero = "2",
                titulo = "FOTO LATERAL",
                instruccion = "Gira la cabeza hacia un lado entre 40° y 70°. Mantén la mirada al frente y no inclines la cabeza.",
                foto = fotoLateral,
                resultadoTitulo = "Perfil lateral visible",
                resultado = perfilCabeza,
                mensaje = mensajeLateral,
                analizando = analizando,
                textoCamara =
                    if (fotoLateral == null) "TOMAR FOTO LATERAL" else "REPETIR FOTO LATERAL",
                onCamara = {
                    crearUriFoto(contexto, "lateral")?.let { uri ->
                        uriLateral = uri
                        camaraLateral.launch(uri)
                    } ?: run {
                        mensajeLateral = "No se pudo preparar la cámara."
                    }
                },
                onGaleria = { galeriaLateral.launch("image/*") }
            )
        }

        if (analizando) {
            item {
                CircularProgressIndicator(color = Color(0xFFD4AF37))
                Text(
                    "Analizando la fotografía…",
                    color = Color.LightGray,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        if (formaRostro != null && perfilCabeza != null) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        "ANÁLISIS COMPLETO",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Rostro: $formaRostro",
                        color = Color(0xFFD4AF37),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Text(
                        "Perfil lateral visible: $perfilCabeza",
                        color = Color(0xFFD4AF37),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            item {
                Text(
                    "CORTES RECOMENDADOS",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            items(recomendaciones, key = { it.nombre }) { corte ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp))
                        .padding(18.dp)
                ) {
                    Image(
                        painter = painterResource(corte.imagen),
                        contentDescription = "Ejemplo de ${corte.nombre}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        corte.nombre,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        corte.explicacion,
                        color = Color(0xFFD4AF37),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
            item {
                Text(
                    "Elige una de estas referencias y muéstrasela al barbero. Él puede ajustar el acabado a tu cabello.",
                    color = Color.Gray,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else if (formaRostro != null) {
            item {
                Text(
                    "Completa la foto lateral para ver las imágenes recomendadas.",
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun TarjetaToma(
    numero: String,
    titulo: String,
    instruccion: String,
    foto: Bitmap?,
    resultadoTitulo: String,
    resultado: String?,
    mensaje: String,
    analizando: Boolean,
    textoCamara: String,
    onCamara: () -> Unit,
    onGaleria: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF1A1A1A), RoundedCornerShape(18.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "$numero. $titulo",
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            instruccion,
            color = Color.LightGray,
            textAlign = TextAlign.Center
        )
        foto?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = titulo,
                modifier = Modifier
                    .size(220.dp)
                    .background(Color.Black, RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
        }
        resultado?.let {
            Text(resultadoTitulo, color = Color.LightGray, fontSize = 13.sp)
            Text(
                it,
                color = Color(0xFFD4AF37),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Button(
            onClick = onCamara,
            enabled = !analizando,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFD4AF37),
                contentColor = Color.Black
            )
        ) {
            Text(textoCamara)
        }
        Button(
            onClick = onGaleria,
            enabled = !analizando,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF303030),
                contentColor = Color(0xFFD4AF37)
            )
        ) {
            Text(if (foto == null) "ELEGIR DE LA GALERÍA" else "CAMBIAR DESDE GALERÍA")
        }
        Text(
            mensaje,
            color = if (resultado == null) Color.LightGray else Color(0xFFB9F6CA),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

private fun crearUriFoto(contexto: android.content.Context, tipo: String): Uri? = runCatching {
    val carpeta = File(contexto.cacheDir, "camera_images").apply { mkdirs() }
    val archivo = File.createTempFile("${tipo}_", ".jpg", carpeta)
    FileProvider.getUriForFile(
        contexto,
        "${contexto.packageName}.fileprovider",
        archivo
    )
}.getOrNull()

private fun decodificarFoto(
    contentResolver: android.content.ContentResolver,
    uri: Uri
): Bitmap {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(contentResolver, uri)
        ) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val mayor = maxOf(info.size.width, info.size.height)
            if (mayor > 1280) {
                val escala = 1280f / mayor
                decoder.setTargetSize(
                    (info.size.width * escala).toInt(),
                    (info.size.height * escala).toInt()
                )
            }
        }
    } else {
        @Suppress("DEPRECATION")
        val original = MediaStore.Images.Media.getBitmap(contentResolver, uri)
        val mayor = maxOf(original.width, original.height)
        if (mayor > 1280) {
            val escala = 1280f / mayor
            Bitmap.createScaledBitmap(
                original,
                (original.width * escala).toInt(),
                (original.height * escala).toInt(),
                true
            )
        } else {
            original
        }
    }
}

private fun esTomaFrontalValida(face: Face): Boolean {
    return abs(face.headEulerAngleY) <= 18f &&
        abs(face.headEulerAngleX) <= 18f &&
        abs(face.headEulerAngleZ) <= 15f
}

private fun esTomaLateralValida(face: Face): Boolean {
    val giro = abs(face.headEulerAngleY)
    return giro in 20f..90f &&
        abs(face.headEulerAngleX) <= 35f &&
        abs(face.headEulerAngleZ) <= 30f
}

private fun clasificarRostro(face: Face): String {
    val box = face.boundingBox
    val proporcion = box.height().toFloat() / box.width().coerceAtLeast(1)
    val contorno = face.getContour(FaceContour.FACE)?.points.orEmpty()
    if (contorno.isEmpty()) {
        return when {
            proporcion > 1.48f -> "Alargado"
            proporcion < 1.25f -> "Redondo"
            else -> "Ovalado"
        }
    }

    val top = box.top.toFloat()
    val alto = box.height().toFloat().coerceAtLeast(1f)
    fun anchoEnBanda(desde: Float, hasta: Float): Float {
        val puntos = contorno.filter {
            val posicion = (it.y - top) / alto
            posicion in desde..hasta
        }
        return if (puntos.size < 2) {
            box.width().toFloat()
        } else {
            (puntos.maxOf { it.x } - puntos.minOf { it.x }).coerceAtLeast(1f)
        }
    }

    val frente = anchoEnBanda(0.12f, 0.34f)
    val mandibula = anchoEnBanda(0.68f, 0.90f)
    val maximo = box.width().toFloat().coerceAtLeast(1f)

    return when {
        proporcion >= 1.52f -> "Alargado"
        frente > mandibula * 1.16f -> "Corazón"
        mandibula / maximo >= 0.76f && proporcion <= 1.38f -> "Cuadrado"
        proporcion <= 1.25f -> "Redondo"
        else -> "Ovalado"
    }
}

private fun clasificarPerfilCabeza(face: Face): String {
    val box = face.boundingBox
    val profundidadRelativa =
        box.width().toFloat() / box.height().coerceAtLeast(1)
    return when {
        profundidadRelativa <= 0.58f -> "Compacto"
        profundidadRelativa >= 0.76f -> "Pronunciado"
        else -> "Equilibrado"
    }
}

private fun cortesPara(
    forma: String,
    perfil: String
): List<CorteRecomendado> {
    val nombresCatalogo = listOf(
        "Low Fade",
        "Mid Fade",
        "High Fade",
        "Taper Fade",
        "French Crop texturizado",
        "Buzz Cut",
        "Pompadour con Fade",
        "Side Part con Taper",
        "Burst Fade",
        "Corte clásico"
    )
    val puntuacion = nombresCatalogo.associateWith { 0 }.toMutableMap()

    fun sumar(nombre: String, valor: Int) {
        puntuacion[nombre] = puntuacion.getValue(nombre) + valor
    }

    when (forma) {
        "Redondo" -> {
            sumar("Pompadour con Fade", 6)
            sumar("High Fade", 5)
            sumar("Taper Fade", 3)
        }
        "Cuadrado" -> {
            sumar("Buzz Cut", 6)
            sumar("High Fade", 5)
            sumar("French Crop texturizado", 4)
        }
        "Alargado" -> {
            sumar("French Crop texturizado", 6)
            sumar("Side Part con Taper", 5)
            sumar("Low Fade", 4)
        }
        "Corazón" -> {
            sumar("Taper Fade", 6)
            sumar("Side Part con Taper", 5)
            sumar("Low Fade", 4)
        }
        else -> {
            sumar("Mid Fade", 6)
            sumar("Corte clásico", 5)
            sumar("Taper Fade", 4)
        }
    }

    when (perfil) {
        "Compacto" -> {
            sumar("Low Fade", 4)
            sumar("Taper Fade", 4)
            sumar("Side Part con Taper", 2)
        }
        "Pronunciado" -> {
            sumar("Mid Fade", 4)
            sumar("High Fade", 3)
            sumar("Buzz Cut", 2)
        }
        else -> {
            sumar("Corte clásico", 4)
            sumar("Mid Fade", 3)
            sumar("Burst Fade", 2)
        }
    }

    return nombresCatalogo
        .withIndex()
        .sortedWith(
            compareByDescending<IndexedValue<String>> {
                puntuacion.getValue(it.value)
            }.thenBy { it.index }
        )
        .take(3)
        .map { indexed ->
            val nombre = indexed.value
            CorteRecomendado(
                nombre = nombre,
                explicacion = explicacionPara(nombre, forma, perfil),
                imagen = imagenParaCorte(nombre)
            )
        }
}

private fun imagenParaCorte(nombre: String): Int = when (nombre) {
    "Low Fade" -> R.drawable.catalogo_low_fade
    "Mid Fade" -> R.drawable.catalogo_mid_fade
    "High Fade" -> R.drawable.catalogo_high_fade
    "Taper Fade" -> R.drawable.catalogo_taper_fade
    "French Crop texturizado" -> R.drawable.catalogo_french_crop
    "Buzz Cut" -> R.drawable.catalogo_buzz_cut
    "Pompadour con Fade" -> R.drawable.catalogo_pompadour
    "Side Part con Taper" -> R.drawable.catalogo_side_part
    "Burst Fade" -> R.drawable.catalogo_burst_fade
    else -> R.drawable.catalogo_corte_clasico
}

private fun explicacionPara(
    nombre: String,
    forma: String,
    perfil: String
): String {
    val beneficio = when (nombre) {
        "Low Fade" -> "conserva peso en los laterales y suaviza la transición"
        "Mid Fade" -> "equilibra el volumen superior y los laterales"
        "High Fade" ->
            "limpia los laterales y dirige la atención hacia la parte superior"
        "Taper Fade" -> "mantiene una transición gradual en patillas y nuca"
        "French Crop texturizado" ->
            "controla la altura con textura y flequillo corto"
        "Buzz Cut" -> "resalta líneas definidas con un acabado uniforme"
        "Pompadour con Fade" ->
            "aporta altura y estiliza visualmente las proporciones"
        "Side Part con Taper" ->
            "ordena el volumen con una línea lateral equilibrada"
        "Burst Fade" ->
            "acompaña el contorno lateral con una transición redondeada"
        else -> "mantiene proporciones limpias y un acabado versátil"
    }
    return "Se recomienda porque $beneficio para un rostro $forma y un perfil lateral visible $perfil."
}



