package com.example.barberia_puma

import androidx.compose.runtime.*
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.barberia_puma.ui.theme.BarberiaPumaTheme
import org.junit.Rule
import org.junit.Test

class PumaNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun navigationMarksSelectedTabAndKeepsDestinationsReachable() {
        compose.setContent {
            var destination by remember { mutableStateOf("Inicio") }
            BarberiaPumaTheme {
                PumaPanelFrame(listOf(
                    PumaNavigationItem(PumaNavigationIcon.HOME, "Inicio") { destination = "Inicio" },
                    PumaNavigationItem(PumaNavigationIcon.CALENDAR, "Agenda") { destination = "Agenda" },
                    PumaNavigationItem(PumaNavigationIcon.CLIENTS, "Clientes") { destination = "Clientes" },
                    PumaNavigationItem(PumaNavigationIcon.REPORT, "Reportes") { destination = "Reportes" },
                    PumaNavigationItem(PumaNavigationIcon.SETTINGS, "Ajustes") { destination = "Ajustes" }
                ), destination) { Text("Pantalla: $destination") }
            }
        }
        compose.onNodeWithText("Inicio").assertIsSelected()
        listOf("Agenda", "Clientes", "Reportes", "Ajustes", "Inicio").forEach { label ->
            compose.onNodeWithText(label).performClick().assertIsSelected()
            compose.onNodeWithText("Pantalla: $label").assertIsDisplayed()
        }
    }
}
