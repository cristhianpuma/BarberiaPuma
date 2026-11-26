package com.example.barberia_puma.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.barberia_puma.PumaPalette

private val BrandColors = lightColorScheme(
    primary = PumaPalette.Accent, onPrimary = Color.White,
    primaryContainer = PumaPalette.PrimaryContainer, onPrimaryContainer = PumaPalette.Text,
    secondary = PumaPalette.Accent, onSecondary = Color.White,
    secondaryContainer = PumaPalette.SurfaceAlt, onSecondaryContainer = PumaPalette.Text,
    tertiary = PumaPalette.Accent, background = PumaPalette.Background,
    onBackground = PumaPalette.Text, surface = PumaPalette.Surface,
    onSurface = PumaPalette.Text, surfaceVariant = PumaPalette.SurfaceAlt,
    onSurfaceVariant = PumaPalette.Muted, outline = PumaPalette.Border,
    error = PumaPalette.Error, onError = Color.White,
    errorContainer = PumaPalette.ErrorContainer, onErrorContainer = PumaPalette.Error
)

@Composable
fun BarberiaPumaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = BrandColors, typography = Typography, content = content)
}
