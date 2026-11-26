package com.example.barberia_puma

import android.content.Context
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal fun codigoEvaluacionValido(code: String) = code.matches(Regex("[A-Za-z][A-Za-z0-9_-]{1,19}"))

/** Private, optional research records: no photos, names, email, UID or photo URI. No model is fitted here. */
internal class EvaluacionesCortes(context: Context) {
    private val file = File(context.filesDir, "recomendaciones/evaluaciones.json")
    private fun leer(): JSONArray = if (file.exists() || File(file.path + ".bak").exists()) {
        JSONArray(AtomicFile(file).readFully().toString(Charsets.UTF_8))
    } else JSONArray()
    fun cantidad(): Int = synchronized(EvaluacionesCortes::class.java) { leer().length() }
    fun exportar(): String = synchronized(EvaluacionesCortes::class.java) {
        JSONObject().put("esquema", 1).put("metodo", "Reglas iniciales; no es un modelo entrenado")
            .put("casos", leer()).toString(2)
    }
    fun guardar(caso: JSONObject) = synchronized(EvaluacionesCortes::class.java) {
        val anteriores = leer()
        val id = caso.getString("casoId")
        val revisor = caso.getString("evaluadorCodigo")
        val participante = caso.getString("participanteCodigo")
        require(codigoEvaluacionValido(revisor) && codigoEvaluacionValido(participante)) { "Usa códigos como P001 y B01, sin nombres ni espacios." }
        val nuevos = JSONArray()
        for (index in 0 until anteriores.length()) {
            val actual = anteriores.getJSONObject(index)
            if (actual.getString("casoId") != id || actual.getString("evaluadorCodigo") != revisor) nuevos.put(actual)
        }
        check(nuevos.length() < 1000) { "Se alcanzó el límite local de 1000 evaluaciones. Exporta los registros antes de continuar." }
        nuevos.put(caso)
        file.parentFile!!.mkdirs()
        val atomico = AtomicFile(file)
        val output = atomico.startWrite()
        try { output.write(nuevos.toString().toByteArray(Charsets.UTF_8)); atomico.finishWrite(output) }
        catch (error: Exception) { atomico.failWrite(output); throw error }
    }
}

internal fun casoEvaluado(id: String, participante: String, evaluador: String, frente: ResultadoFrente,
    lateral: MedidasLateral, cabello: DatosCabello, sugeridos: List<CorteSugerido>, elegido: String): JSONObject {
    require(elegido in CORTES_RECOMENDADOR || elegido == "Ninguno de estos cortes")
    return JSONObject().put("casoId", id).put("participanteCodigo", participante).put("evaluadorCodigo", evaluador)
        .put("consentimientoRegistroSinFotos", true).put("guardadoEnMillis", System.currentTimeMillis())
        .put("versionReglas", VERSION_REGLAS_CORTES).put("tipoRevision", "posterior_a_sugerencias_visibles")
        .put("formaEstimada", frente.forma.name)
        .put("frontal", JSONObject().put("altoAncho", frente.medidas.altoAncho)
            .put("superiorMandibula", frente.medidas.superiorMandibula).put("mandibulaAncho", frente.medidas.mandibulaAncho))
        .put("lateral", JSONObject().put("giro", lateral.giro).put("relieveVisible2D", lateral.relieveVisible))
        .put("cabello", JSONObject().put("textura", cabello.textura.name).put("densidad", cabello.densidad.name).put("largo", cabello.largo.name)
            .put("preferenciaEstilo", cabello.estilo.name).put("preferenciaLaterales", cabello.laterales.name).put("preferenciaPeinado", cabello.peinado.name))
        .put("sugeridos", JSONArray(sugeridos.map { it.nombre })).put("corteElegidoPorBarbero", elegido)
}

