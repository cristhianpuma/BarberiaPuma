package com.example.barberia_puma

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun ClientDashboard(nombre: String, correo: String, uid: String, cerrarSesion: () -> Unit) {
    AppointmentChangeNotificationListener(uid = uid, esBarbero = false)
    val database = remember { FirebaseFirestore.getInstance() }
    var screen by rememberSaveable { mutableStateOf("Inicio") }
    var currentName by remember { mutableStateOf(nombre) }
    var business by remember { mutableStateOf(DatosNegocio()) }
    var schedule by remember { mutableStateOf(HorarioBarberia()) }
    var barbers by remember { mutableStateOf(emptyList<UsuarioBarberia>()) }
    var owners by remember { mutableStateOf(emptyList<UsuarioBarberia>()) }
    var services by remember { mutableStateOf(emptyList<ServicioBarberia>()) }
    var nextAppointment by remember { mutableStateOf<CitaBarberia?>(null) }
    var loading by remember { mutableStateOf(true) }
    var appointmentError by remember { mutableStateOf("") }
    var dataError by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }

    // Keep data subscriptions above all routes so changing tabs never stops updates.
    DisposableEffect(uid, retry) {
        val registrations = listOf(
            database.collection("usuarios").document(uid).addSnapshotListener { d, _ ->
                currentName = d?.getString("nombre")?.takeIf { it.isNotBlank() } ?: nombre
            },
            database.collection("usuarios").whereEqualTo("rol", "barbero").whereEqualTo("activo", true)
                .addSnapshotListener { result, error ->
                    if (error != null) dataError = "No se pudieron cargar los barberos. Vuelve a intentarlo."
                    else barbers = result?.documents.orEmpty().map { d -> UsuarioBarberia(uid = d.id,
                        nombre = d.getString("nombre").orEmpty(), correo = d.getString("correo").orEmpty(), rol = "barbero", activo = true) }
                },
            database.collection("usuarios").whereEqualTo("rol", "dueno").addSnapshotListener { result, error ->
                if (error != null) dataError = "No se pudo cargar la disponibilidad del dueño."
                else owners = result?.documents.orEmpty().filter { it.getBoolean("activo") != false }.map { d -> UsuarioBarberia(uid = d.id,
                    nombre = d.getString("nombre").orEmpty(), correo = d.getString("correo").orEmpty(), rol = "dueno", activo = true) }
            },
            database.collection("servicios").whereEqualTo("activo", true).addSnapshotListener { result, error ->
                if (error != null) dataError = "No se pudieron cargar los servicios. Vuelve a intentarlo."
                else services = result?.documents.orEmpty().map { d -> ServicioBarberia(id = d.id,
                    nombre = d.getString("nombre").orEmpty(), precio = d.getDouble("precio") ?: 0.0,
                    duracionMinutos = d.getLong("duracionMinutos") ?: 30L, activo = true) }.sortedBy { it.nombre }
            },
            database.collection("configuracion").document("horarios").addSnapshotListener { d, _ -> schedule = horarioDesdeDatos(d?.data) },
            database.collection("configuracion").document("negocio").addSnapshotListener { d, _ ->
                if (d?.exists() == true) business = DatosNegocio(direccion = d.getString("direccion").orEmpty(),
                    telefono = d.getString("telefono").orEmpty(), mensaje = d.getString("mensaje") ?: "Tu estilo, nuestra pasión.")
            },
            database.collection("citas").whereEqualTo("clienteUid", uid).addSnapshotListener { result, error ->
                loading = false
                appointmentError = if (error != null) "No se pudo actualizar tu próxima cita." else ""
                if (error == null) nextAppointment = result?.documents.orEmpty().map { d ->
                    CitaBarberia(id = d.id, servicioNombre = d.getString("servicioNombre").orEmpty(),
                        corteNombre = d.getString("corteNombre").orEmpty(), fecha = d.getString("fecha").orEmpty(),
                        hora = d.getString("hora").orEmpty(), horaVisible = d.getString("horaVisible").orEmpty(),
                        inicioMillis = d.getTimestamp("inicio")?.toDate()?.time ?: fechaHora(d.getString("fecha").orEmpty(), d.getString("hora").orEmpty())?.time ?: 0L,
                        estado = d.getString("estado") ?: "pendiente", barberoNombre = d.getString("barberoNombre").orEmpty())
                }.elegirProximaCita(System.currentTimeMillis())
            }
        )
        onDispose { registrations.forEach { it.remove() } }
    }
    BackHandler(enabled = screen != "Inicio") { screen = if (screen == "Beneficios") "Perfil" else "Inicio" }
    if (screen == "Reserva") {
        ReferenceBookingFlow(uid, currentName, correo, services, (owners + barbers).distinctBy { it.uid }, business.telefono) { screen = "Inicio" }
        return
    }
    val tabs = listOf("Inicio" to PumaNavigationIcon.HOME, "Citas" to PumaNavigationIcon.CALENDAR,
        "Estilos" to PumaNavigationIcon.SCISSORS, "Historial" to PumaNavigationIcon.HISTORY, "Perfil" to PumaNavigationIcon.PROFILE)
    PumaPanelFrame(tabs.map { (label, icon) -> PumaNavigationItem(icon, label) { screen = label } }, if (screen == "Beneficios") "Perfil" else screen) {
        when (screen) {
            "Citas" -> ClientAppointmentsScreen(uid) { screen = "Inicio" }
            "Historial" -> ClientAppointmentsScreen(uid, soloHistorial = true) { screen = "Inicio" }
            "Estilos" -> HairCatalogScreen(volver = { screen = "Inicio" })
            "Perfil" -> ClientProfileScreen(uid, currentName, correo, onBeneficios = { screen = "Beneficios" }, cerrarSesion = cerrarSesion) { screen = "Inicio" }
            "Beneficios" -> ClientLoyaltyScreen(uid) { screen = "Perfil" }
            else -> PumaPanelHome("Hola, ${currentName.substringBefore(" ")}", "Tu próximo estilo empieza aquí") {
                PumaAccionPrincipal("Reservar cita") { screen = "Reserva" }
                when {
                    loading -> Text("Cargando tu agenda…", color = PumaPalette.Muted)
                    appointmentError.isNotBlank() -> Text(appointmentError, color = PumaPalette.Error)
                    nextAppointment != null -> PumaTarjetaProximaCita(nextAppointment!!, "Barbero: ${nextAppointment!!.barberoNombre}")
                    else -> Text("Aún no tienes una próxima reserva.", color = PumaPalette.Muted)
                }
                if (dataError.isNotBlank() || appointmentError.isNotBlank()) {
                    Text(dataError, color = PumaPalette.Error)
                    androidx.compose.material3.TextButton(onClick = { dataError = ""; appointmentError = ""; loading = true; retry++ }) { Text("Reintentar") }
                }
                val days = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")
                val openDays = if (schedule.diasAbiertos.size == 7) "Todos los días" else
                    listOf(2, 3, 4, 5, 6, 7, 1).filter { it in schedule.diasAbiertos }.joinToString(", ") { days[it - 1] }
                PumaVisitCard(business, if (openDays.isBlank()) "Sin atención configurada" else
                    "$openDays · ${horaParaMostrar("", schedule.apertura)} a ${horaParaMostrar("", schedule.cierre)}")
            }
        }
    }
}
