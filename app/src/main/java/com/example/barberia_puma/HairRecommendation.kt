package com.example.barberia_puma

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun HairRecommendationScreen(volver: () -> Unit) {
    var consentimiento by rememberSaveable { mutableStateOf(false) }
    if (!consentimiento) {
        PumaPhotoConsentScreen(onContinue = { consentimiento = true }, onBack = volver)
        return
    }
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    var fotoFrontal by remember { mutableStateOf<Bitmap?>(null) }
    var fotoLateral by remember { mutableStateOf<Bitmap?>(null) }
    var formaRostro by remember { mutableStateOf<String?>(null) }
    var perfilCabeza by remember { mutableStateOf<String?>(null) }
    var resultadoFrontal by remember { mutableStateOf<ResultadoFrente?>(null) }
    var medidasLateral by remember { mutableStateOf<MedidasLateral?>(null) }
    var textura by remember { mutableStateOf<TexturaCabello?>(null) }
    var densidad by remember { mutableStateOf<DensidadCabello?>(null) }
    var largo by remember { mutableStateOf<LargoCabello?>(null) }
    var estilo by remember { mutableStateOf<PreferenciaEstilo?>(null) }
    var laterales by remember { mutableStateOf<PreferenciaLaterales?>(null) }
    var peinado by remember { mutableStateOf<PreferenciaPeinado?>(null) }
    var casoId by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    val cabello = if (textura != null && densidad != null && largo != null && estilo != null && laterales != null && peinado != null)
        DatosCabello(textura!!, densidad!!, largo!!, estilo!!, laterales!!, peinado!!) else null
    val recomendaciones = remember(resultadoFrontal, medidasLateral, cabello) {
        if (resultadoFrontal != null && medidasLateral != null && cabello != null) sugerirCortes(resultadoFrontal!!.forma, cabello) else emptyList()
    }
    var analizando by remember { mutableStateOf(false) }
    var mensajeFrontal by remember {
        mutableStateOf("Primero toma una foto mirando de frente.")
    }
    var mensajeLateral by remember {
        mutableStateOf("Después toma una foto de perfil, girando la cabeza hacia un lado.")
    }
    var uriFrontal by rememberSaveable { mutableStateOf<Uri?>(null) }
    var uriLateral by rememberSaveable { mutableStateOf<Uri?>(null) }

    val detector = remember { HairPhotoAnalyzer() }
    DisposableEffect(detector) { onDispose { detector.close() } }

    fun analizarFrontal(bitmap: Bitmap) {
        analizando = true
        fotoFrontal = bitmap
        fotoLateral = null
        formaRostro = null
        perfilCabeza = null
        resultadoFrontal = null
        medidasLateral = null
        casoId = java.util.UUID.randomUUID().toString()
        mensajeFrontal = "Validando la toma frontal…"
        scope.launch {
            try {
                val resultado = detector.frontal(bitmap)
                resultadoFrontal = resultado
                formaRostro = resultado.forma.texto
                mensajeFrontal = "Contorno medido. Forma facial aproximada: ${resultado.forma.texto}."
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                mensajeFrontal = error.message ?: "No se pudo analizar la foto. Inténtalo nuevamente."
            } finally { analizando = false }
        }
    }

    fun analizarLateral(bitmap: Bitmap) {
        analizando = true
        fotoLateral = bitmap
        perfilCabeza = null
        medidasLateral = null
        casoId = java.util.UUID.randomUUID().toString()
        mensajeLateral = "Validando los puntos visibles del perfil…"
        scope.launch {
            try {
                medidasLateral = detector.lateral(bitmap)
                perfilCabeza = "Vista lateral válida"
                mensajeLateral = "Se distinguen ojo, nariz y boca. El barbero puede revisar el contorno lateral."
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                mensajeLateral = error.message ?: "No se pudo analizar la foto lateral. Inténtalo nuevamente."
            } finally { analizando = false }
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
            .background(PumaPalette.Background)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            TextButton(onClick = volver, modifier = Modifier.fillMaxWidth()) {
                Text("← Volver", color = PumaPalette.Accent)
            }
            Text(
                "Asesoría de cortes",
                color = PumaPalette.Text,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                when {
                    formaRostro == null -> "Paso 1 de 3 · Foto frontal"
                    perfilCabeza == null -> "Paso 2 de 3 · Foto lateral"
                    cabello == null -> "Paso 3 de 3 · Datos del cabello"
                    else -> "Sugerencias para revisar"
                },
                color = PumaPalette.Accent,
                fontSize = 17.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when {
                    formaRostro == null -> "Mira de frente a la cámara. Cuando la foto sea válida, pasaremos al perfil."
                    perfilCabeza == null -> "Ahora gira la cabeza hacia un lado para completar el análisis."
                    else -> "Confirma los datos del cabello y revisa las sugerencias con el cliente."
                },
                color = PumaPalette.Muted,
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
                instruccion = "Gira hacia un lado aproximadamente 45° (entre 35° y 55°), sin inclinar la cabeza. Deben verse ojo, nariz y boca.",
                foto = fotoLateral,
                resultadoTitulo = "Control de la toma lateral",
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
                CircularProgressIndicator(color = PumaPalette.Accent)
                Text(
                    "Analizando la fotografía…",
                    color = PumaPalette.Muted,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        if (resultadoFrontal != null && medidasLateral != null) {
            item {
                DatosCabelloFormulario(textura, densidad, largo, estilo, laterales, peinado,
                    { textura = it }, { densidad = it }, { largo = it }, { estilo = it }, { laterales = it }, { peinado = it })
            }
            if (cabello != null) {
                item {
                    Text("Rostro aproximado: $formaRostro", color = PumaPalette.Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("La sugerencia usa las proporciones frontales y los datos del cabello. La foto lateral se revisa con el barbero; no determina la forma del cráneo.", color = PumaPalette.Muted)
                    Text("Son criterios orientativos pendientes de validación profesional, no un modelo entrenado con clientes.", color = PumaPalette.Muted, fontSize = 13.sp)
                }
                items(recomendaciones, key = { it.nombre }) { corte ->
                    TarjetaCorteSugerido(corte, principal = corte == recomendaciones.firstOrNull())
                }
                if (recomendaciones.isEmpty()) item {
                    Text("No hay un corte compatible con esas preferencias y la longitud indicada. Revisa el largo con el cliente; no se sustituirá por un corte más rapado.", color = PumaPalette.Accent)
                }
                item {
                    EvaluacionCortePanel(casoId, resultadoFrontal!!, medidasLateral!!, cabello, recomendaciones)
                }
            } else item {
                Text("Completa los datos del cabello y las preferencias de estilo, costados y peinado para ver sugerencias compatibles.", color = PumaPalette.Muted)
            }
        } else if (formaRostro != null) {
            item { Text("Completa la foto lateral para continuar.", color = PumaPalette.Muted) }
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
            .background(PumaPalette.Surface, RoundedCornerShape(18.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "$numero. $titulo",
            color = PumaPalette.Text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            instruccion,
            color = PumaPalette.Muted,
            textAlign = TextAlign.Center
        )
        foto?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = titulo,
                modifier = Modifier
                    .size(220.dp)
                    .background(PumaPalette.SurfaceAlt, RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
        }
        resultado?.let {
            Text(resultadoTitulo, color = PumaPalette.Muted, fontSize = 13.sp)
            Text(
                it,
                color = PumaPalette.Accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Button(
            onClick = onCamara,
            enabled = !analizando,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = PumaPalette.Primary,
                contentColor = PumaPalette.OnPrimary
            )
        ) {
            Text(textoCamara)
        }
        Button(
            onClick = onGaleria,
            enabled = !analizando,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = PumaPalette.SurfaceAlt,
                contentColor = PumaPalette.Accent
            )
        ) {
            Text(if (foto == null) "ELEGIR DE LA GALERÍA" else "CAMBIAR DESDE GALERÍA")
        }
        Text(
            mensaje,
            color = if (resultado == null) PumaPalette.Muted else PumaPalette.Success,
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

internal fun decodificarFoto(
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
        val limites = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri).use { android.graphics.BitmapFactory.decodeStream(it, null, limites) }
        val opciones = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = 1
            while (maxOf(limites.outWidth, limites.outHeight) / inSampleSize > 2560) inSampleSize *= 2
        }
        val original = contentResolver.openInputStream(uri).use {
            android.graphics.BitmapFactory.decodeStream(it, null, opciones)
        } ?: error("No se pudo leer la fotografía.")
        val orientacion = contentResolver.openInputStream(uri).use {
            if (it == null) 1 else runCatching { android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
        }
        val matriz = android.graphics.Matrix().apply {
            when (orientacion) {
                2 -> setScale(-1f, 1f)
                3 -> setRotate(180f)
                4 -> setScale(1f, -1f)
                5 -> { setRotate(90f); postScale(-1f, 1f) }
                6 -> setRotate(90f)
                7 -> { setRotate(-90f); postScale(-1f, 1f) }
                8 -> setRotate(-90f)
            }
        }
        val orientada = if (matriz.isIdentity) original else Bitmap.createBitmap(original, 0, 0, original.width, original.height, matriz, true)
        if (orientada !== original) original.recycle()
        val mayor = maxOf(orientada.width, orientada.height)
        if (mayor > 1280) {
            val escala = 1280f / mayor
            Bitmap.createScaledBitmap(
                orientada,
                (orientada.width * escala).toInt().coerceAtLeast(1),
                (orientada.height * escala).toInt().coerceAtLeast(1),
                true
            )
        } else {
            orientada
        }
    }
}

