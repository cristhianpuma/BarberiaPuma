package com.example.barberia_puma

import org.junit.Assert.assertEquals
import org.junit.Test

class LoyaltyTest {
    @Test fun normalizaTelefonos() {
        assertEquals("51987654321", normalizarTelefono("+51 987 654 321"))
    }

    @Test fun usaUidParaClienteRegistrado() {
        assertEquals("abc123", fidelidadId("abc123", "987654321"))
    }

    @Test fun usaTelefonoParaClienteSinAplicacion() {
        assertEquals("tel_987654321", fidelidadId("", "987 654 321"))
    }

    @Test fun calculaProgresoYPremios() {
        val datos = FidelidadCliente(totalServicios = 27, recompensasCanjeadas = 1)
        assertEquals(7, datos.sellosActuales)
        assertEquals(1, datos.recompensasDisponibles)
        assertEquals(0, datos.faltantes)
    }
}
