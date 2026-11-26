package com.example.barberia_puma

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class BookingUtilsTest {

    @Test fun barbaDeQuinceMinutosSoloOcupaUnaFranja() {
        val inicio = fechaHora("10/10/2026", "10:00")!!
        val siguiente = fechaHora("10/10/2026", "10:15")!!
        val slots = construirSlots("barbero", inicio, 15)
        assertEquals(1, slots.size)
        assertTrue(slots.intersect(construirSlots("barbero", siguiente, 15).toSet()).isEmpty())
        assertTrue(citaCabeEnHorario("21:45", 15, "08:00", "22:00"))
        assertFalse(citaCabeEnHorario("21:45", 30, "08:00", "22:00"))
    }

    @Test
    fun proximaCitaPriorizaElHorarioSobreElOrdenDeRegistro() {
        val cancelada = CitaBarberia(id = "cancelada", estado = "cancelada", inicioMillis = 1_100)
        val pasada = CitaBarberia(id = "pasada", estado = "confirmada", inicioMillis = 900)
        val pendiente = CitaBarberia(id = "pendiente", estado = "pendiente", inicioMillis = 1_200)
        val confirmada = CitaBarberia(id = "confirmada", estado = "confirmada", inicioMillis = 1_300)
        assertEquals(pendiente, listOf(confirmada, pasada, cancelada, pendiente).elegirProximaCita(1_000))
        assertEquals(confirmada, listOf(pendiente, confirmada).elegirProximaCita(1_250))
        assertNull(listOf(cancelada, pasada).elegirProximaCita(1_000))
    }

    @Test
    fun convertirHora24A12_manejaMedianocheMediodiaYTarde() {
        assertEquals("12:00" to "AM", convertirHora24A12("00:00"))
        assertEquals("12:00" to "PM", convertirHora24A12("12:00"))
        assertEquals("2:30" to "PM", convertirHora24A12("14:30"))
        assertNull(convertirHora24A12("24:00"))
    }
    @Test
    fun convierteHoraDeDoceHorasSinAmbiguedad() {
        assertEquals("00:00", convertirHora12A24("12:00", "AM"))
        assertEquals("12:00", convertirHora12A24("12:00", "PM"))
        assertEquals("14:15", convertirHora12A24("2:15", "PM"))
        assertEquals(null, convertirHora12A24("2.15", "PM"))
    }

    @Test
    fun validaIntervalosDeQuinceMinutos() {
        assertTrue(esHoraEnIntervalo15("09:00"))
        assertTrue(esHoraEnIntervalo15("09:45"))
        assertFalse(esHoraEnIntervalo15("09:07"))
    }

    @Test
    fun impideQueUnaCitaTermineDespuesDelCierre() {
        assertTrue(citaCabeEnHorario("18:30", 60, "09:00", "20:00"))
        assertFalse(citaCabeEnHorario("19:30", 60, "09:00", "20:00"))
    }

    @Test
    fun slotsNormalizadosDetectanCrucesAunqueCambieElMinuto() {
        val base = fechaHora("10/10/2026", "10:00")
        val desplazada = fechaHora("10/10/2026", "10:07")
        assertNotNull(base)
        assertNotNull(desplazada)
        val slotsBase = construirSlots("barbero", base ?: Date(), 30)
        val slotsDesplazados = construirSlots("barbero", desplazada ?: Date(), 30)
        assertTrue(slotsBase.intersect(slotsDesplazados.toSet()).isNotEmpty())
    }

    @Test
    fun reservaDeCientoCincoMinutosOcupaSieteSlotsDeQuince() {
        val inicio = fechaHora("10/10/2026", "10:00")
        assertNotNull(inicio)

        val slots = construirSlots("barbero", inicio ?: Date(), 105)

        assertEquals(7, slots.size)
        assertEquals(7, slots.distinct().size)
        assertTrue(slots.first().endsWith("20261010_1000"))
        assertTrue(slots.last().endsWith("20261010_1130"))
    }
}
