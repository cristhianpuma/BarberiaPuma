package com.example.barberia_puma

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickReservationsTest {
    @Test fun beardServiceIsSelectableWithoutDuplicatingAnExistingAlias() {
        val alias = PUMA_SERVICIO_BARBA.copy(id = "barba", nombre = "Perfilado de barba")
        val services = serviciosParaReserva(listOf(alias, PUMA_SERVICIO_BARBA,
            PUMA_SERVICIO_BARBA.copy(id = "inactivo", activo = false)))
        assertEquals(1, services.size)
        assertEquals(true, services.single().activo)
        assertEquals("Perfilación de barba", services.single().nombre)
        assertEquals(10.0, services.single().precio, 0.0)
        assertEquals(15L, services.single().duracionMinutos)
        assertEquals(listOf(PUMA_SERVICIO_BARBA), serviciosParaReserva(listOf(PUMA_SERVICIO_BARBA)))
    }

    @Test fun homeShowsOnlyOwnFuturePendingReservationsInAppointmentOrder() {
        val now = 1_800_000_000_000L
        val reservation = CitaBarberia(id = "later", barberoUid = "barbero", inicioMillis = now + 120_000)
        val earliest = reservation.copy(id = "first", inicioMillis = now + 60_000)
        val result = solicitudesPendientes(listOf(reservation, earliest,
            reservation.copy(id = "other", barberoUid = "otro"),
            reservation.copy(id = "confirmed", estado = "confirmada"),
            reservation.copy(id = "expired", inicioMillis = now - 60_000)), "barbero", now)
        assertEquals(listOf("first", "later"), result.map { it.id })
    }
}
