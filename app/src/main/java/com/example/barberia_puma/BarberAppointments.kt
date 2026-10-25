package com.example.barberia_puma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun BarberAppointmentsScreen(
    barberoUid: String,
    barberoNombre: String,
    barberoCorreo: String,
    volver: () -> Unit
) {
    val database = remember { FirebaseFirestore.getInstance() }
    var todasLasCitas by remember { mutableStateOf(emptyList<CitaBarberia>()) }
    var cargando by remember { mutableStateOf(true) }
    var mensaje by remember { mutableStateOf("") }
    var reprogramando by remember { mutableStateOf<CitaBarberia?>(null) }
    var nuevaFecha by remember { mutableStateOf("") }
    var nuevaHora by remember { mutableStateOf("") }
    var nuevoPeriodo by remember { mutableStateOf("AM") }
    var filtro by remember { mutableStateOf("pendientes") }
    var mostrarAtencionSinCita by remember { mutableStateOf(false) }
    var clienteDirecto by remember { mutableStateOf("") }
    var telefonoDirecto by remember { mutableStateOf("") }
    var servicioDirecto by remember { mutableStateOf("") }
    var horario by remember { mutableStateOf(HorarioBarberia()) }
    var procesandoId by remember { mutableStateOf<String?>(null) }
    var registrandoDirecta by remember { mutableStateOf(false) }
    var atencionDirectaId by remember { mutableStateOf<String?>(null) }
    var errorDirecta by remember { mutableStateOf("") }
    var errorReprogramacion by remember { mutableStateOf("") }
    var citaPendienteRechazar by remember { mutableStateOf<CitaBarberia?>(null) }
    var citaPendienteFinalizar by remember { mutableStateOf<CitaBarberia?>(null) }

    citaPendienteRechazar?.let { cita ->
        AlertDialog(
            onDismissRequest = { if (procesandoId == null) citaPendienteRechazar = null },
            title = { Text("Rechazar cita") },
            text = { Text("¿Confirmas que deseas rechazar la cita de ${cita.clienteNombre}?") },
            confirmButton = {
                TextButton(enabled = procesandoId == null, onClick = {
                    citaPendienteRechazar = null
                    procesandoId = cita.id
                    cambiarEstadoCitaBarbero(database, cita, barberoUid, "pendiente", "rechazada", true) { exito, detalle ->
                        procesandoId = null
                        mensaje = detalle
                    }
                }) { Text("Sí, rechazar") }
            },
            dismissButton = {
                TextButton(enabled = procesandoId == null, onClick = { citaPendienteRechazar = null }) { Text("Volver") }
            }
        )
    }

    citaPendienteFinalizar?.let { cita ->
        AlertDialog(
            onDismissRequest = { if (procesandoId == null) citaPendienteFinalizar = null },
            title = { Text("Finalizar atención") },
            text = { Text("¿Confirmas que ya atendiste a ${cita.clienteNombre}?") },
            confirmButton = {
                TextButton(enabled = procesandoId == null, onClick = {
                    citaPendienteFinalizar = null
                    procesandoId = cita.id
                    cambiarEstadoCitaBarbero(database, cita, barberoUid, "confirmada", "atendida", false) { exito, detalle ->
                        procesandoId = null
                        mensaje = detalle
                    }
                }) { Text("Sí, finalizar") }
            },
            dismissButton = {
                TextButton(enabled = procesandoId == null, onClick = { citaPendienteFinalizar = null }) { Text("Volver") }
            }
        )
    }

    if (mostrarAtencionSinCita) {
        AlertDialog(
            onDismissRequest = { if (!registrandoDirecta) mostrarAtencionSinCita = false },
            title = { Text("Atención sin cita") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Registra un cliente que llegó directamente a la barbería.")
                    OutlinedTextField(clienteDirecto, { clienteDirecto = it }, label = { Text("Nombre del cliente") })
                    OutlinedTextField(
                        telefonoDirecto,
                        { telefonoDirecto = it.filter(Char::isDigit).take(12) },
                        label = { Text("Celular para historial y fidelidad") }
                    )
                    OutlinedTextField(servicioDirecto, { servicioDirecto = it }, label = { Text("Servicio realizado") })
                    if (errorDirecta.isNotBlank()) Text(errorDirecta, color = Color(0xFFFF6B6B))
                }
            },
            confirmButton = {
                TextButton(enabled = !registrandoDirecta, onClick = {
                    if (clienteDirecto.isBlank() || servicioDirecto.isBlank() || normalizarTelefono(telefonoDirecto).length < 7) {
                        errorDirecta = "Completa nombre, celular válido y servicio."
                    } else {
                        errorDirecta = ""
                        val ahora = Date()
                        val fin = Date(ahora.time + 30L * 60_000L)
                        val idSeguro = atencionDirectaId
                            ?: database.collection("citas").document().id.also { atencionDirectaId = it }
                        registrandoDirecta = true
                        database.collection("citas").document(idSeguro).set(
                            mapOf(
                                "clienteUid" to "",
                                "clienteNombre" to clienteDirecto.trim(),
                                "clienteCorreo" to "Atención directa",
                                "clienteTelefono" to normalizarTelefono(telefonoDirecto),
                                "fidelidadId" to fidelidadId("", telefonoDirecto),
                                "servicioNombre" to servicioDirecto.trim(),
                                "servicioId" to "",
                                "servicioPrecio" to 0.0,
                                "precioEstado" to "por_confirmar",
                                "duracionMinutos" to 30L,
                                "corteNombre" to "",
                                "fecha" to SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(ahora),
                                "hora" to SimpleDateFormat("HH:mm", Locale.getDefault()).format(ahora),
                                "horaVisible" to SimpleDateFormat("h:mm a", Locale.getDefault()).format(ahora),
                                "inicio" to Timestamp(ahora),
                                "fin" to Timestamp(fin),
                                "slotIds" to emptyList<String>(),
                                "estado" to "atendida",
                                "barberoUid" to barberoUid,
                                "barberoNombre" to barberoNombre,
                                "barberoCorreo" to barberoCorreo,
                                "creadoEn" to FieldValue.serverTimestamp()
                            )
                        ).addOnSuccessListener {
                            mensaje = "Atención registrada correctamente."
                            registrandoDirecta = false
                            atencionDirectaId = null
                            clienteDirecto = ""
                            telefonoDirecto = ""
                            servicioDirecto = ""
                            errorDirecta = ""
                            mostrarAtencionSinCita = false
                            filtro = "atendidas"
                        }.addOnFailureListener {
                            errorDirecta = "No se pudo registrar la atención. Revisa tu conexión."
                            registrandoDirecta = false
                        }
                    }
                }) { Text(if (registrandoDirecta) "Registrando…" else "Registrar") }
            },
            dismissButton = {
                TextButton(enabled = !registrandoDirecta, onClick = {
                    mostrarAtencionSinCita = false
                    atencionDirectaId = null
                    errorDirecta = ""
                }) { Text("Cancelar") }
            }
        )
    }

    if (reprogramando != null) {
        AlertDialog(
            onDismissRequest = { if (procesandoId == null) reprogramando = null },
            title = { Text("Reprogramar cita") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(nuevaFecha, { nuevaFecha = it }, label = { Text("Fecha (DD/MM/AAAA)") })
                    OutlinedTextField(
                        value = nuevaHora,
                        onValueChange = { valor -> nuevaHora = valor.filter { it.isDigit() || it == ':' }.take(5) },
                        label = { Text("Hora (ejemplo: 2:00)") }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("AM", "PM").forEach { opcion ->
                            Button(
                                onClick = { nuevoPeriodo = opcion },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (nuevoPeriodo == opcion) Color(0xFFD4AF37) else Color(0xFF444444),
                                    contentColor = if (nuevoPeriodo == opcion) Color.Black else Color.White
                                )
                            ) { Text(opcion, fontWeight = FontWeight.Bold) }
                        }
                    }
                    if (errorReprogramacion.isNotBlank()) Text(errorReprogramacion, color = Color(0xFFFF6B6B))
                }
            },
            confirmButton = {
                TextButton(enabled = procesandoId == null, onClick = {
                    val horaConvertida = convertirHora12A24(nuevaHora.trim(), nuevoPeriodo)
                    val horaInterna = horaConvertida.orEmpty()
                    val nuevoInicio = fechaHora(nuevaFecha, horaInterna)
                    val cita = reprogramando!!
                    val duracion = cita.duracionMinutos
                    val duracionValida = duracion in 30L..105L && duracion % 15L == 0L
                    val fueraHorario = duracionValida && !citaCabeEnHorario(
                        horaInicio = horaInterna,
                        duracionMinutos = duracion,
                        apertura = horario.apertura,
                        cierre = horario.cierre
                    )
                    if (!duracionValida) {
                        errorReprogramacion = "La duración de esta cita es inválida. Debe ser de 30 a 105 minutos, en intervalos de 15."
                    } else if (horaConvertida == null || nuevoInicio == null || !horaValida(horaInterna)) {
                        errorReprogramacion = "Escribe una fecha válida y una hora como 2:00; después elige AM o PM."
                    } else if (!esHoraEnIntervalo15(horaInterna)) {
                        errorReprogramacion = "Usa intervalos de 15 minutos, por ejemplo 2:00, 2:15, 2:30 o 2:45."
                    } else if (!nuevoInicio.after(Date())) {
                        errorReprogramacion = "La nueva fecha y hora deben ser futuras."
                    } else if (diaSemanaEnLima(nuevoInicio) !in horario.diasAbiertos) {
                        errorReprogramacion = "La barbería no atiende ese día."
                    } else if (fueraHorario) {
                        errorReprogramacion = "La cita debe comenzar y terminar entre ${horario.apertura} y ${horario.cierre}."
                    } else {
                        errorReprogramacion = ""
                        val citaRef = database.collection("citas").document(cita.id)
                        procesandoId = cita.id
                        database.runTransaction { transaccion ->
                            val citaActual = transaccion.get(citaRef)
                            check(citaActual.exists()) { "CITA_NO_EXISTE" }
                            check(citaActual.getString("estado") in listOf("pendiente", "confirmada")) { "CITA_CAMBIO" }
                            check(citaActual.getString("barberoUid") == barberoUid) { "OTRO_BARBERO" }
                            val duracionActual = citaActual.getLong("duracionMinutos") ?: duracion
                            check(duracionActual in 30L..105L && duracionActual % 15L == 0L) { "DURACION_INVALIDA" }
                            check(citaCabeEnHorario(horaInterna, duracionActual, horario.apertura, horario.cierre)) { "FUERA_HORARIO" }
                            val clienteUidActual = citaActual.getString("clienteUid").orEmpty()
                            check(clienteUidActual.isNotBlank()) { "CLIENTE_INVALIDO" }
                            val slotsActuales = (citaActual.get("slotIds") as? List<*>)
                                ?.mapNotNull { it as? String }
                                .orEmpty()
                            val nuevosSlots = construirSlots(barberoUid, nuevoInicio, duracionActual)
                            val todosLosSlots = (nuevosSlots + slotsActuales).distinct()
                            val referencias = todosLosSlots.associateWith { slotId ->
                                database.collection("disponibilidad").document(slotId)
                            }
                            val documentos = referencias.mapValues { (_, referencia) -> transaccion.get(referencia) }
                            val existeCruce = nuevosSlots.any { slotId ->
                                val documento = documentos.getValue(slotId)
                                documento.exists() && documento.getBoolean("activo") != false && documento.getString("citaId") != cita.id
                            }
                            check(!existeCruce) { "HORARIO_OCUPADO" }

                            slotsActuales.filter { it !in nuevosSlots }.forEach { slotId ->
                                val documento = documentos.getValue(slotId)
                                if (documento.exists() && documento.getString("citaId") == cita.id) {
                                    transaccion.set(
                                        referencias.getValue(slotId),
                                        mapOf("activo" to false, "actualizadoEn" to FieldValue.serverTimestamp()),
                                        SetOptions.merge()
                                    )
                                }
                            }
                            nuevosSlots.forEachIndexed { indice, slotId ->
                                transaccion.set(referencias.getValue(slotId), mapOf(
                                    "barberoUid" to barberoUid,
                                    "citaId" to cita.id,
                                    "reservadoPor" to clienteUidActual,
                                    "inicioSlot" to Timestamp(Date(nuevoInicio.time + indice * 15L * 60_000L)),
                                    "activo" to true,
                                    "actualizadoEn" to FieldValue.serverTimestamp()
                                ))
                            }
                            val fin = Date(nuevoInicio.time + duracionActual * 60_000L)
                            transaccion.update(citaRef, mapOf(
                                "estado" to "confirmada",
                                "fecha" to fechaEnLima(nuevoInicio),
                                "hora" to horaInterna,
                                "horaVisible" to horaParaMostrar("", horaInterna),
                                "inicio" to Timestamp(nuevoInicio),
                                "fin" to Timestamp(fin),
                                "duracionMinutos" to duracionActual,
                                "slotIds" to nuevosSlots,
                                "actualizadoEn" to FieldValue.serverTimestamp()
                            ))
                        }.addOnSuccessListener {
                            mensaje = "Cita reprogramada correctamente."
                            reprogramando = null
                            errorReprogramacion = ""
                            procesandoId = null
                        }.addOnFailureListener { error ->
                            procesandoId = null
                            errorReprogramacion = mensajeErrorReprogramarCita(error)
                        }
                    }
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(enabled = procesandoId == null, onClick = {
                reprogramando = null
                errorReprogramacion = ""
            }) { Text("Cancelar") } }
        )
    }

    DisposableEffect(Unit) {
        val listener = database.collection("citas")
            .whereEqualTo("barberoUid", barberoUid)
            .addSnapshotListener { resultado, error ->
                if (error != null) {
                    mensaje = "No se pudieron cargar las citas."
                    cargando = false
                    return@addSnapshotListener
                }
                todasLasCitas = resultado?.documents?.map { documento ->
                    CitaBarberia(
                        id = documento.id,
                        clienteUid = documento.getString("clienteUid").orEmpty(),
                        clienteNombre = documento.getString("clienteNombre").orEmpty(),
                        clienteCorreo = documento.getString("clienteCorreo").orEmpty(),
                        servicioNombre = documento.getString("servicioNombre").orEmpty(),
                        corteNombre = documento.getString("corteNombre").orEmpty(),
                        fecha = documento.getString("fecha").orEmpty(),
                        hora = documento.getString("hora").orEmpty(),
                        horaVisible = documento.getString("horaVisible").orEmpty(),
                        creadoEnMillis = documento.getTimestamp("creadoEn")?.toDate()?.time ?: 0L,
                        inicioMillis = documento.getTimestamp("inicio")?.toDate()?.time ?: 0L,
                        duracionMinutos = documento.getLong("duracionMinutos") ?: 30L,
                        slotIds = (documento.get("slotIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                        estado = documento.getString("estado") ?: "pendiente"
                        ,barberoUid = documento.getString("barberoUid").orEmpty()
                        ,barberoNombre = documento.getString("barberoNombre").orEmpty()
                        ,barberoCorreo = documento.getString("barberoCorreo").orEmpty()
                    )
                }?.sortedWith(compareBy<CitaBarberia> { if (it.inicioMillis > 0L) 0 else 1 }.thenBy { it.inicioMillis }).orEmpty()
                cargando = false
                mensaje = ""
            }
        onDispose { listener.remove() }
    }

    DisposableEffect(Unit) {
        val listener = database.collection("configuracion").document("horarios")
            .addSnapshotListener { documento, _ ->
                horario = HorarioBarberia()
            }
        onDispose { listener.remove() }
    }

    fun aceptarCita(cita: CitaBarberia) {
        if (procesandoId != null) return

        mensaje = ""
        procesandoId = cita.id
        val citaRef = database.collection("citas").document(cita.id)

        database.runTransaction { transaccion ->
            val citaActual = transaccion.get(citaRef)
            check(citaActual.exists()) { "CITA_NO_EXISTE" }
            check(citaActual.getString("estado") == "pendiente") { "CITA_CAMBIO" }

            val barberoAsignado = citaActual.getString("barberoUid").orEmpty()
            check(barberoAsignado.isBlank() || barberoAsignado == barberoUid) { "OTRO_BARBERO" }

            val clienteUid = citaActual.getString("clienteUid").orEmpty()
            check(clienteUid.isNotBlank()) { "CLIENTE_INVALIDO" }

            val duracion = citaActual.getLong("duracionMinutos") ?: cita.duracionMinutos
            check(duracion in 30L..105L && duracion % 15L == 0L) { "DURACION_INVALIDA" }

            val fechaGuardada = citaActual.getString("fecha").orEmpty().trim()
            val horaGuardada = citaActual.getString("hora").orEmpty().trim()
            val inicioTexto = fechaHora(fechaGuardada, horaGuardada)
            val inicioTimestamp = citaActual.getTimestamp("inicio")?.toDate()
            if (inicioTexto != null && inicioTimestamp != null) {
                check(kotlin.math.abs(inicioTexto.time - inicioTimestamp.time) < 60_000L) { "FECHA_INCONSISTENTE" }
            }
            val inicio = inicioTexto ?: inicioTimestamp
            check(inicio != null) { "FECHA_INVALIDA" }

            val fechaInterna = fechaEnLima(inicio)
            val horaInterna = horaEnLima(inicio)
            check(esHoraEnIntervalo15(horaInterna) && inicio.time % 60_000L == 0L) { "INTERVALO_INVALIDO" }
            check(inicio.after(Date())) { "FECHA_PASADA" }
            check(diaSemanaEnLima(inicio) in horario.diasAbiertos) { "DIA_CERRADO" }
            check(
                citaCabeEnHorario(
                    horaInicio = horaInterna,
                    duracionMinutos = duracion,
                    apertura = horario.apertura,
                    cierre = horario.cierre
                )
            ) { "FUERA_HORARIO" }

            val fin = Date(inicio.time + duracion * 60_000L)
            val slotsEsperados = construirSlots(barberoUid, inicio, duracion)
            check(slotsEsperados.size == (duracion / 15L).toInt()) { "SLOTS_INVALIDOS" }
            val slotsAnteriores = (citaActual.get("slotIds") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val todosLosSlots = (slotsEsperados + slotsAnteriores).distinct()
            val referencias = todosLosSlots.associateWith { slotId ->
                database.collection("disponibilidad").document(slotId)
            }
            val documentos = referencias.mapValues { (_, referencia) -> transaccion.get(referencia) }

            val existeCruce = slotsEsperados.any { slotId ->
                val documento = documentos.getValue(slotId)
                documento.exists() &&
                    documento.getBoolean("activo") != false &&
                    documento.getString("citaId") != cita.id
            }
            check(!existeCruce) { "HORARIO_OCUPADO" }

            slotsAnteriores.filter { it !in slotsEsperados }.forEach { slotId ->
                val documento = documentos[slotId]
                if (documento != null && documento.exists() && documento.getString("citaId") == cita.id) {
                    transaccion.set(
                        referencias.getValue(slotId),
                        mapOf(
                            "activo" to false,
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                }
            }
            slotsEsperados.forEachIndexed { indice, slotId ->
                transaccion.set(
                    referencias.getValue(slotId),
                    mapOf(
                        "barberoUid" to barberoUid,
                        "citaId" to cita.id,
                        "reservadoPor" to clienteUid,
                        "inicioSlot" to Timestamp(Date(inicio.time + indice * 15L * 60_000L)),
                        "activo" to true,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                )
            }
            transaccion.update(
                citaRef,
                mapOf(
                    "estado" to "confirmada",
                    "barberoUid" to barberoUid,
                    "barberoNombre" to barberoNombre,
                    "barberoCorreo" to barberoCorreo,
                    "fecha" to fechaInterna,
                    "hora" to horaInterna,
                    "horaVisible" to horaParaMostrar("", horaInterna),
                    "inicio" to Timestamp(inicio),
                    "fin" to Timestamp(fin),
                    "duracionMinutos" to duracion,
                    "slotIds" to slotsEsperados,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                )
            )
        }.addOnSuccessListener {
            procesandoId = null
            mensaje = "Cita aceptada y horario reservado correctamente."
        }.addOnFailureListener { error ->
            procesandoId = null
            mensaje = mensajeErrorAceptarCita(error)
        }
    }

    fun abrirReprogramacion(cita: CitaBarberia) {
        val horaConvertida = convertirHora24A12(cita.hora)
        nuevaFecha = cita.fecha
        nuevaHora = horaConvertida?.first.orEmpty()
        nuevoPeriodo = horaConvertida?.second ?: "AM"
        errorReprogramacion = ""
        reprogramando = cita
    }

    val citas = when (filtro) {
        "pendientes" -> todasLasCitas.filter {
            it.estado == "pendiente" && (it.barberoUid.isBlank() || it.barberoUid == barberoUid)
        }
        "confirmadas" -> todasLasCitas.filter {
            it.barberoUid == barberoUid && it.estado == "confirmada"
        }
        else -> todasLasCitas.filter {
            it.barberoUid == barberoUid && it.estado == "atendida"
        }
    }
    val mensajeVacio = when (filtro) {
        "pendientes" -> "No hay solicitudes pendientes."
        "confirmadas" -> "No hay citas confirmadas."
        else -> "No hay citas atendidas."
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0D0D0D)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver al panel", color = Color(0xFFD4AF37)) }
            Text("Mis citas", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Gestiona solicitudes, agenda e historial.", color = Color.LightGray)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BotonFiltroCitas("Pendientes", "pendientes", filtro, Modifier.weight(1f)) { filtro = it }
                BotonFiltroCitas("Confirmadas", "confirmadas", filtro, Modifier.weight(1f)) { filtro = it }
                BotonFiltroCitas("Atendidas", "atendidas", filtro, Modifier.weight(1f)) { filtro = it }
            }
            Button(
                onClick = {
                    atencionDirectaId = database.collection("citas").document().id
                    mostrarAtencionSinCita = true
                },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A2A), contentColor = Color(0xFFD4AF37))
            ) { Text("+ ATENCIÓN SIN CITA") }
        }
        if (cargando) {
            item {
                Column(Modifier.fillMaxWidth().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFFD4AF37))
                }
            }
        } else if (citas.isEmpty()) {
            item {
                Text(
                    mensajeVacio,
                    color = Color.LightGray,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            items(citas, key = { it.id }) { cita ->
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp)).padding(18.dp)
                ) {
                    Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (cita.corteNombre.isNotBlank()) Text("Corte: ${nombreCorteParaMostrar(cita.corteNombre)}", color = Color.White)
                    Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = Color(0xFFD4AF37))
                    if (cita.creadoEnMillis > 0L) Text("Reservada el ${fechaHoraVisibleEnLima(cita.creadoEnMillis)}", color = Color.LightGray)
                    Text(cita.clienteNombre, color = Color.White, modifier = Modifier.padding(top = 6.dp))
                    Text(cita.clienteCorreo, color = Color.LightGray)
                    Text("Estado: ${cita.estado}", color = Color.LightGray, modifier = Modifier.padding(top = 8.dp))

                    if (cita.estado == "pendiente") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = procesandoId == null,
                                onClick = { aceptarCita(cita) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                            ) { Text("ACEPTAR") }
                            Button(
                                enabled = procesandoId == null,
                                onClick = { citaPendienteRechazar = cita },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF444444))
                            ) { Text("RECHAZAR") }
                        }
                        TextButton(
                            enabled = procesandoId == null,
                            onClick = { abrirReprogramacion(cita) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("REPROGRAMAR Y ACEPTAR", color = Color(0xFFD4AF37)) }
                    } else if (cita.estado == "confirmada") {
                        Button(
                            enabled = procesandoId == null,
                            onClick = { citaPendienteFinalizar = cita },
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color.Black)
                        ) { Text("FINALIZAR ATENCIÓN") }
                        TextButton(
                            enabled = procesandoId == null,
                            onClick = { abrirReprogramacion(cita) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("REPROGRAMAR", color = Color(0xFFD4AF37)) }
                    }
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = Color(0xFFFF8A80)) }
    }
}

