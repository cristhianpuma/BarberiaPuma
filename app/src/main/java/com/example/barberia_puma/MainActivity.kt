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

private val NegroPuma = Color(0xFF0D0D0D)
private val DoradoPuma = Color(0xFFD4AF37)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }

        setContent {
            BarberiaPumaTheme {
                GoogleAccessApp()
            }
        }
    }
}

@Composable
fun PantallaBienvenida(
    irCliente: () -> Unit,
    irBarbero: () -> Unit
) {
    val contexto = LocalContext.current
    var datosNegocio by remember { mutableStateOf(DatosNegocio()) }
    DisposableEffect(Unit) {
        val listener = FirebaseFirestore.getInstance().collection("configuracion").document("negocio")
            .addSnapshotListener { documento, _ ->
                if (documento != null && documento.exists()) {
                    datosNegocio = DatosNegocio(
                        direccion = documento.getString("direccion").orEmpty(),
                        telefono = documento.getString("telefono").orEmpty(),
                        mensaje = documento.getString("mensaje") ?: "Tu estilo, nuestra pasión.",
                        instagram = documento.getString("instagram").orEmpty(),
                        facebook = documento.getString("facebook").orEmpty(),
                        tiktok = documento.getString("tiktok").orEmpty()
                    )
                }
            }
        onDispose { listener.remove() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NegroPuma)
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.barberia_icon),
            contentDescription = "Logo de Barbería Puma",
            modifier = Modifier.size(190.dp)
        )

        Text(
            text = "BARBERÍA",
            color = Color.White,
            fontSize = 25.sp,
            letterSpacing = 5.sp
        )

        Text(
            text = "PUMA",
            color = DoradoPuma,
            fontSize = 50.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = datosNegocio.mensaje,
            color = Color.LightGray,
            fontSize = 17.sp
        )

        if (datosNegocio.direccion.isNotBlank()) {
            Text("📍 ${datosNegocio.direccion}", color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        }
        if (datosNegocio.telefono.isNotBlank()) {
            Text("📞 ${datosNegocio.telefono}", color = Color.White, modifier = Modifier.padding(top = 6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            listOf(
                Triple("📷", "Instagram", datosNegocio.instagram),
                Triple("◉", "Facebook", datosNegocio.facebook),
                Triple("♪", "TikTok", datosNegocio.tiktok)
            ).forEach { (icono, nombreRed, valor) ->
                TextButton(
                    enabled = valor.isNotBlank(),
                    onClick = { abrirRedSocial(contexto, nombreRed, valor) }
                ) {
                    Text("$icono $nombreRed", color = if (valor.isNotBlank()) DoradoPuma else Color.Gray, fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(42.dp))

        Text(
            text = "¿CÓMO DESEAS INGRESAR?",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(24.dp))

        TarjetaRol(
            titulo = "SOY CLIENTE",
            subtitulo = "Reserva tu próxima cita",
            fondo = DoradoPuma,
            colorTexto = NegroPuma,
            alClick = irCliente
        )

        Spacer(modifier = Modifier.height(18.dp))

        TarjetaRol(
            titulo = "SOY BARBERO",
            subtitulo = "Gestiona tu agenda y clientes",
            fondo = NegroPuma,
            colorTexto = DoradoPuma,
            tieneBorde = true,
            alClick = irBarbero
        )

        Spacer(modifier = Modifier.height(48.dp))

        Text(
            text = "¿Aún no tienes una cuenta?",
            color = Color.LightGray
        )

        Text(
            text = "REGÍSTRATE",
            color = DoradoPuma,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp).clickable { irCliente() }
        )
    }
}

private fun abrirRedSocial(contexto: Context, red: String, valor: String) {
    val uri = normalizarRedSocial(red, valor) ?: return
    runCatching {
        contexto.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}

private fun normalizarRedSocial(red: String, valor: String): Uri? {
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

@Composable
fun TarjetaRol(
    titulo: String,
    subtitulo: String,
    fondo: Color,
    colorTexto: Color,
    tieneBorde: Boolean = false,
    alClick: () -> Unit
) {
    val forma = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(115.dp)
            .clip(forma)
            .background(fondo)
            .then(
                if (tieneBorde) Modifier.border(2.dp, DoradoPuma, forma)
                else Modifier
            )
            .clickable { alClick() }
            .padding(22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = subtitulo,
            color = colorTexto.copy(alpha = 0.75f),
            fontSize = 14.sp
        )

        Text(
            text = titulo,
            color = colorTexto,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold
        )
    }
}


