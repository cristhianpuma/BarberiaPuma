package com.example.barberia_puma

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.barberia_puma.ui.theme.BarberiaPumaTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PumaFinalPanelsTest {
    @get:Rule val compose = createComposeRule()
    private fun screenshot(name: String) {
        val directory = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
        File(directory, name).outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun staffHomeHasOneAccessPerStyleFunctionAndNoRepeatedCashOrClientsButtons() {
        var route = ""
        compose.setContent { BarberiaPumaTheme {
            PumaStaffHome("Panel del dueño", "Resumen de tu barbería", "4", "1",
                CitaBarberia(servicioNombre = "Corte clásico", clienteNombre = "Cliente de prueba", fecha = "20/11/2026", hora = "16:00", estado = "confirmada"), "") { route = it }
        } }
        screenshot("puma-staff-final.png")
        compose.onAllNodesWithText("Recomendar corte").assertCountEquals(1)
        compose.onAllNodesWithText("Catálogo de cortes").assertCountEquals(1)
        compose.onNodeWithText("Mis clientes").assertDoesNotExist()
        compose.onNodeWithText("Cobrar").assertDoesNotExist()
        compose.onNodeWithText("Catálogo de cortes").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("catalogo", route) }
    }
    @Test fun facialPhotoToolsRequireAuthorization() {
        var continued = false
        compose.setContent { BarberiaPumaTheme { PumaPhotoConsentScreen({ continued = true }, {}) } }
        compose.onNodeWithText("Continuar con las fotos").performScrollTo().assertIsNotEnabled()
        compose.onNode(isToggleable()).performClick()
        compose.onNodeWithText("Continuar con las fotos").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(true, continued) }
    }
}
