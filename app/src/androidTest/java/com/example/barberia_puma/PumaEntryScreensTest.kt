package com.example.barberia_puma

import android.graphics.Bitmap
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.barberia_puma.ui.theme.BarberiaPumaTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PumaEntryScreensTest {
    @get:Rule val compose = createComposeRule()
    private fun screenshot(name: String) {
        val directory = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)!!
        File(directory, name).outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun loginShowsSocialLogosAndPreservesGoogleActionAndRole() {
        var selectedRole = "Cliente"
        var signIns = 0
        compose.setContent {
            var role by remember { mutableStateOf("Cliente") }
            BarberiaPumaTheme { PumaLoginContent(role, false, "", DatosNegocio(facebook = "", instagram = ""),
                onRole = { role = it; selectedRole = it }, onGoogle = { signIns++ }) }
        }
        compose.onNodeWithText("Inicio de sesión").assertIsDisplayed()
        screenshot("puma-login.png")
        compose.onNodeWithText("Barbero / Dueño").performClick()
        compose.runOnIdle { assertEquals("Barbero", selectedRole) }
        compose.onNodeWithText("Continuar con Google").performClick()
        compose.runOnIdle { assertEquals(1, signIns) }
        compose.onNodeWithContentDescription("Abrir Facebook de Barbería Puma").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("El enlace de Facebook todavía no está configurado.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Abrir Instagram de Barbería Puma").assertExists()
        compose.onNodeWithContentDescription("Abrir TikTok de Barbería Puma").assertExists()
        compose.onNodeWithContentDescription("Activar tema oscuro").assertDoesNotExist()
        compose.onNodeWithContentDescription("Activar tema claro").assertDoesNotExist()
        compose.onNodeWithText("Inicio de sesión").assertExists()
    }
    @Test fun splashDisplaysRealBrand() {
        compose.setContent { BarberiaPumaTheme { PumaSplashScreen() } }
        compose.onNodeWithContentDescription("Logo de Barbería Puma").assertIsDisplayed()
        compose.onNodeWithText("PUMA").assertIsDisplayed()
        screenshot("puma-splash.png")
    }
}
