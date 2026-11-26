package com.example.barberia_puma

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream

internal fun prepararComprobante(resolver: ContentResolver, uri: Uri): Blob {
    val imagen = decodificarFoto(resolver, uri)
    try {
        for (calidad in listOf(90, 75, 60, 45)) {
            val salida = ByteArrayOutputStream()
            check(imagen.compress(android.graphics.Bitmap.CompressFormat.JPEG, calidad, salida))
            val bytes = salida.toByteArray()
            if (bytes.size <= 250_000) return Blob.fromBytes(bytes)
        }
        error("La captura es demasiado grande. Recórtala y vuelve a adjuntarla.")
    } finally { imagen.recycle() }
}

@Composable
internal fun VerComprobanteYape(ventaId: String, disponible: Boolean) {
    if (!disponible) return
    var mostrar by remember(ventaId) { mutableStateOf(false) }
    var imagen by remember(ventaId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var cargando by remember(ventaId) { mutableStateOf(false) }
    var error by remember(ventaId) { mutableStateOf("") }
    TextButton(onClick = {
        mostrar = true; cargando = true; error = ""
        FirebaseFirestore.getInstance().collection("ventas").document(ventaId)
            .collection("comprobantes").document("pago").get()
            .addOnSuccessListener { doc ->
                val bytes = doc.getBlob("imagen")?.toBytes()
                imagen = bytes?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
                cargando = false
                if (imagen == null) error = "No se encontró la captura del comprobante."
            }.addOnFailureListener { cargando = false; error = "No se pudo cargar el comprobante. Revisa la conexión." }
    }) { Text("VER COMPROBANTE DE YAPE") }
    if (mostrar) AlertDialog(onDismissRequest = { mostrar = false }, title = { Text("Comprobante de Yape") },
        text = {
            when {
                cargando -> Text("Cargando comprobante…")
                error.isNotEmpty() -> Text(error)
                imagen != null -> Image(imagen!!.asImageBitmap(), "Captura de pago adjuntada", Modifier.fillMaxWidth().heightIn(max = 420.dp))
            }
        }, confirmButton = { TextButton(onClick = { mostrar = false }) { Text("Cerrar") } })
}
