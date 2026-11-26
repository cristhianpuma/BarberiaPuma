package com.example.barberia_puma

import org.junit.Assert.*
import org.junit.Test

class ScheduleValidationTest {
    @Test fun conservaHorarioPredeterminadoCuandoNoHayConfiguracion() {
        assertEquals(HorarioBarberia(), horarioDesdeDatos(null))
    }
    @Test fun respetaDiasYHorasGuardados() {
        assertEquals(HorarioBarberia("09:15", "18:30", setOf(2, 4)),
            horarioDesdeDatos(mapOf("apertura" to "09:15", "cierre" to "18:30", "diasAbiertos" to listOf(2L, 4L))))
    }
    @Test fun noAbreTodosLosDiasCuandoEstanCerrados() {
        assertTrue(horarioDesdeDatos(mapOf("diasAbiertos" to emptyList<Int>())).diasAbiertos.isEmpty())
    }
    @Test fun configuracionMalformadaFallaCerrada() {
        assertTrue(horarioDesdeDatos(mapOf("apertura" to "25:00")).diasAbiertos.isEmpty())
        assertTrue(horarioDesdeDatos(mapOf("apertura" to "20:00", "cierre" to "10:00")).diasAbiertos.isEmpty())
    }
    @Test fun horarioDeTodoElDiaSigueValidandoLaHoraYElFinal() {
        assertFalse(citaCabeEnHorario("99:00", 30, "00:00", "23:59"))
        assertFalse(citaCabeEnHorario("23:45", 30, "00:00", "23:59"))
        assertTrue(citaCabeEnHorario("00:00", 30, "00:00", "23:59"))
    }
}