@Composable
private fun BotonFiltroCitas(
    texto: String,
    valor: String,
    seleccionado: String,
    modifier: Modifier,
    alSeleccionar: (String) -> Unit
) {
    Button(
        onClick = { alSeleccionar(valor) },
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (seleccionado == valor) Color(0xFFD4AF37) else Color(0xFF2A2A2A),
            contentColor = if (seleccionado == valor) Color.Black else Color.White
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Text(texto, fontSize = 11.sp, maxLines = 1)
    }
}

private fun mensajeErrorAceptarCita(error: Exception): String {
    val detalle = error.message.orEmpty()
    return when {
        "CITA_NO_EXISTE" in detalle -> "La cita ya no existe. Actualiza la lista."
        "CITA_CAMBIO" in detalle -> "La cita ya fue respondida o cambió de estado."
        "OTRO_BARBERO" in detalle -> "La cita fue asignada a otro barbero."
        "CLIENTE_INVALIDO" in detalle -> "La cita no tiene un cliente válido."
        "DURACION_INVALIDA" in detalle -> "La duración de la cita no es válida."
        "FECHA_INCONSISTENTE" in detalle || "FECHA_INVALIDA" in detalle ->
            "La fecha u hora de la cita no es válida. Reprográmala antes de aceptarla."
        "INTERVALO_INVALIDO" in detalle -> "La hora debe usar intervalos de 15 minutos."
        "FECHA_PASADA" in detalle -> "La fecha y hora de esta cita ya pasaron."
        "DIA_CERRADO" in detalle -> "La barbería no atiende el día de esta cita."
        "FUERA_HORARIO" in detalle -> "La cita está fuera del horario de atención."
        "HORARIO_OCUPADO" in detalle -> "Ese horario ya está ocupado. Reprograma la cita."
        else -> "No se pudo aceptar la cita. Revisa tu conexión e inténtalo nuevamente."
    }
}

