package com.example.barberia_puma

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun PumaPhotoConsentScreen(onContinue: () -> Unit, onBack: () -> Unit) {
    var authorized by rememberSaveable { mutableStateOf(false) }
    PumaPanelHome("Recomendación de cortes", "Autorización para analizar fotografías") {
        Text("Antes de tomar o seleccionar fotos, explica el análisis al cliente y solicita su autorización.", color = PumaPalette.Text)
        Text("El análisis se realiza en este dispositivo. Este módulo no sube las fotos a la base de datos de la barbería. Las fotos seleccionadas de la galería permanecen en su ubicación original.", color = PumaPalette.Muted)
        Text("La forma del rostro es aproximada. Las sugerencias se basan en detección facial y reglas de estilos; el barbero y el cliente eligen el corte final.", color = PumaPalette.Muted)
        Text("Guardar una evaluación es opcional, requiere una autorización adicional y no guarda fotos ni nombres.", color = PumaPalette.Muted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Checkbox(checked = authorized, onCheckedChange = { authorized = it })
            Text("El cliente autoriza el uso de sus fotos para esta recomendación.", color = PumaPalette.Text, modifier = Modifier.weight(1f))
        }
        Button(onClick = onContinue, enabled = authorized, modifier = Modifier.fillMaxWidth()) { Text("Continuar con las fotos") }
        TextButton(onClick = onBack) { Text("Volver sin analizar fotos") }
    }
}
