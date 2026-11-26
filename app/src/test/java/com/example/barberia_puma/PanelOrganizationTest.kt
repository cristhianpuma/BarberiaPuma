package com.example.barberia_puma

import org.junit.Assert.*
import org.junit.Test

class PanelOrganizationTest {
    @Test fun eachStaffFunctionHasOneMenuDestination() {
        listOf(PumaPanelMenus.styles + PumaPanelMenus.barberCash,
            PumaPanelMenus.styles + PumaPanelMenus.ownerCash + PumaPanelMenus.ownerSettings).forEach { menu ->
            assertEquals(menu.size, menu.map { it.route }.distinct().size)
        }
    }
    @Test fun activeAndHistoricalAppointmentsNeverOverlap() {
        val now = 1000L
        val data = listOf(
            CitaBarberia(id = "upcoming", estado = "confirmada", inicioMillis = 2000L),
            CitaBarberia(id = "pending", estado = "pendiente", inicioMillis = 2000L),
            CitaBarberia(id = "past", estado = "confirmada", inicioMillis = 900L),
            CitaBarberia(id = "done", estado = "atendida", inicioMillis = 2000L),
            CitaBarberia(id = "cancelled", estado = "cancelada", inicioMillis = 2000L),
            CitaBarberia(id = "rejected", estado = "rechazada", inicioMillis = 2000L))
        val history = data.filter { esCitaHistorica(it, now) }
        val active = data.filterNot { esCitaHistorica(it, now) }
        assertEquals(setOf("upcoming", "pending"), active.map { it.id }.toSet())
        assertEquals(setOf("past", "done", "cancelled", "rejected"), history.map { it.id }.toSet())
        assertTrue(active.toSet().intersect(history.toSet()).isEmpty())
        assertEquals(data.size, active.size + history.size)
    }
}