@Composable
internal fun EvaluacionCortePanel(casoId: String, frente: ResultadoFrente, lateral: MedidasLateral,
    cabello: DatosCabello, sugeridos: List<CorteSugerido>) {
    val context = LocalContext.current
    val repository = remember { EvaluacionesCortes(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var participante by remember(casoId) { mutableStateOf("") }
    var evaluador by remember(casoId) { mutableStateOf("") }
    var elegido by remember(casoId, cabello) { mutableStateOf<String?>(null) }
    var consentimiento by remember(casoId) { mutableStateOf(false) }
    var desplegado by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var mensaje by remember(casoId, cabello) { mutableStateOf("") }
    var cantidad by remember { mutableIntStateOf(runCatching { repository.cantidad() }.getOrDefault(0)) }
    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            mensaje = try {
                withContext(Dispatchers.IO) {
                    val contenido = repository.exportar()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(contenido.toByteArray(Charsets.UTF_8)) }
                        ?: error("No se pudo abrir el archivo de destino.")
                }
                "Evaluaciones exportadas sin fotografías ni nombres."
            } catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { "No se pudieron exportar las evaluaciones. Inténtalo nuevamente." }
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Revisión del barbero", color = PumaPalette.Text, fontWeight = FontWeight.Bold)
        Text("Elige el corte final con el cliente. Guardar esta evaluación es opcional y no cambia automáticamente el recomendador.", color = PumaPalette.Muted)
        Box {
            OutlinedButton(onClick = { desplegado = true }, modifier = Modifier.fillMaxWidth()) {
                Text(elegido ?: "Seleccionar corte según el barbero")
            }
            DropdownMenu(expanded = desplegado, onDismissRequest = { desplegado = false }) {
                (CORTES_RECOMENDADOR + "Ninguno de estos cortes").forEach { nombre ->
                    DropdownMenuItem(text = { Text(nombre) }, onClick = { elegido = nombre; desplegado = false; mensaje = "" })
                }
            }
        }
        OutlinedTextField(value = participante, onValueChange = { participante = it.take(20); mensaje = "" },
            label = { Text("Código del participante, por ejemplo P001") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = evaluador, onValueChange = { evaluador = it.take(20); mensaje = "" },
            label = { Text("Código del barbero evaluador, por ejemplo B01") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Repite el mismo código para la misma persona. No escribas nombres. Esto permite separar participantes al evaluar el sistema.", color = PumaPalette.Muted)
        Row {
            Checkbox(checked = consentimiento, onCheckedChange = { consentimiento = it })
            Text("El cliente autoriza guardar las medidas, los datos del cabello y esta evaluación en el teléfono, sin fotos ni nombres.", color = PumaPalette.Text, modifier = Modifier.weight(1f))
        }
        Button(onClick = {
            val evaluacion = casoEvaluado(casoId, participante.trim(), evaluador.trim(), frente, lateral, cabello, sugeridos, elegido!!)
            guardando = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        repository.guardar(evaluacion)
                    }
                    cantidad = repository.cantidad()
                    consentimiento = false
                    mensaje = "Evaluación guardada. No se han guardado fotografías."
                } catch (error: kotlinx.coroutines.CancellationException) { throw error }
                catch (error: Exception) { mensaje = error.message ?: "No se pudo guardar la evaluación." }
                finally { guardando = false }
            }
        }, enabled = !guardando && consentimiento && elegido != null && codigoEvaluacionValido(participante.trim()) && codigoEvaluacionValido(evaluador.trim()),
            modifier = Modifier.fillMaxWidth()) { Text(if (guardando) "Guardando…" else "Guardar evaluación sin fotos") }
        Text("Evaluaciones guardadas en este teléfono: $cantidad", color = PumaPalette.Muted)
        TextButton(onClick = { exportar.launch("puma-evaluaciones-cortes.json") }, enabled = cantidad > 0 && !guardando) { Text("Exportar evaluaciones") }
        if (mensaje.isNotBlank()) Text(mensaje, color = PumaPalette.Accent)
    }
}
