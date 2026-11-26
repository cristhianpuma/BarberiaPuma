package com.example.barberia_puma

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HairPhotoAnalysisTest {
    @Test fun smallAndFacelessPhotosDoNotProduceASuggestion() = runBlocking {
        HairPhotoAnalyzer().use { analyzer ->
            for (size in listOf(100 to 100, 480 to 640)) {
                val bitmap = Bitmap.createBitmap(size.first, size.second, Bitmap.Config.ARGB_8888)
                try {
                    assertTrue(runCatching { analyzer.frontal(bitmap) }.isFailure)
                    assertTrue(runCatching { analyzer.lateral(bitmap) }.isFailure)
                } finally { bitmap.recycle() }
            }
        }
    }

    @Test fun detectorMeasuresAnActualFaceAndRejectsAGroupPhoto() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val original = instrumentation.context.assets.open("grace_hopper.jpg").use { BitmapFactory.decodeStream(it) }!!
        val portrait = Bitmap.createScaledBitmap(original, original.width * 2, original.height * 2, true)
        original.recycle()
        HairPhotoAnalyzer().use { analyzer ->
            try {
                val result = analyzer.frontal(portrait)
                assertTrue(result.medidas.altoAncho.isFinite())
                val group = Bitmap.createBitmap(portrait.width * 2, portrait.height, Bitmap.Config.ARGB_8888)
                try {
                    Canvas(group).apply { drawBitmap(portrait, 0f, 0f, null); drawBitmap(portrait, portrait.width.toFloat(), 0f, null) }
                    val error = runCatching { analyzer.frontal(group) }.exceptionOrNull()
                    assertNotNull(error)
                    assertTrue(error!!.message.orEmpty().contains("una sola persona"))
                } finally { group.recycle() }
            } finally { portrait.recycle() }
        }
    }

    @Test fun detectorMeasuresAControlledLateralReference() = runBlocking {
        val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
        HairPhotoAnalyzer().use { analyzer ->
            val measured = CORTES_RECOMENDADOR.mapNotNull { name ->
                val reference = referenciaCorte(name) ?: return@mapNotNull null
                val bitmap = BitmapFactory.decodeResource(resources, reference.imagen)
                try {
                    runCatching { analyzer.lateral(bitmap) }.getOrNull()?.let { name to it }
                } finally { bitmap.recycle() }
            }
            assertTrue("No controlled-angle lateral reference was measured", measured.isNotEmpty())
            measured.forEach { (_, measurement) ->
                assertTrue(kotlin.math.abs(measurement.giro) in 35.0..55.0)
                assertTrue(measurement.relieveVisible.isFinite())
            }
        }
    }
}
