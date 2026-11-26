package com.example.barberia_puma

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PumaPushTest {
    private val data = mapOf("tipo" to "nueva_reserva", "destinatarioUid" to "barbero", "citaId" to "cita")
    @Test fun acceptsOnlyTheCurrentRecipientsReservationMessage() {
        assertTrue(esAvisoReservaParaSesion(data, "barbero"))
        assertFalse(esAvisoReservaParaSesion(data, "otro"))
        assertFalse(esAvisoReservaParaSesion(data, null))
    }
    @Test fun ignoresIncompleteOrUnrelatedMessages() {
        assertFalse(esAvisoReservaParaSesion(data - "citaId", "barbero"))
        assertFalse(esAvisoReservaParaSesion(data + ("tipo" to "otro"), "barbero"))
    }
}
