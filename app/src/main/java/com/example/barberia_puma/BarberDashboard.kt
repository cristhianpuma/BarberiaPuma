package com.example.barberia_puma

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore

private val FondoBarbero get() = PumaPalette.Background
private val DoradoBarbero get() = PumaPalette.Primary
private val TarjetaBarbero get() = PumaPalette.Surface
data class OpcionBarbero(
    val icono: String,
    val titulo: String,
    val descripcion: String
)

@Composable
fun BarberDashboard(
    nombre: String,
    correo: String,
    uid: String,
    cerrarSesion: () -> Unit
) {
    AppointmentChangeNotificationListener(uid = uid, esBarbero = true)
    var pantalla by rememberSaveable { mutableStateOf("panel") }
    var citasHoy by remember { mutableStateOf("—") }
    var pendientes by remember { mutableStateOf("—") }
    var errorPanel by remember { mutableStateOf("") }
    var solicitudes by remember { mutableStateOf(emptyList<CitaBarberia>()) }
    var aceptandoId by remember { mutableStateOf<String?>(null) }
    var respuestaReserva by remember { mutableStateOf("") }
    var errorReserva by remember { mutableStateOf(false) }
    var proximaCita by remember { mutableStateOf<CitaBarberia?>(null) }
    val database = remember { FirebaseFirestore.getInstance() }

    DisposableEffect(uid) {
        val listener = database.collection("citas")
            .whereEqualTo("barberoUid", uid)
            .addSnapshotListener { resultado, error ->
            errorPanel = if (error != null) "No se pudo actualizar la agenda. Revisa tu conexión." else ""
            if (error != null) return@addSnapshotListener
            val fechaHoy = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale("es", "PE")).apply { timeZone = java.util.TimeZone.getTimeZone("America/Lima") }.format(java.util.Date())
            citasHoy = resultado?.documents?.count { it.getString("fecha") == fechaHoy && it.getString("estado") !in listOf("cancelada", "rechazada") }?.toString() ?: "0"
            pendientes = resultado?.documents?.count { it.getString("estado") == "pendiente" }?.toString() ?: "0"
                val ahora = System.currentTimeMillis()
                val citasRecibidas = resultado?.documents?.map { documento ->
                    CitaBarberia(
                        id = documento.id,
                    barberoUid = documento.getString("barberoUid").orEmpty(),
                        clienteNombre = documento.getString("clienteNombre").orEmpty(),
                        servicioNombre = documento.getString("servicioNombre").orEmpty(),
                        corteNombre = documento.getString("corteNombre").orEmpty(),
                        fecha = documento.getString("fecha").orEmpty(),
                        hora = documento.getString("hora").orEmpty(),
                        horaVisible = documento.getString("horaVisible").orEmpty(),
                        inicioMillis = documento.getTimestamp("inicio")?.toDate()?.time
                            ?: fechaHora(documento.getString("fecha").orEmpty(), documento.getString("hora").orEmpty())?.time
                            ?: 0L,
                        estado = documento.getString("estado") ?: "pendiente"
                    )
                }.orEmpty()
                solicitudes = solicitudesPendientes(citasRecibidas, uid, ahora)
                proximaCita = citasRecibidas.filter { it.estado != "pendiente" }.elegirProximaCita(ahora)
            }
        onDispose { listener.remove() }
    }

    BackHandler(enabled = pantalla != "panel") {
        pantalla = when (pantalla) { "cobrar", "ingresos" -> "caja"; "disponibilidad" -> "citas"; else -> "panel" }
    }

    val nav = listOf(
        PumaNavigationItem(PumaNavigationIcon.HOME, "Inicio") { pantalla = "panel" },
        PumaNavigationItem(PumaNavigationIcon.CALENDAR, "Agenda") { pantalla = "citas" },
        PumaNavigationItem(PumaNavigationIcon.CLIENTS, "Clientes") { pantalla = "clientes" },
        PumaNavigationItem(PumaNavigationIcon.WALLET, "Caja") { pantalla = "caja" },
        PumaNavigationItem(PumaNavigationIcon.PROFILE, "Perfil") { pantalla = "perfil" }
    )
    val selected = when (pantalla) { "citas", "disponibilidad" -> "Agenda"; "clientes" -> "Clientes"; "caja", "ingresos", "cobrar" -> "Caja"; "perfil" -> "Perfil"; else -> "Inicio" }
    PumaPanelFrame(nav, selected) {
        when (pantalla) {
            "recomendador" -> HairRecommendationScreen { pantalla = "panel" }
            "catalogo" -> HairCatalogScreen(volver = { pantalla = "panel" })
            "citas" -> BarberAppointmentsScreen(uid, nombre, correo, abrirDisponibilidad = { pantalla = "disponibilidad" }) { pantalla = "panel" }
            "disponibilidad" -> BarberAvailabilityScreen(uid) { pantalla = "citas" }
            "clientes" -> BarberBusinessScreen("clientes", uid, nombre, correo) { pantalla = "panel" }
            "cobrar", "ingresos" -> BarberBusinessScreen(pantalla, uid, nombre, correo) { pantalla = "caja" }
            "caja" -> PumaPanelHome("Mi caja", "Cobros, ingresos y comisiones") {
                PumaPanelMenus.barberCash.forEach { action -> PumaTile(action.title, action.icon) { pantalla = action.route } }
            }
            "perfil" -> ClientProfileScreen(uid, nombre, correo, cerrarSesion = cerrarSesion) { pantalla = "panel" }
            else -> PumaStaffHome("Hola, " + nombre.substringBefore(" "), "Organiza tus atenciones de hoy", citasHoy, pendientes, proximaCita, errorPanel,
                pendingRequests = solicitudes, processingId = aceptandoId,
                feedback = respuestaReserva, feedbackError = errorReserva,
                onAccept = { cita ->
                    if (aceptandoId == null) {
                        aceptandoId = cita.id
                        respuestaReserva = ""
                        aceptarReservaBarbero(database, cita, uid, nombre, correo) { success, detail ->
                            aceptandoId = null
                            errorReserva = !success
                            respuestaReserva = detail
                        }
                    }
                }, onViewPending = { pantalla = "citas" }
            ) { pantalla = it }
        }
    }
}
