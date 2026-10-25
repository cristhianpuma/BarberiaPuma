package com.example.barberia_puma

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import java.util.Date
import java.util.Calendar
import java.util.Locale

@Composable
fun ClientDashboard(nombre: String, correo: String, uid: String, cerrarSesion: () -> Unit) {
    AppointmentChangeNotificationListener(uid = uid, esBarbero = false)
    val context = LocalContext.current
    val database = remember { FirebaseFirestore.getInstance() }
    var fecha by remember {
        val hoy = Calendar.getInstance()
        mutableStateOf(
            "%02d/%02d/%04d".format(
                hoy.get(Calendar.DAY_OF_MONTH),
                hoy.get(Calendar.MONTH) + 1,
                hoy.get(Calendar.YEAR)
            )
        )
    }
    var hora by remember { mutableStateOf("") }
    var periodoHora by remember { mutableStateOf("AM") }
    var mensaje by remember { mutableStateOf("") }
    var mostrarMisCitas by remember { mutableStateOf(false) }
    var mostrarCatalogo by remember { mutableStateOf(false) }
    var mostrarInicioReserva by remember { mutableStateOf(false) }
    var corteEscrito by remember { mutableStateOf("") }
    var corteCatalogoElegido by remember { mutableStateOf<CorteCatalogo?>(null) }
    var barberosActivos by remember { mutableStateOf(emptyList<UsuarioBarberia>()) }
    var duenos by remember { mutableStateOf(emptyList<UsuarioBarberia>()) }
    var errorListaBarberos by remember { mutableStateOf("") }
    var errorListaDuenos by remember { mutableStateOf("") }
    val barberos = remember(barberosActivos, duenos) {
        (duenos + barberosActivos).distinctBy { it.uid }
    }
    var barberoElegido by remember { mutableStateOf<UsuarioBarberia?>(null) }
    var errorReserva by remember { mutableStateOf("") }
    var reservando by remember { mutableStateOf(false) }
    var horario by remember { mutableStateOf(HorarioBarberia()) }
    var datosNegocio by remember { mutableStateOf(DatosNegocio()) }
    var mostrarPerfil by remember { mutableStateOf(false) }
    var mostrarBeneficios by remember { mutableStateOf(false) }
    var mostrarDisenoReferencia by remember { mutableStateOf(false) }
    var mostrarReservaConfirmada by remember { mutableStateOf(false) }
    val serviciosBaseReserva = listOf(
        ServicioBarberia("corte_clasico", "Corte clásico", 15.0, 30L, true),
        ServicioBarberia("corte_clasico_semidegradado", "Corte clásico semidegradado", 20.0, 45L, true),
        ServicioBarberia("corte_degradado", "Corte degradado", 25.0, 45L, true),
        ServicioBarberia("corte_degradado_con_diseno", "Corte degradado con diseño", 30.0, 60L, true),
        ServicioBarberia("perfilacion_cejas", "Perfilación de cejas", 5.0, 15L, true),
        ServicioBarberia("diseno_en_corte", "Diseño en corte", 7.0, 15L, true),
        ServicioBarberia("perfilado_barba", "Perfilado de barba", 10.0, 15L, true),
        ServicioBarberia("ondulacion", "Ondulación", 50.0, 90L, true)
    )
    var serviciosReserva by remember { mutableStateOf(serviciosBaseReserva) }
    var ultimaCita by remember { mutableStateOf<CitaBarberia?>(null) }
    var slotsOcupados by remember { mutableStateOf(emptySet<String>()) }
    var nombreActual by remember { mutableStateOf(nombre) }
    val ordenServiciosReserva = listOf(
        "Corte clásico",
        "Corte clásico semidegradado",
        "Corte degradado",
        "Corte degradado con diseño",
        "Perfilación de cejas",
        "Diseño en corte",
        "Perfilado de barba",
        "Ondulación"
    )

    val pantallaSecundariaActiva = mostrarPerfil || mostrarBeneficios ||
        mostrarCatalogo || mostrarMisCitas || mostrarDisenoReferencia
    val dialogoActivo = mostrarInicioReserva
    BackHandler(enabled = pantallaSecundariaActiva || (dialogoActivo && !reservando)) {
        when {
            mostrarPerfil -> mostrarPerfil = false
            mostrarBeneficios -> mostrarBeneficios = false
            mostrarCatalogo -> {
                mostrarCatalogo = false
            }
            mostrarMisCitas -> mostrarMisCitas = false
            mostrarDisenoReferencia -> mostrarDisenoReferencia = false
            mostrarInicioReserva -> {
                mostrarInicioReserva = false
                corteEscrito = ""
            }
            else -> Unit
        }
    }

    DisposableEffect(uid) {
        val listener = database.collection("citas")
            .whereEqualTo("clienteUid", uid)
            .addSnapshotListener { resultado, _ ->
                ultimaCita = resultado?.documents?.map { documento ->
                    CitaBarberia(
                        id = documento.id,
                        servicioNombre = documento.getString("servicioNombre").orEmpty(),
                        corteNombre = documento.getString("corteNombre").orEmpty(),
                        fecha = documento.getString("fecha").orEmpty(),
                        hora = documento.getString("hora").orEmpty(),
                        horaVisible = documento.getString("horaVisible").orEmpty(),
                        inicioMillis = documento.getTimestamp("inicio")?.toDate()?.time ?: 0L,
                        creadoEnMillis = documento.getTimestamp("creadoEn")?.toDate()?.time ?: 0L,
                        estado = documento.getString("estado") ?: "pendiente",
                        barberoNombre = documento.getString("barberoNombre").orEmpty()
                    )
                }?.filter { it.estado !in setOf("cancelada", "rechazada") }
                    ?.maxWithOrNull(compareBy<CitaBarberia> { it.creadoEnMillis }.thenBy { it.inicioMillis })
            }
        onDispose { listener.remove() }
    }

    DisposableEffect(barberoElegido?.uid) {
        val barberoUid = barberoElegido?.uid
        if (barberoUid == null) {
            slotsOcupados = emptySet()
            onDispose { }
        } else {
            val listener = database.collection("disponibilidad")
                .whereEqualTo("barberoUid", barberoUid)
                .addSnapshotListener { resultado, _ ->
                    slotsOcupados = resultado?.documents
                        ?.filter { it.getBoolean("activo") != false }
                        ?.map { it.id }
                        ?.toSet()
                        .orEmpty()
                }
            onDispose { listener.remove() }
        }
    }

    if (mostrarReservaConfirmada) {
        ReservaConfirmadaCliente(
            verCitas = { mostrarReservaConfirmada = false; mostrarMisCitas = true },
            irInicio = { mostrarReservaConfirmada = false }
        )
        return
    }

    if (mostrarPerfil) {
        ClientProfileScreen(uid, nombreActual, correo) { mostrarPerfil = false }
        return
    }
    if (mostrarBeneficios) {
        ClientLoyaltyScreen(uid = uid) { mostrarBeneficios = false }
        return
    }
    if (mostrarCatalogo) {
        HairCatalogScreen(
            volver = {
                mostrarCatalogo = false
            },
            onAgendar = { corte ->
                corteEscrito = if (corte.categoria == "Personalizado") "" else corte.nombre
                corteCatalogoElegido = corte.takeUnless { it.categoria == "Personalizado" }
                mostrarCatalogo = false
                mostrarDisenoReferencia = true
            }
        )
        return
    }
    if (mostrarMisCitas) {
        ClientAppointmentsScreen(uid = uid, volver = { mostrarMisCitas = false })
        return
    }
    if (mostrarDisenoReferencia) {
        ReferenceBookingFlow(
            uid = uid,
            clientName = nombreActual,
            clientEmail = correo,
            services = serviciosReserva,
            barbers = barberos,
            businessPhone = datosNegocio.telefono,
            onClose = { mostrarDisenoReferencia = false }
        )
        return
    }

    DisposableEffect(Unit) {
        val perfilListener = database.collection("usuarios").document(uid)
            .addSnapshotListener { documento, _ ->
                nombreActual = documento?.getString("nombre")?.takeIf { it.isNotBlank() } ?: nombre
            }
        onDispose { perfilListener.remove() }
    }

    DisposableEffect(Unit) {
        val barberosListener = database.collection("usuarios")
            .whereEqualTo("rol", "barbero")
            .whereEqualTo("activo", true)
            .addSnapshotListener { resultado, error ->
                if (error == null) {
                    errorListaBarberos = ""
                    barberosActivos = resultado?.documents?.map { documento ->
                        UsuarioBarberia(
                            uid = documento.id,
                            nombre = documento.getString("nombre") ?: "Barbero",
                            correo = documento.getString("correo").orEmpty(),
                            rol = "barbero",
                            activo = true
                        )
                    }.orEmpty()
                } else {
                    errorListaBarberos = "No se pudo cargar la lista de barberos."
                }
            }
        val duenosListener = database.collection("usuarios")
            .whereEqualTo("rol", "dueno")
            .addSnapshotListener { resultado, error ->
                if (error == null) {
                    errorListaDuenos = ""
                    duenos = resultado?.documents?.map { documento ->
                        UsuarioBarberia(
                            uid = documento.id,
                            nombre = documento.getString("nombre") ?: "Dueño",
                            correo = documento.getString("correo").orEmpty(),
                            rol = "dueno",
                            activo = true
                        )
                    }.orEmpty()
                } else {
                    errorListaDuenos = "No se pudo cargar al dueño."
                }
            }
        onDispose {
            barberosListener.remove()
            duenosListener.remove()
        }
    }

    DisposableEffect(Unit) {
        val serviciosListener = database.collection("servicios")
            .whereEqualTo("activo", true)
            .addSnapshotListener { resultado, _ ->
                val remotos = resultado?.documents?.map { documento ->
                    val nombreRemoto = documento.getString("nombre").orEmpty()
                    ServicioBarberia(
                        id = documento.id,
                        // Compatible con el servicio clásico que ya existía en el catálogo.
                        nombre = if (nombreRemoto.equals("CORTE CLASICO", ignoreCase = true)) {
                            "Corte clásico"
                        } else {
                            nombreRemoto
                        },
                        precio = documento.getDouble("precio") ?: 0.0,
                        duracionMinutos = documento.getLong("duracionMinutos") ?: 30L,
                        activo = documento.getBoolean("activo") ?: true
                    )
                }.orEmpty()
                    .filter { it.nombre in ordenServiciosReserva }
                    .sortedBy { ordenServiciosReserva.indexOf(it.nombre) }
                    .distinctBy { it.nombre }
                serviciosReserva = (remotos + serviciosBaseReserva)
                    .distinctBy { it.nombre }
                    .sortedBy { ordenServiciosReserva.indexOf(it.nombre) }
            }
        val listener = database.collection("configuracion").document("horarios")
            .addSnapshotListener { documento, _ ->
                horario = HorarioBarberia()
            }
        onDispose { serviciosListener.remove(); listener.remove() }
    }

    DisposableEffect(Unit) {
        val listener = database.collection("configuracion").document("negocio")
            .addSnapshotListener { documento, _ ->
                if (documento != null && documento.exists()) {
                    datosNegocio = DatosNegocio(
                        direccion = documento.getString("direccion").orEmpty(),
                        telefono = documento.getString("telefono").orEmpty(),
                        mensaje = documento.getString("mensaje") ?: "Tu estilo, nuestra pasión."
                    )
                }
            }
        onDispose { listener.remove() }
    }

    if (mostrarInicioReserva) {
        val meses = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio",
            "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
        )
        val partesFecha = fecha.split("/")
        val diaVisible = partesFecha.getOrNull(0)?.toIntOrNull() ?: 1
        val mesVisible = (partesFecha.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
        val anioVisible = partesFecha.getOrNull(2)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val fechaVisible = "$diaVisible de ${meses[mesVisible - 1]} de $anioVisible"
        val fechasRapidas = remember {
            (0..6).map { desplazamiento ->
                Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, desplazamiento) }
            }
        }
        val duracionActual = corteCatalogoElegido?.duracionMinutos ?: 60L
        val horariosDisponibles = remember(fecha, barberoElegido?.uid, duracionActual, slotsOcupados, horario) {
            val resultado = mutableListOf<String>()
            var cursor = minutos(horario.apertura)
            val cierre = minutos(horario.cierre)
            while (cursor + duracionActual <= cierre) {
                val hora24 = "%02d:%02d".format(cursor / 60, cursor % 60)
                val inicio = fechaHora(fecha, hora24)
                val libre = inicio != null && inicio.after(Date()) && barberoElegido?.let { barbero ->
                    construirSlots(barbero.uid, inicio, duracionActual).none { it in slotsOcupados }
                } == true
                if (libre) resultado += hora24
                cursor += 30
            }
            resultado
        }
        AlertDialog(
            onDismissRequest = {
                if (!reservando) {
                    mostrarInicioReserva = false
                    errorReserva = ""
                }
            },
            title = { Text("Agendar cita") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("1 Servicio", "2 Horario", "3 Confirmar").forEachIndexed { indice, paso ->
                            val activo = when (indice) {
                                0 -> corteEscrito.isNotBlank() && barberoElegido != null
                                1 -> hora.isNotBlank()
                                else -> false
                            }
                            Text(
                                paso,
                                color = if (activo) Color.Black else Color.LightGray,
                                modifier = Modifier
                                    .weight(1f)
                                    .background(if (activo) Color(0xFFD4AF37) else Color(0xFF252525), RoundedCornerShape(22.dp))
                                    .padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    OutlinedTextField(
                        value = corteEscrito,
                        onValueChange = {
                            corteEscrito = it.take(80)
                            if (it != corteCatalogoElegido?.nombre) corteCatalogoElegido = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Corte que deseas") },
                        placeholder = { Text("Ejemplo: Low Fade, Mullet u otro corte") },
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            mostrarInicioReserva = false
                            mostrarCatalogo = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF444444),
                            contentColor = Color.White
                        )
                    ) { Text("VER CATÁLOGO DE CORTES") }
                    Text("Elige tu barbero", fontWeight = FontWeight.Bold)
                    if (barberos.isEmpty()) {
                        Text(
                            (errorListaBarberos.ifBlank { errorListaDuenos })
                                .ifBlank { "No hay barberos disponibles en este momento." },
                            color = Color(0xFFFF6B6B)
                        )
                    } else {
                        barberos.forEach { barbero ->
                            Button(
                                onClick = { barberoElegido = barbero; errorReserva = "" },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (barberoElegido?.uid == barbero.uid)
                                        Color(0xFFD4AF37) else Color(0xFF444444),
                                    contentColor = if (barberoElegido?.uid == barbero.uid)
                                        Color.Black else Color.White
                                )
                            ) { Text(barbero.nombre) }
                        }
                    }
                    Text("Fecha de la cita", fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(fechasRapidas) { dia ->
                            val valor = "%02d/%02d/%04d".format(
                                dia.get(Calendar.DAY_OF_MONTH), dia.get(Calendar.MONTH) + 1, dia.get(Calendar.YEAR)
                            )
                            val seleccionado = fecha == valor
                            Button(
                                onClick = { fecha = valor; hora = ""; errorReserva = "" },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (seleccionado) Color(0xFFD4AF37) else Color(0xFF292929),
                                    contentColor = if (seleccionado) Color.Black else Color.White
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(dia.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale("es", "PE")).orEmpty().uppercase())
                                    Text("${dia.get(Calendar.DAY_OF_MONTH)}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    Text(meses[dia.get(Calendar.MONTH)].take(3).uppercase(), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            // El selector anterior se creaba con un contexto temporal y en algunos
                            // teléfonos cerraba la pantalla de reserva. Usamos el contexto activo
                            // de la actividad y normalizamos la fecha antes de abrirlo.
                            val calendarioInicial = Calendar.getInstance().apply {
                                set(Calendar.YEAR, anioVisible)
                                set(Calendar.MONTH, mesVisible - 1)
                                set(Calendar.DAY_OF_MONTH, 1)
                                set(Calendar.DAY_OF_MONTH, diaVisible.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
                            }
                            DatePickerDialog(
                                context,
                                { _, anio, mes, dia ->
                                    fecha = "%02d/%02d/%04d".format(dia, mes + 1, anio)
                                    hora = ""
                                    errorReserva = ""
                                },
                                calendarioInicial.get(Calendar.YEAR),
                                calendarioInicial.get(Calendar.MONTH),
                                calendarioInicial.get(Calendar.DAY_OF_MONTH)
                            ).apply {
                                datePicker.minDate = Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }.timeInMillis
                                datePicker.maxDate = Calendar.getInstance().apply {
                                    add(Calendar.YEAR, 1)
                                    set(Calendar.HOUR_OF_DAY, 23)
                                    set(Calendar.MINUTE, 59)
                                    set(Calendar.SECOND, 59)
                                    set(Calendar.MILLISECOND, 999)
                                }.timeInMillis
                            }.show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ELEGIR OTRA FECHA · ${fechaVisible.uppercase(Locale("es", "PE"))}")
                    }
                    Text("Horarios disponibles · ${fechaVisible.uppercase(Locale("es", "PE"))}", fontWeight = FontWeight.Bold)
                    if (barberoElegido == null) {
                        Text("Primero elige un barbero para ver sus horarios.", color = Color.Gray)
                    } else if (horariosDisponibles.isEmpty()) {
                        Text("No quedan horarios disponibles para esta fecha.", color = Color(0xFFFF8A80))
                    } else {
                        horariosDisponibles.chunked(3).forEach { fila ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                fila.forEach { hora24 ->
                                    val visible = convertirHora24A12(hora24)
                                    val seleccionado = convertirHora12A24(hora, periodoHora) == hora24
                                    Button(
                                        onClick = {
                                            hora = visible?.first.orEmpty()
                                            periodoHora = visible?.second ?: "AM"
                                            errorReserva = ""
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (seleccionado) Color(0xFFD4AF37) else Color(0xFF292929),
                                            contentColor = if (seleccionado) Color.Black else Color.White
                                        )
                                    ) { Text(visible?.let { "${it.first} ${it.second}" } ?: hora24, fontSize = 12.sp) }
                                }
                                repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    Text(
                        "Horario de atención: 8:00 AM a 10:00 PM",
                        color = Color.Gray
                    )
                    if (errorReserva.isNotBlank()) {
                        Text(errorReserva, color = Color(0xFFFF6B6B), fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !reservando, onClick = {
                    errorReserva = ""
                    val fechaTexto = fecha.trim()
                    val horaIngresada = hora.trim()
                    val horaConvertida = convertirHora12A24(horaIngresada, periodoHora)
                    val horaTexto = horaConvertida.orEmpty()
                    val inicioCita = fechaHora(fechaTexto, horaTexto)
                    val corteTexto = corteEscrito.trim()
                    val servicio = ServicioBarberia(
                        id = "",
                        nombre = corteTexto,
                        precio = corteCatalogoElegido?.precio ?: 0.0,
                        duracionMinutos = corteCatalogoElegido?.duracionMinutos ?: 60L,
                        activo = true
                    )
                    val duracion = servicio.duracionMinutos
                    val fueraDeHorario = !citaCabeEnHorario(
                        horaInicio = horaTexto,
                        duracionMinutos = duracion,
                        apertura = horario.apertura,
                        cierre = horario.cierre
                    )
                    if (corteTexto.isBlank()) {
                        errorReserva = "Escribe el nombre del corte o elígelo desde el catálogo."
                    } else if (barberoElegido == null) {
                        errorReserva = "Selecciona el barbero que deseas."
                    } else if (duracion !in 30L..105L || duracion % 15L != 0L) {
                        errorReserva = "Este servicio tiene una duración inválida. Solicita al dueño que la corrija."
                    } else if (horaConvertida == null || inicioCita == null || !horaValida(horaTexto)) {
                        errorReserva = "Escribe una fecha y una hora válidas. Por ejemplo: 18/10/2026 a las 2:00 PM."
                    } else if (!esHoraEnIntervalo15(horaTexto)) {
                        errorReserva = "Elige una hora en intervalos de 15 minutos, por ejemplo 2:00, 2:15, 2:30 o 2:45."
                    } else if (!inicioCita.after(Date())) {
                        errorReserva = "Elige una fecha y una hora posteriores al momento actual."
                    } else if (diaSemanaEnLima(inicioCita) !in horario.diasAbiertos) {
                        errorReserva = "La barbería no atiende ese día."
                    } else if (fueraDeHorario) {
                        errorReserva = "La cita debe comenzar y terminar entre ${horario.apertura} y ${horario.cierre}."
                    } else {
                        val finCita = Date(inicioCita.time + duracion * 60_000L)
                        val slots = construirSlots(barberoElegido!!.uid, inicioCita, duracion)
                        val citaRef = database.collection("citas").document()
                        val referenciasSlots = slots.map { database.collection("disponibilidad").document(it) }
                        val datosCita = mapOf(
                            "clienteUid" to uid,
                            "clienteNombre" to nombreActual,
                            "clienteCorreo" to correo,
                            "servicioId" to servicio.id,
                            "servicioNombre" to servicio.nombre,
                            "servicioPrecio" to servicio.precio,
                            "precioEstado" to "por_confirmar",
                            "duracionMinutos" to duracion,
                            "corteNombre" to corteTexto,
                            "fecha" to fechaTexto,
                            "hora" to horaTexto,
                            "horaVisible" to "$horaIngresada $periodoHora",
                            "inicio" to Timestamp(inicioCita),
                            "fin" to Timestamp(finCita),
                            "slotIds" to slots,
                            "estado" to "pendiente",
                            "barberoUid" to barberoElegido!!.uid,
                            "barberoNombre" to barberoElegido!!.nombre,
                            "barberoCorreo" to barberoElegido!!.correo,
                            "creadoEn" to FieldValue.serverTimestamp()
                        )
                        reservando = true
                        database.runTransaction { transaccion ->
                            val ocupados = referenciasSlots.map { referencia ->
                                referencia to transaccion.get(referencia)
                            }.filter { (_, documento) -> documento.exists() && documento.getBoolean("activo") != false }
                            check(ocupados.isEmpty()) { "HORARIO_OCUPADO" }
                            transaccion.set(citaRef, datosCita)
                            referenciasSlots.forEachIndexed { indice, referencia ->
                                transaccion.set(referencia, mapOf(
                                    "barberoUid" to barberoElegido!!.uid,
                                    "citaId" to citaRef.id,
                                    "reservadoPor" to uid,
                                    "inicioSlot" to Timestamp(Date(inicioCita.time + indice * 15L * 60_000L)),
                                    "activo" to true,
                                    "actualizadoEn" to FieldValue.serverTimestamp()
                                ))
                            }
                            citaRef.id
                        }.addOnSuccessListener {
                            mensaje = ""
                            hora = ""
                            periodoHora = "AM"
                            corteEscrito = ""
                            corteCatalogoElegido = null
                            barberoElegido = null
                            errorReserva = ""
                            reservando = false
                            mostrarInicioReserva = false
                            mostrarReservaConfirmada = true
                        }.addOnFailureListener { error ->
                            android.util.Log.e("ReservaCita", "Firebase rechazó la reserva", error)
                            reservando = false
                            errorReserva = if (error.message?.contains("HORARIO_OCUPADO") == true) {
                                "Ese barbero ya tiene una cita en ese horario. Elige otra hora."
                            } else if (error is com.google.firebase.firestore.FirebaseFirestoreException &&
                                error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED
                            ) {
                                "Firebase bloqueó la reserva por permisos. Estamos corrigiendo la regla de seguridad."
                            } else if (error is com.google.firebase.firestore.FirebaseFirestoreException &&
                                error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE
                            ) {
                                "No hay conexión con Firebase. Revisa Internet e inténtalo otra vez."
                            } else {
                                "No se pudo guardar la cita (${error.message ?: "error desconocido"})."
                            }
                        }
                    }
                }) { Text(if (reservando) "Reservando..." else "Reservar") }
            },
            dismissButton = {
                TextButton(enabled = !reservando, onClick = {
                    mostrarInicioReserva = false
                    errorReserva = ""
                }) { Text("Cancelar") }
            }
        )
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0D0D0D))) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(28.dp))
            Text("🐆 BARBERÍA PUMA", color = Color(0xFFD4AF37), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Hola, $nombreActual", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp))
            Text("¿Qué deseas hacer hoy?", color = Color.LightGray, fontSize = 17.sp, modifier = Modifier.padding(top = 5.dp))
            Text("Horario de atención: 8:00 AM a 10:00 PM", color = Color(0xFFD4AF37), modifier = Modifier.padding(top = 14.dp))
            ultimaCita?.let { cita ->
                Column(
                    Modifier.fillMaxWidth().padding(top = 16.dp)
                        .background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0xFFD4AF37).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .clickable { mostrarMisCitas = true }
                        .padding(16.dp)
                ) {
                    Text("TU ÚLTIMA CITA", color = Color(0xFFD4AF37), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = Color.LightGray, modifier = Modifier.padding(top = 3.dp))
                    if (cita.barberoNombre.isNotBlank()) Text(cita.barberoNombre, color = Color.LightGray, fontSize = 13.sp)
                }
            }
            Button(
                onClick = {
                    mostrarDisenoReferencia = true
                },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
            ) { Text("RESERVAR CITA", fontWeight = FontWeight.Bold) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(onClick = { mostrarMisCitas = true }, modifier = Modifier.weight(1f).background(Color(0xFF1A1A1A), RoundedCornerShape(14.dp))) {
                    Text("MIS CITAS", color = Color.White, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { mostrarBeneficios = true }, modifier = Modifier.weight(1f).background(Color(0xFF1A1A1A), RoundedCornerShape(14.dp))) {
                    Text("BENEFICIOS", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            if (mensaje.isNotBlank()) Text(mensaje, color = Color(0xFFD4AF37))
            TextButton(onClick = cerrarSesion, modifier = Modifier.fillMaxWidth()) {
                Text("Cerrar sesión", color = Color.Gray)
            }
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF151515)).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val mod = Modifier.weight(1f)
            NavegacionCliente("⌂", "Inicio", mod) { }
            NavegacionCliente("▣", "Citas", mod) { mostrarMisCitas = true }
            NavegacionCliente("✂", "Cortes", mod) { corteEscrito = ""; corteCatalogoElegido = null; mostrarCatalogo = true }
            NavegacionCliente("⚙", "Perfil", mod) { mostrarPerfil = true }
        }
    }
}

