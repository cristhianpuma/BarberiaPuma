package com.example.barberia_puma

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.barberia_puma.ui.theme.BarberiaPumaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PumaBeardServiceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun clientCanSelectBeardWithItsPriceAndDuration() {
        val selection = mutableStateOf(emptyList<ServicioBarberia>())
        compose.setContent { BarberiaPumaTheme {
            RefService(listOf(PUMA_SERVICIO_BARBA), selection.value) { selection.value = listOf(it) }
        } }
        compose.onNodeWithText("Perfilación de barba").assertIsDisplayed().performClick()
        compose.onNodeWithText("S/10", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("15 MIN", substring = true).assertExists()
        compose.runOnIdle { assertEquals(listOf(PUMA_SERVICIO_BARBA), selection.value) }
    }
}
