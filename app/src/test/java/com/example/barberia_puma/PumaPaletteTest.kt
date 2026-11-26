package com.example.barberia_puma

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class PumaPaletteTest {
    private fun contrast(a: Color, b: Color): Float {
        val first = a.luminance(); val second = b.luminance()
        return (maxOf(first, second) + 0.05f) / (minOf(first, second) + 0.05f)
    }
    @Test fun warmBrandPaletteKeepsTextAndActionsReadable() {
        listOf(PumaPalette.Background, PumaPalette.Surface, PumaPalette.SurfaceAlt).forEach { surface ->
            assertTrue("Primary text contrast", contrast(PumaPalette.Text, surface) >= 4.5f)
            assertTrue("Secondary text contrast", contrast(PumaPalette.Muted, surface) >= 4.5f)
            assertTrue("Accent text contrast", contrast(PumaPalette.Accent, surface) >= 4.5f)
        }
        assertTrue("Button text contrast", contrast(PumaPalette.Primary, PumaPalette.OnPrimary) >= 4.5f)
        assertTrue("Error text contrast", contrast(PumaPalette.Error, PumaPalette.ErrorContainer) >= 4.5f)
        assertTrue("Success text contrast", contrast(PumaPalette.Success, PumaPalette.SuccessContainer) >= 4.5f)
    }
}
