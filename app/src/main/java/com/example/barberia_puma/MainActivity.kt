package com.example.barberia_puma

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.example.barberia_puma.ui.theme.BarberiaPumaTheme
import com.google.firebase.firestore.FirebaseFirestore

private val NegroPuma get() = PumaPalette.Background
private val DoradoPuma get() = PumaPalette.Primary
class MainActivity : ComponentActivity() {
    private var recordatoriosListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var accesoListener: com.google.firebase.auth.FirebaseAuth.AuthStateListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
        accesoListener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { acceso ->
            recordatoriosListener?.remove()
            val uid = acceso.currentUser?.uid
            limpiarRecordatoriosDeOtrasSesiones(applicationContext, uid)
            if (uid != null) {
                registrarNotificacionesPuma(applicationContext, uid)
                recordatoriosListener = FirebaseFirestore.getInstance().collection("citas")
                    .whereEqualTo("clienteUid", uid)
                    .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { resultado, error ->
                        if (error == null && resultado != null && !resultado.metadata.isFromCache &&
                            !resultado.metadata.hasPendingWrites() && auth.currentUser?.uid == uid) {
                            val citas = resultado.documents.filterNot { it.metadata.hasPendingWrites() }.map { d ->
                                CitaBarberia(id = d.id, clienteUid = uid, estado = d.getString("estado").orEmpty(),
                                    inicioMillis = d.getTimestamp("inicio")?.toDate()?.time ?: 0L,
                                    servicioNombre = d.getString("servicioNombre").orEmpty(),
                                    corteNombre = d.getString("corteNombre").orEmpty(),
                                    barberoNombre = d.getString("barberoNombre").orEmpty(),
                                    fecha = d.getString("fecha").orEmpty(), hora = d.getString("hora").orEmpty(),
                                    horaVisible = d.getString("horaVisible").orEmpty())
                            }
                            sincronizarRecordatoriosCitas(applicationContext, citas)
                            val ahora = System.currentTimeMillis()
                            citas.filter { it.estado in setOf("pendiente", "confirmada") &&
                                (it.inicioMillis == 0L || it.inicioMillis > ahora) }
                                .forEach { programarRevisionDeCita(applicationContext, uid, it.id) }
                        }
                    }
            }
        }
        auth.addAuthStateListener(accesoListener!!)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }

        setContent {
            BarberiaPumaTheme {
                PumaAppEntry()
            }
        }
    }

    override fun onDestroy() {
        accesoListener?.let { com.google.firebase.auth.FirebaseAuth.getInstance().removeAuthStateListener(it) }
        recordatoriosListener?.remove()
        super.onDestroy()
    }
}

internal fun normalizarRedSocial(red: String, valor: String): Uri? {
    val limpio = valor.trim()
    if (limpio.isBlank()) return null

    val dominio = when (red) {
        "Instagram" -> "instagram.com"
        "Facebook" -> "facebook.com"
        "TikTok" -> "tiktok.com"
        else -> return null
    }
    val minusculas = limpio.lowercase()
    val pareceUrl = minusculas.startsWith("http://") ||
        minusculas.startsWith("https://") ||
        minusculas.startsWith("www.") ||
        minusculas == dominio ||
        minusculas.startsWith("$dominio/")

    val url = if (pareceUrl) {
        if (minusculas.startsWith("http://") || minusculas.startsWith("https://")) {
            limpio
        } else {
            "https://$limpio"
        }
    } else {
        val usuario = limpio.removePrefix("@").trim('/').trim()
        if (usuario.isBlank()) return null
        val usuarioSeguro = Uri.encode(usuario)
        when (red) {
            "Instagram" -> "https://www.instagram.com/$usuarioSeguro"
            "Facebook" -> "https://www.facebook.com/$usuarioSeguro"
            else -> "https://www.tiktok.com/@$usuarioSeguro"
        }
    }

    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val esquema = uri.scheme?.lowercase()
    val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
    if (esquema !in setOf("http", "https")) return null
    if (host != dominio && !host.endsWith(".$dominio")) return null
    return uri
}
