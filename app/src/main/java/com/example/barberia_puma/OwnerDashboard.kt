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
import androidx.compose.runtime.LaunchedEffect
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
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

private val FondoPanel get() = PumaPalette.Background
private val DoradoPanel get() = PumaPalette.Primary
private val FondoTarjeta get() = PumaPalette.Surface
data class OpcionAdministrador(
    val icono: String,
    val titulo: String,
    val descripcion: String
)

@Composable
fun OwnerDashboard(
    nombre: String,
    correo: String,
    uid: String,
    cerrarSesion: () -> Unit
) {
    AppointmentChangeNotificationListener(uid = uid, esBarbero = true)
    val database = FirebaseFirestore.getInstance()
    var pantalla by rememberSaveable {
        mutableStateOf("panel")
    }
    var citasHoy by remember { mutableStateOf("—") }
    var pendientes by remember { mutableStateOf("—") }
    var errorPanel by remember { mutableStateOf("") }
    var solicitudes by remember { mutableStateOf(emptyList<CitaBarberia>()) }
    var aceptandoId by remember { mutableStateOf<String?>(null) }
    var respuestaReserva by remember { mutableStateOf("") }
    var errorReserva by remember { mutableStateOf(false) }
    var proximaCita by remember { mutableStateOf<CitaBarberia?>(null) }

    DisposableEffect(Unit) {
        val listener = database.collection("citas").addSnapshotListener { resultado, error ->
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

    fun volver() {
        pantalla = when (pantalla) {
            "cobrar", "ventas", "comisiones", "gastos", "cortes" -> "caja"
            "barberos", "servicios", "horarios", "negocio", "perfil" -> "ajustes"
            "disponibilidad" -> "mis_citas"
            else -> "panel"
        }
    }
    BackHandler(enabled = pantalla != "panel") { volver() }

    LaunchedEffect(Unit) {
        val comisionesRef = database.collection("configuracion").document("comisiones")
        comisionesRef.get().addOnSuccessListener { documento ->
            if (!documento.exists()) {
                comisionesRef.set(
                    mapOf(
                        "porcentaje" to 40.0,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                )
            }
        }

        // Catálogo inicial: se crea una sola vez y después puede editarse desde Servicios.
        listOf(
            Triple("corte_clasico", "Corte clásico", 15.0) to 30L,
            Triple("corte_clasico_semidegradado", "Corte clásico semidegradado", 20.0) to 45L,
            Triple("corte_degradado", "Corte degradado", 25.0) to 45L,
            Triple("corte_degradado_con_diseno", "Corte degradado con diseño", 30.0) to 60L,
            // La agenda trabaja con franjas de 15 minutos; cejas conserva sus 10 min
            // visibles y deja cinco minutos de margen antes de la siguiente reserva.
            Triple("perfilacion_cejas", "Perfilación de cejas", 5.0) to 15L,
            Triple("diseno_en_corte", "Diseño en corte", 7.0) to 15L,
            Triple(PUMA_SERVICIO_BARBA.id, PUMA_SERVICIO_BARBA.nombre, PUMA_SERVICIO_BARBA.precio) to PUMA_SERVICIO_BARBA.duracionMinutos,
            Triple("ondulacion", "Ondulación", 50.0) to 90L
        ).forEach { (servicio, duracion) ->
            val (id, nombreServicio, precio) = servicio
            val servicioRef = database.collection("servicios").document(id)
            servicioRef.get().addOnSuccessListener { documento ->
                if (!documento.exists()) {
                    servicioRef.set(
                        mapOf(
                            "nombre" to nombreServicio,
                            "precio" to precio,
                            "duracionMinutos" to duracion,
                            "activo" to true,
                            "creadoEn" to FieldValue.serverTimestamp(),
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }
    }

    val nav = listOf(
        PumaNavigationItem(PumaNavigationIcon.HOME, "Inicio") { pantalla = "panel" },
        PumaNavigationItem(PumaNavigationIcon.CALENDAR, "Agenda") { pantalla = "citas" },
        PumaNavigationItem(PumaNavigationIcon.CLIENTS, "Clientes") { pantalla = "clientes" },
        PumaNavigationItem(PumaNavigationIcon.WALLET, "Caja") { pantalla = "caja" },
        PumaNavigationItem(PumaNavigationIcon.SETTINGS, "Ajustes") { pantalla = "ajustes" }
    )
    val selected = when (pantalla) { "citas", "mis_citas", "disponibilidad" -> "Agenda"; "clientes" -> "Clientes"; "caja", "ventas", "cortes", "comisiones", "gastos", "cobrar" -> "Caja"; "ajustes", "negocio", "barberos", "horarios", "servicios", "perfil" -> "Ajustes"; else -> "Inicio" }
    PumaPanelFrame(nav, selected) {
        when (pantalla) {
            "recomendador" -> HairRecommendationScreen { pantalla = "panel" }
            "catalogo" -> HairCatalogScreen(volver = { pantalla = "panel" })
            "barberos" -> BarberManagementScreen { volver() }
            "servicios" -> ServiceManagementScreen { volver() }
            "citas", "mis_citas" -> Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    androidx.compose.material3.FilterChip(selected = pantalla == "citas", onClick = { pantalla = "citas" }, label = { Text("Agenda general") })
                    androidx.compose.material3.FilterChip(selected = pantalla == "mis_citas", onClick = { pantalla = "mis_citas" }, label = { Text("Mis atenciones") })
                }
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                    if (pantalla == "citas") AppointmentManagementScreen { pantalla = "panel" }
                    else BarberAppointmentsScreen(uid, nombre, correo, abrirDisponibilidad = { pantalla = "disponibilidad" }) { pantalla = "panel" }
                }
            }
            "disponibilidad" -> BarberAvailabilityScreen(uid) { volver() }
            "clientes" -> OwnerClientsScreen { pantalla = "panel" }
            "ventas", "comisiones" -> OwnerFinanceScreen(pantalla) { volver() }
            "gastos" -> OperationsManagementScreen(pantalla) { volver() }
            "horarios" -> ScheduleManagementScreen { volver() }
            "cortes" -> CutsSummaryScreen { volver() }
            "negocio" -> BusinessSettingsScreen { volver() }
            "perfil" -> ClientProfileScreen(uid, nombre, correo) { volver() }
            "cobrar" -> BarberBusinessScreen("cobrar", uid, nombre, correo) { volver() }
            "caja" -> PumaPanelHome("Caja y reportes", "Cobros y resultados de la barbería") {
                PumaPanelMenus.ownerCash.forEach { action -> PumaTile(action.title, action.icon) { pantalla = action.route } }
            }
            "ajustes" -> PumaPanelHome("Ajustes", "Personal, servicios y configuración") {
                PumaPanelMenus.ownerSettings.forEach { action -> PumaTile(action.title, action.icon) { pantalla = action.route } }
                PumaTile("Cerrar sesión", PumaNavigationIcon.PROFILE, onClick = cerrarSesion)
            }
            else -> PumaStaffHome("Panel del dueño", "Resumen de tu barbería", citasHoy, pendientes, proximaCita, errorPanel,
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
                }, onViewPending = { pantalla = "mis_citas" }
            ) { pantalla = it }
        }
    }
}
