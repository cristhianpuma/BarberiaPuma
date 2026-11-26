package com.example.barberia_puma

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.barberia_puma.ui.theme.BarberiaPumaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PumaQuickReservationsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun barberCanAcceptFromHomeAndOpenAgenda() {
        val request = CitaBarberia(id = "solicitud", clienteNombre = "Cris Puma",
            servicioNombre = "Corte clásico + Perfilado de barba", fecha = "27/11/2026", hora = "15:00")
        var accepted = ""
        var agendaOpened = false
        val processing = mutableStateOf<String?>(null)
        compose.setContent { BarberiaPumaTheme {
            PumaStaffHome("Hola, Barbero", "Organiza tus atenciones de hoy", "1", "1", null, "",
                pendingRequests = listOf(request), processingId = processing.value,
                onAccept = { accepted = it.id; processing.value = it.id },
                onViewPending = { agendaOpened = true }, onNavigate = {})
        } }
        compose.onNodeWithText("Tienes una nueva solicitud").assertIsDisplayed()
        compose.onNodeWithText("Cris Puma").assertIsDisplayed()
        compose.onNodeWithText(request.servicioNombre).assertIsDisplayed()
        compose.onNodeWithText("Aceptar reserva").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(request.id, accepted) }
        compose.onNodeWithText("Aceptando reserva…").assertIsNotEnabled()
        compose.onNodeWithText("Ver detalles en Agenda").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, agendaOpened) }
    }

    @Test fun noRequestCardAppearsWhenThereAreNoPendingReservations() {
        compose.setContent { BarberiaPumaTheme {
            PumaPendingRequests(emptyList(), null, {}, {})
        } }
        compose.onNodeWithText("Aceptar reserva").assertDoesNotExist()
        compose.onNodeWithText("Tienes una nueva solicitud").assertDoesNotExist()
    }
}