private fun mensajeErrorReprogramarCita(error: Exception): String {
    val detalle = error.message.orEmpty()
    return when {
        "HORARIO_OCUPADO" in detalle -> "Ese horario ya está ocupado."
        "CITA_NO_EXISTE" in detalle || "CITA_CAMBIO" in detalle ->
            "La cita cambió. Cierra esta ventana y vuelve a intentarlo."
        "OTRO_BARBERO" in detalle -> "La cita ya no está asignada a tu cuenta."
        "CLIENTE_INVALIDO" in detalle -> "La cita no tiene un cliente válido."
        "DURACION_INVALIDA" in detalle -> "La duración de la cita no es válida."
        "FUERA_HORARIO" in detalle -> "La cita debe quedar dentro del horario de atención."
        else -> "No se pudo reprogramar la cita. Revisa tu conexión."
    }
}

private fun cambiarEstadoCitaBarbero(
    database: FirebaseFirestore,
    cita: CitaBarberia,
    barberoUid: String,
    estadoEsperado: String,
    nuevoEstado: String,
    liberarSlots: Boolean,
    resultado: (Boolean, String) -> Unit
) {
    val citaRef = database.collection("citas").document(cita.id)
    database.runTransaction { transaccion ->
        val actual = transaccion.get(citaRef)
        check(actual.exists()) { "CITA_NO_EXISTE" }
        check(actual.getString("estado") == estadoEsperado) { "CITA_CAMBIO" }
        check(actual.getString("barberoUid") == barberoUid) { "OTRO_BARBERO" }
        val slots = if (liberarSlots) {
            (actual.get("slotIds") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        } else {
            emptyList()
        }
        val referencias = slots.associateWith { database.collection("disponibilidad").document(it) }
        val documentos = referencias.mapValues { (_, referencia) -> transaccion.get(referencia) }
        check(documentos.values.none { it.exists() && it.getString("citaId") != cita.id }) { "SLOT_INVALIDO" }

        transaccion.update(
            citaRef,
            mapOf("estado" to nuevoEstado, "actualizadoEn" to FieldValue.serverTimestamp())
        )
        documentos.forEach { (slotId, documento) ->
            if (documento.exists() && documento.getBoolean("activo") != false) {
                transaccion.set(
                    referencias.getValue(slotId),
                    mapOf("activo" to false, "actualizadoEn" to FieldValue.serverTimestamp()),
                    SetOptions.merge()
                )
            }
        }
    }.addOnSuccessListener {
        resultado(
            true,
            if (nuevoEstado == "rechazada") "Cita rechazada." else "Atención finalizada. Ya puedes registrar el cobro."
        )
    }.addOnFailureListener { error ->
        val detalle = error.message.orEmpty()
        resultado(
            false,
            when {
                "CITA_NO_EXISTE" in detalle || "CITA_CAMBIO" in detalle ->
                    "La cita cambió. Actualiza la lista e inténtalo nuevamente."
                "OTRO_BARBERO" in detalle -> "La cita ya no está asignada a tu cuenta."
                else -> if (nuevoEstado == "rechazada") {
                    "No se pudo rechazar la cita. Revisa tu conexión."
                } else {
                    "No se pudo finalizar la atención. Revisa tu conexión."
                }
            }
        )
    }
}

