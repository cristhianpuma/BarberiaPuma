package com.example.barberia_puma

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.barberia_puma.ui.theme.BarberiaPumaTheme
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class HairRecommendationFlowTest {
    @get:Rule val compose = createComposeRule()
    @Test fun taperShowsItsCatalogImageAndUnknownCutShowsALinkInstead() {
        compose.setContent { BarberiaPumaTheme {
            androidx.compose.foundation.layout.Column {
                TarjetaCorteSugerido(CorteSugerido("Taper Fade", "Revisión del barbero", 1), true)
                TarjetaCorteSugerido(CorteSugerido("Otro estilo de prueba", "Revisión del barbero", 1), false)
            }
        } }
        compose.onNodeWithContentDescription("Referencia del catálogo: Taper Fade").assertExists()
        compose.onNodeWithContentDescription("Referencia del catálogo: Otro estilo de prueba").assertDoesNotExist()
        compose.onNodeWithText("Buscar referencia en Internet").assertExists()
    }

    @Test fun allCatalogImagesCanBeDecoded() {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val references = CORTES_RECOMENDADOR.mapNotNull { referenciaCorte(it) }
        assertEquals(12, references.size)
        references.forEach { reference ->
            val bitmap = BitmapFactory.decodeResource(resources, reference.imagen)
            assertNotNull(reference.nombre, bitmap)
            bitmap.recycle()
        }
    }

    @Test fun classicAndSidePreferencesCanBeSelectedExplicitly() {
        val estilo = androidx.compose.runtime.mutableStateOf<PreferenciaEstilo?>(null)
        val laterales = androidx.compose.runtime.mutableStateOf<PreferenciaLaterales?>(null)
        val peinado = androidx.compose.runtime.mutableStateOf<PreferenciaPeinado?>(null)
        compose.setContent { BarberiaPumaTheme {
            androidx.compose.foundation.layout.Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                DatosCabelloFormulario(null, null, null, estilo.value, laterales.value, peinado.value,
                    {}, {}, {}, { estilo.value = it }, { laterales.value = it }, { peinado.value = it })
            }
        } }
        compose.onNodeWithText("Clásico y discreto").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Conservar cabello en los costados").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Raya al medio").performScrollTo().performClick().assertIsSelected()
        compose.runOnIdle {
            assertEquals(PreferenciaEstilo.CLASICO_DISCRETO, estilo.value)
            assertEquals(PreferenciaLaterales.CONSERVAR_CABELLO, laterales.value)
            assertEquals(PreferenciaPeinado.AL_MEDIO, peinado.value)
        }
    }

    @Test fun numberOneFinishingInstructionsAreVisible() {
        val hair = DatosCabello(TexturaCabello.LACIO, DensidadCabello.MEDIA, LargoCabello.MEDIO,
            PreferenciaEstilo.CLASICO_DISCRETO, PreferenciaLaterales.DESDE_UNO)
        val result = sugerirCortes(FormaFacial.OVALADO, hair).first()
        compose.setContent { BarberiaPumaTheme { TarjetaCorteSugerido(result, true) } }
        compose.onNodeWithText("Degradado suave desde n.º 1").assertExists()
        compose.onNodeWithText(result.indicaciones).assertExists()
        compose.onNodeWithText("Buscar referencia en Internet").assertExists()
    }

    @Test fun evaluationNeedsSeparateConsentAndCodes() {
        val hair = DatosCabello(TexturaCabello.LACIO, DensidadCabello.MEDIA, LargoCabello.CORTO)
        compose.setContent { BarberiaPumaTheme {
            EvaluacionCortePanel("ui-case", ResultadoFrente(FormaFacial.OVALADO, MedidasFrente(1.4, 1.0, 0.7)),
                MedidasLateral(45.0, 0.2), hair, sugerirCortes(FormaFacial.OVALADO, hair))
        } }
        compose.onNodeWithText("Guardar evaluación sin fotos").assertIsNotEnabled()
    }

    @Test fun recordsPersistWithoutPhotographsAndRepeatedReviewsReplaceTheSameCase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "evaluation-test-${UUID.randomUUID()}").apply { mkdirs() }
        val isolated = object : ContextWrapper(context) { override fun getFilesDir(): File = directory }
        try {
            val hair = DatosCabello(TexturaCabello.LACIO, DensidadCabello.MEDIA, LargoCabello.CORTO,
                PreferenciaEstilo.CLASICO_DISCRETO, PreferenciaLaterales.CONSERVAR_CABELLO)
            val record = casoEvaluado("case", "P001", "B01", ResultadoFrente(FormaFacial.OVALADO, MedidasFrente(1.4, 1.0, 0.7)),
                MedidasLateral(45.0, 0.2), hair, sugerirCortes(FormaFacial.OVALADO, hair), "Taper Fade")
            val repository = EvaluacionesCortes(isolated)
            repository.guardar(record)
            repository.guardar(record.put("corteElegidoPorBarbero", "Low Fade"))
            assertEquals(1, repository.cantidad())
            repository.guardar(JSONObject(record.toString()).put("evaluadorCodigo", "B02"))
            val export = JSONObject(EvaluacionesCortes(isolated).exportar())
            assertEquals(2, export.getJSONArray("casos").length())
            assertEquals("P001", export.getJSONArray("casos").getJSONObject(0).getString("participanteCodigo"))
            val savedHair = export.getJSONArray("casos").getJSONObject(0).getJSONObject("cabello")
            assertEquals("CLASICO_DISCRETO", savedHair.getString("preferenciaEstilo"))
            assertEquals("CONSERVAR_CABELLO", savedHair.getString("preferenciaLaterales"))
            val keys = export.getJSONArray("casos").getJSONObject(0).keys().asSequence().toSet()
            assertFalse(keys.any { it in setOf("foto", "imagen", "nombre", "correo", "uid", "uri") })
        } finally { directory.deleteRecursively() }
    }






}