@Composable
private fun NavegacionCliente(icono: String, texto: String, modifier: Modifier, accion: () -> Unit) {
    TextButton(onClick = accion, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icono, color = Color(0xFFD4AF37), fontSize = 22.sp)
            Text(texto, color = Color.LightGray, fontSize = 9.sp)
        }
    }
}

@Composable
private fun ReservaConfirmadaCliente(verCitas: () -> Unit, irInicio: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("✓", color = Color(0xFF4FA77D), fontSize = 92.sp)
        Text("¡Reserva confirmada!", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text("Te avisaremos cuando el barbero confirme y te recordaremos antes de tu cita.", color = Color.LightGray, fontSize = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(vertical = 22.dp))
        Button(onClick = verCitas, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)) { Text("VER MIS CITAS", fontWeight = FontWeight.Bold) }
        TextButton(onClick = irInicio) { Text("Ir al inicio", color = Color.LightGray) }
    }
}

@Composable
private fun TarjetaCliente(
    icono: String,
    titulo: String,
    descripcion: String,
    modifier: Modifier = Modifier,
    alPulsar: () -> Unit
) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .aspectRatio(1f)
            .background(Color(0xFF1A1A1A), forma)
            .border(1.dp, Color(0xFFD4AF37).copy(alpha = 0.45f), forma)
            .clickable { alPulsar() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        Text(icono, fontSize = 36.sp)
        Column(Modifier.fillMaxWidth()) {
            Text(titulo, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(descripcion, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}


