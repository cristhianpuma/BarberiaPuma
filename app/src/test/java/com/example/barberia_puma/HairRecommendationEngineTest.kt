package com.example.barberia_puma

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class HairRecommendationEngineTest {
    private val contorno = (0 until 36).map { index ->
        val a = 2 * PI * index / 36
        PuntoFacial(200 + 100 * cos(a), 220 + 150 * sin(a))
    }
    private val ojoA = PuntoFacial(160.0, 190.0)
    private val ojoB = PuntoFacial(240.0, 190.0)

    @Test fun measuresAreInvariantToPhotoScalePositionAndHeadRoll() {
        val original = medirContornoFrontal(contorno, ojoA, ojoB)!!
        fun mover(p: PuntoFacial): PuntoFacial {
            val a = 0.1
            return PuntoFacial((p.x * cos(a) - p.y * sin(a)) * 2 + 50, (p.x * sin(a) + p.y * cos(a)) * 2 + 70)
        }
        val ajustado = medirContornoFrontal(contorno.map(::mover), mover(ojoA), mover(ojoB))!!
        assertEquals(original.altoAncho, ajustado.altoAncho, 0.00001)
        assertEquals(original.superiorMandibula, ajustado.superiorMandibula, 0.00001)
        assertEquals(original.mandibulaAncho, ajustado.mandibulaAncho, 0.00001)
    }

    @Test fun missingOrInvalidFacePointsNeverFallBackToARectangleGuess() {
        assertNull(medirContornoFrontal(emptyList(), ojoA, ojoB))
        assertNull(medirContornoFrontal(contorno, ojoA, ojoA))
        assertNull(formaFacialAproximada(MedidasFrente(Double.NaN, 1.0, 0.7)))
        assertNull(formaFacialAproximada(MedidasFrente(0.0, 1.0, 0.7)))
    }

    @Test fun lateralRequiresUsablePointsAndControlledAngle() {
        val eye = PuntoFacial(100.0, 100.0)
        val nose = PuntoFacial(140.0, 140.0)
        val mouth = PuntoFacial(115.0, 180.0)
        assertNotNull(medirRelieveLateral(eye, nose, mouth, 45.0))
        assertNull(medirRelieveLateral(eye, nose, mouth, 90.0))
        assertNull(medirRelieveLateral(eye, nose, eye, 45.0))
    }

    @Test fun shortHairDoesNotRecommendPompadourOrLongSidePart() {
        val hair = DatosCabello(TexturaCabello.LACIO, DensidadCabello.MEDIA, LargoCabello.MUY_CORTO)
        FormaFacial.entries.forEach { forma ->
            val results = sugerirCortes(forma, hair)
            assertEquals(3, results.size)
            assertFalse(results.any { it.nombre in listOf("Pompadour con Fade", "Side Part con Taper", "French Crop texturizado") })
        }
    }

    @Test fun confirmedHairCharacteristicsInfluenceTheOrderAndExplanation() {
        val base = DatosCabello(TexturaCabello.LACIO, DensidadCabello.MEDIA, LargoCabello.MEDIO)
        val straight = sugerirCortes(FormaFacial.OVALADO, base)
        val curly = sugerirCortes(FormaFacial.OVALADO, base.copy(textura = TexturaCabello.RIZADO))
        assertNotEquals(straight.map { it.nombre }, curly.map { it.nombre })
        assertTrue(curly.any { it.explicacion.contains("rizado") })
        assertTrue(straight.all { it.explicacion.contains("orientativa") })
    }

    @Test fun supportedCutsResolveToAnExactPhotoOrAnHonestReferenceLink() {
        assertEquals(15, CORTES_RECOMENDADOR.size)
        val sinFoto = setOf("Clásico con raya al medio", "Clásico con laterales a tijera", "Degradado suave desde n.º 1")
        CORTES_RECOMENDADOR.forEach { name ->
            val reference = referenciaCorte(name)
            if (name in sinFoto) {
                assertNull(reference)
                assertTrue(enlaceReferenciaCorte(name).startsWith("https://"))
            } else {
                assertNotNull(name, reference)
                assertEquals(name, reference!!.nombre)
            }
        }
        assertNull(referenciaCorte("Corte que no existe"))
        assertEquals("Taper Fade", referenciaCorte(" taper fade ")!!.nombre)
    }

    @Test fun classicPreferenceDoesNotReturnYouthfulOrSkinFadeStylesForAnyFace() {
        for (face in FormaFacial.entries) for (texture in TexturaCabello.entries) {
            val hair = DatosCabello(texture, DensidadCabello.MEDIA, LargoCabello.MEDIO,
                PreferenciaEstilo.CLASICO_DISCRETO, PreferenciaLaterales.CONSERVAR_CABELLO)
            val result = sugerirCortes(face, hair)
            assertEquals(3, result.size)
            assertTrue(result.all { it.nombre in CORTES_CLASICOS_DISCRETOS })
            assertFalse(result.any { it.nombre == "Degradado suave desde n.º 1" || it.nombre.contains("Fade") || it.nombre == "Buzz Cut" })
            assertTrue(result.all { it.indicaciones.contains("Conservar cabello") && it.indicaciones.contains("efecto casco") })
        }
    }

    @Test fun aSoftNumberOneRequestWinsOverGenericFadeScores() {
        for (face in FormaFacial.entries) {
            val hair = DatosCabello(TexturaCabello.RIZADO, DensidadCabello.ALTA, LargoCabello.MEDIO,
                PreferenciaEstilo.MODERNO, PreferenciaLaterales.DESDE_UNO)
            val result = sugerirCortes(face, hair)
            assertEquals("Degradado suave desde n.º 1", result.first().nombre)
            assertTrue(result.all { it.indicaciones.contains("sin bajar a cero ni a piel") })
            assertFalse(result.any { it.nombre in setOf("High Fade", "Mid Fade", "Burst Fade", "Buzz Cut") })
        }
    }

    @Test fun aMiddlePartIsAnOptionWhenLengthAllowsIt() {
        val hair = DatosCabello(TexturaCabello.LACIO, DensidadCabello.MEDIA, LargoCabello.MEDIO,
            PreferenciaEstilo.CLASICO_DISCRETO, PreferenciaLaterales.CONSERVAR_CABELLO)
        val result = sugerirCortes(FormaFacial.ALARGADO, hair)
        assertEquals("Clásico con raya al medio", result.first().nombre)
        assertTrue(result.first().indicaciones.contains("sin imponer una raya lateral"))
        assertFalse(sugerirCortes(FormaFacial.ALARGADO, hair.copy(largo = LargoCabello.CORTO)).any { it.nombre == "Clásico con raya al medio" })
    }

    @Test fun preservingLongSidesNeverFallsBackToARapadoIfLengthIsInsufficient() {
        val hair = DatosCabello(TexturaCabello.LACIO, DensidadCabello.MEDIA, LargoCabello.MUY_CORTO,
            PreferenciaEstilo.CLASICO_DISCRETO, PreferenciaLaterales.CONSERVAR_CABELLO)
        assertTrue(sugerirCortes(FormaFacial.OVALADO, hair).isEmpty())
    }

    @Test fun requestingACenterPartDoesNotImposeASidePartForAnyFace() {
        val hair = DatosCabello(TexturaCabello.ONDULADO, DensidadCabello.MEDIA, LargoCabello.MEDIO,
            PreferenciaEstilo.CLASICO_DISCRETO, PreferenciaLaterales.CONSERVAR_CABELLO, PreferenciaPeinado.AL_MEDIO)
        FormaFacial.entries.forEach { face ->
            val result = sugerirCortes(face, hair)
            assertEquals("Clásico con raya al medio", result.first().nombre)
            assertFalse(result.any { it.nombre.contains("Side Part") || it.nombre == "Corte ejecutivo clásico" })
            assertTrue(result.all { it.indicaciones.contains("sin imponer una raya lateral") })
        }
        assertTrue(sugerirCortes(FormaFacial.OVALADO, hair.copy(largo = LargoCabello.MUY_CORTO)).isEmpty())
    }

    @Test fun naturalPreferenceDoesNotForceAPartedHairstyle() {
        val hair = DatosCabello(TexturaCabello.RIZADO, DensidadCabello.ALTA, LargoCabello.MEDIO,
            PreferenciaEstilo.CLASICO_DISCRETO, PreferenciaLaterales.CONSERVAR_CABELLO, PreferenciaPeinado.NATURAL)
        val result = sugerirCortes(FormaFacial.CORAZON, hair)
        assertTrue(result.isNotEmpty())
        assertFalse(result.any { it.nombre.contains("raya") || it.nombre.contains("Side Part") })
        assertTrue(result.all { it.indicaciones.contains("caída natural") })
    }

    @Test fun externalReferenceContainsOnlyAnEncodedCutName() {
        val link = enlaceReferenciaCorte("Taper Fade & prueba")
        assertTrue(link.startsWith("https://www.google.com/search?tbm=isch&q="))
        assertTrue(link.contains("%26"))
        assertFalse(link.contains("foto"))
    }

    @Test fun participantAndReviewerCodesAreBoundedAndHaveNoSpaces() {
        assertTrue(codigoEvaluacionValido("P001"))
        assertTrue(codigoEvaluacionValido("B_01"))
        assertFalse(codigoEvaluacionValido(""))
        assertFalse(codigoEvaluacionValido("Criss Puma"))
        assertFalse(codigoEvaluacionValido("P".repeat(21)))
    }
}
