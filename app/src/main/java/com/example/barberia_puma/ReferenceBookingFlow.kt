package com.example.barberia_puma

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val RefBlack get() = PumaPalette.Background
private val RefCard get() = PumaPalette.Surface
private val RefGold get() = PumaPalette.Primary
private val RefMuted get() = PumaPalette.Muted
private fun refDurationToShow(service: ServicioBarberia): Long = service.duracionMinutos

@Composable
fun ReferenceBookingFlow(uid: String, clientName: String, clientEmail: String, services: List<ServicioBarberia>, barbers: List<UsuarioBarberia>, businessPhone: String, onClose: () -> Unit) {
    var step by remember { mutableStateOf(1) }
    var selectedServices by remember { mutableStateOf(emptyList<ServicioBarberia>()) }
    var barber by remember { mutableStateOf<UsuarioBarberia?>(null) }
    var day by remember { mutableStateOf<Date?>(null) }
    var hour by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var completed by remember { mutableStateOf(false) }
    val database = remember { FirebaseFirestore.getInstance() }
    var schedule by remember { mutableStateOf(HorarioBarberia()) }
    var scheduleReady by remember { mutableStateOf(false) }
    DisposableEffect(database) {
        val listener = database.collection("configuracion").document("horarios")
            .addSnapshotListener { doc, failure ->
                scheduleReady = failure == null && doc != null
                if (doc != null) schedule = horarioDesdeDatos(doc.data)
                if (failure != null) error = "No se pudo consultar el horario de atención."
            }
        onDispose { listener.remove() }
    }
    var occupied by remember(barber?.uid) { mutableStateOf(emptySet<String>()) }
    var availabilityReady by remember(barber?.uid) { mutableStateOf(false) }
    DisposableEffect(barber?.uid) {
        val id = barber?.uid
        val listener = id?.let {
            database.collection("disponibilidad").whereEqualTo("barberoUid", it)
                .addSnapshotListener { result, failure ->
                    availabilityReady = failure == null && result != null
                    occupied = result?.documents?.filter { it.getBoolean("activo") != false }
                        ?.map { it.id }?.toSet().orEmpty()
                    if (failure != null) error = "No se pudo consultar la disponibilidad. Vuelve a intentarlo."
                }
        }
        onDispose { listener?.remove() }
    }
    val duration = selectedServices.sumOf { it.duracionMinutos }.coerceAtLeast(15L)
    LaunchedEffect(occupied, duration, day, barber?.uid, schedule) {
        val start = day?.let { d -> hour?.let { fechaHora(fechaEnLima(d), it) } }
        if (!saving && !completed && start != null && (construirSlots(barber!!.uid, start, duration).any { it in occupied } || diaSemanaEnLima(start) !in schedule.diasAbiertos || !citaCabeEnHorario(hour.orEmpty(), duration, schedule.apertura, schedule.cierre))) hour = null
    }
    val context = LocalContext.current
    BackHandler {
        if (!saving) {
            if (completed || step == 1) onClose()
            else {
                error = ""
                step--
            }
        }
    }
    if (completed) {
        RefConfirmation(selectedServices, barber!!, day!!, hour!!, businessPhone, onWhatsApp = {
            val text = "Hola, envié una solicitud de cita en Barbería Puma: ${selectedServices.joinToString { it.nombre }}, ${barber!!.nombre}, ${refDate(day!!)} a las ${horaParaMostrar("", hour!!)}."
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${businessPhone.filter(Char::isDigit)}?text=${Uri.encode(text)}")))
        }, onClose)
        return
    }
    Column(Modifier.fillMaxSize().background(RefBlack)) {
        RefHeader(step) { if (!saving) onClose() }
        Box(Modifier.weight(1f)) {
            when (step) {
                1 -> RefService(services, selectedServices) { item ->
                    selectedServices = if (item in selectedServices) selectedServices - item else selectedServices + item
                }
                2 -> RefBarbers(barbers, barber) {
                    if (barber?.uid != it.uid) hour = null
                    barber = it
                }
                3 -> RefDateTime(day, hour, barber?.uid.orEmpty(), duration, occupied, availabilityReady && scheduleReady, schedule, { day = it; hour = null }, { hour = it })
                else -> {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Revisa tu solicitud", color = PumaPalette.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        RefSummaryRow("Servicios", selectedServices.joinToString { it.nombre })
                        RefSummaryRow("Barbero", barber?.nombre.orEmpty())
                        RefSummaryRow("Fecha", day?.let(::refDate).orEmpty())
                        RefSummaryRow("Hora", hour?.let { horaParaMostrar("", it) } ?: "Elige otro horario")
                        RefSummaryRow("Duración", "$duration min")
                        RefSummaryRow("Total", "S/ " + String.format(Locale("es", "PE"), "%.2f", selectedServices.sumOf { it.precio }), PumaPalette.Accent)
                        Text("Tu cita quedará pendiente hasta que el barbero la acepte.", color = RefMuted)
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = PumaPalette.Error, modifier = Modifier.padding(horizontal = 24.dp))
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (step > 1) Button(onClick = { error = ""; step-- }, enabled = !saving, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = RefMuted)) { Text("‹  REGRESAR", fontWeight = FontWeight.Bold) } else Spacer(Modifier.weight(1f))
            Button(onClick = {
                error = ""
                when (step) {
                    1 -> if (selectedServices.isEmpty()) error = "Selecciona al menos un servicio." else if (selectedServices.sumOf { it.duracionMinutos } > 105L) error = "La reserva admite hasta 105 minutos. Divide los servicios en dos citas." else step = 2
                    2 -> if (barber == null) error = "Selecciona un barbero." else step = 3
                    3 -> if (!availabilityReady || !scheduleReady) {
                        error = "Espera a que se cargue la disponibilidad."
                    } else if (day == null || hour == null) {
                        error = "Elige fecha y horario."
                    } else step = 4
                    else -> if (!availabilityReady || !scheduleReady) error = "Espera a que se cargue la disponibilidad." else if (day == null || hour == null) error = "Elige fecha y horario." else {
                        saving = true
                        refSaveBooking(database, uid, clientName, clientEmail, selectedServices, barber!!, day!!, hour!!,
                            { citaId ->
                                programarRevisionDeCita(context, uid, citaId)
                                saving = false
                                completed = true
                            }, { saving = false; error = it })
                    }
                }
            }, enabled = !saving, modifier = Modifier.weight(1f).height(58.dp), shape = RoundedCornerShape(17.dp), colors = ButtonDefaults.buttonColors(containerColor = RefGold, contentColor = PumaPalette.OnPrimary)) { Text(if (saving) "ENVIANDO..." else if (step == 4) "ENVIAR SOLICITUD" else "CONTINUAR", fontWeight = FontWeight.Black) }
        }
    }
}

@Composable private fun RefHeader(step: Int, close: () -> Unit) {
    val labels = listOf("SERVICIO", "BARBERO", "FECHA", "RESUMEN")
    Column(Modifier.fillMaxWidth().background(PumaPalette.Background, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).border(1.dp, PumaPalette.SurfaceAlt, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).padding(24.dp)) {
        Box(Modifier.width(46.dp).height(5.dp).background(PumaPalette.Border, RoundedCornerShape(4.dp)).align(Alignment.CenterHorizontally))
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("RESERVA", color = PumaPalette.Text, fontSize = 27.sp, fontWeight = FontWeight.Black); Text("PASO $step DE 4 — ${labels[step - 1]}", color = PumaPalette.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp) }; Text("×", color = RefMuted, fontSize = 34.sp, modifier = Modifier.clickable { close() }) }
        Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically) { listOf("✂", "♙", "▣", "☎").forEachIndexed { i, icon -> Box(Modifier.size(54.dp).background(if (i + 1 == step) RefGold else RefCard, RoundedCornerShape(16.dp)).border(1.dp, if (i + 1 == step) RefGold else PumaPalette.SurfaceAlt, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Text(icon, color = if (i + 1 == step) PumaPalette.OnPrimary else RefMuted, fontSize = 23.sp) }; if (i < 3) Box(Modifier.weight(1f).height(1.dp).background(if (i < step - 1) RefGold else Color(0xFF2C251B))) } }
    }
}

@Composable internal fun RefService(services: List<ServicioBarberia>, selected: List<ServicioBarberia>, choose: (ServicioBarberia) -> Unit) {
    val visibles = serviciosParaReserva(services)
    LazyColumn(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Selecciona tus\nservicios", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Black); Text("Puedes elegir un corte y agregar servicios extra.", color = RefMuted, fontSize = 17.sp, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)); Row(Modifier.fillMaxWidth().background(PumaPalette.PrimaryContainer, RoundedCornerShape(18.dp)).padding(17.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(43.dp).background(RefGold, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("✂", fontSize = 22.sp) }; Text("CORTES Y ADICIONALES", color = PumaPalette.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 13.dp)) } }
        if (visibles.isEmpty()) item { Text("Los servicios se están preparando. Vuelve a abrir la reserva en unos segundos.", color = RefMuted, modifier = Modifier.padding(20.dp)) }
        items(visibles) { item -> val chosen = item in selected; Row(Modifier.fillMaxWidth().background(if (chosen) PumaPalette.PrimaryContainer else RefCard, RoundedCornerShape(2.dp)).border(1.dp, if (chosen) RefGold else PumaPalette.SurfaceAlt, RoundedCornerShape(2.dp)).clickable { choose(item) }.padding(17.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(30.dp).border(2.dp, if (chosen) RefGold else PumaPalette.Border, CircleShape), contentAlignment = Alignment.Center) { if (chosen) Box(Modifier.size(14.dp).background(RefGold, CircleShape)) }; Column(Modifier.weight(1f).padding(start = 16.dp)) { Text(item.nombre, color = PumaPalette.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }; Column(horizontalAlignment = Alignment.End) { Text("S/${"%.0f".format(item.precio)}", color = PumaPalette.Accent, fontSize = 23.sp, fontWeight = FontWeight.Black); Text("◷ ${refDurationToShow(item)} MIN", color = RefMuted, fontSize = 11.sp) } } }
        if (selected.isNotEmpty()) item { Text("${selected.size} servicio(s) · Total S/${"%.0f".format(selected.sumOf { it.precio })}", color = PumaPalette.Accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable private fun RefBarbers(barbers: List<UsuarioBarberia>, selected: UsuarioBarberia?, choose: (UsuarioBarberia) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Elige tu barbero", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Black); Text("Estos atienden en Barbería Puma.", color = RefMuted, fontSize = 17.sp, modifier = Modifier.padding(top = 8.dp)) }
        items(barbers.chunked(2)) { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) { row.forEach { barber -> val chosen = barber.uid == selected?.uid; Column(Modifier.weight(1f).height(188.dp).background(RefCard, RoundedCornerShape(20.dp)).border(1.dp, if (chosen) RefGold else PumaPalette.SurfaceAlt, RoundedCornerShape(20.dp)).clickable { choose(barber) }.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(70.dp).background(if (chosen) RefGold else PumaPalette.SurfaceAlt, CircleShape), contentAlignment = Alignment.Center) { Text("✂", color = if (chosen) PumaPalette.OnPrimary else RefGold, fontSize = 30.sp) }; Text(barber.nombre, color = PumaPalette.Text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp)); Text("PROFESSIONAL\nBARBER", color = PumaPalette.Accent, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 7.dp)) } }; if (row.size == 1) Spacer(Modifier.weight(1f)) } }
    }
}

@Composable private fun RefDateTime(date: Date?, time: String?, barberId: String, duration: Long, occupied: Set<String>, ready: Boolean, schedule: HorarioBarberia, chooseDate: (Date) -> Unit, chooseTime: (String) -> Unit) {
    val days = remember { (0..13).map { Calendar.getInstance(TimeZone.getTimeZone("America/Lima")).apply { add(Calendar.DAY_OF_YEAR, it); set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0) }.time } }
    fun minutes(value: String): Int = value.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
    val first = ((minutes(schedule.apertura) + 14) / 15) * 15
    val hours = (first until minutes(schedule.cierre) step 15).map { minutes ->
        "%02d:%02d".format(minutes / 60, minutes % 60)
    }
    val availableHours = if (date == null) {
        hours
    } else {
        hours.filter { candidate ->
            ready && diaSemanaEnLima(date) in schedule.diasAbiertos && citaCabeEnHorario(candidate, duration, schedule.apertura, schedule.cierre) &&
                fechaHora(fechaEnLima(date), candidate)?.let { start ->
                    start.after(Date()) && construirSlots(barberId, start, duration).none { it in occupied }
                } == true
        }
    }
    var otraFecha by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Elige fecha y hora", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Black); Text("Horario de atención: ${horaParaMostrar("", schedule.apertura)} a ${horaParaMostrar("", schedule.cierre)}", color = RefMuted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp)); Text("▣  FECHA", color = PumaPalette.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 22.dp)) }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { days.forEach { item -> val selected = item == date; Column(Modifier.width(60.dp).background(if (selected) RefGold else RefCard, RoundedCornerShape(14.dp)).clickable { chooseDate(item) }.padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(SimpleDateFormat("EEE", Locale("es", "PE")).format(item).uppercase(), color = if (selected) PumaPalette.OnPrimary else RefMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(SimpleDateFormat("dd", Locale.US).format(item), color = if (selected) PumaPalette.OnPrimary else PumaPalette.Text, fontSize = 22.sp, fontWeight = FontWeight.Black); Text(SimpleDateFormat("MMM", Locale("es", "PE")).format(item).uppercase(), color = if (selected) PumaPalette.OnPrimary else RefMuted, fontSize = 9.sp) } } } }
        item {
            OutlinedTextField(
                value = otraFecha,
                onValueChange = { valor ->
                    otraFecha = valor.filter { it.isDigit() || it == '/' }.take(10)
                    if (otraFecha.length == 10) {
                        fechaHora(otraFecha, "12:00")?.takeIf { it.after(Date()) }?.let { chooseDate(it) }
                    }
                },
                label = { Text("Otra fecha (DD/MM/AAAA)", color = RefMuted) },
                supportingText = { Text("Si no ves tu fecha arriba, escríbela aquí.", color = RefMuted) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        item { Text("◷  HORA", color = PumaPalette.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 10.dp)); if (date == null) { Text("Primero elige una fecha.", color = RefMuted, modifier = Modifier.padding(top = 12.dp)) } else if (!ready) { Text("Consultando disponibilidad…", color = RefMuted) } else if (availableHours.isEmpty()) { Text("Ya no hay horarios disponibles para esta fecha.", color = RefMuted, modifier = Modifier.padding(top = 12.dp)) } else { FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { availableHours.forEach { item -> val selected = item == time; Box(Modifier.width(96.dp).background(if (selected) RefGold else RefCard, RoundedCornerShape(14.dp)).border(1.dp, if (selected) RefGold else PumaPalette.SurfaceAlt, RoundedCornerShape(14.dp)).clickable { chooseTime(item) }.padding(vertical = 15.dp), contentAlignment = Alignment.Center) { Text(horaParaMostrar("", item), color = if (selected) PumaPalette.OnPrimary else PumaPalette.Text, fontWeight = FontWeight.Bold) } } } } }
    }
}

private fun refDate(date: Date) = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "PE")).apply { timeZone = TimeZone.getTimeZone("America/Lima") }.format(date)
private fun refSaveBooking(db: FirebaseFirestore, uid: String, name: String, email: String, selected: List<ServicioBarberia>, barber: UsuarioBarberia, date: Date, time: String, success: (String) -> Unit, fail: (String) -> Unit) {
    if (selected.isEmpty()) return fail("Selecciona un servicio.")
    val duration = selected.sumOf { it.duracionMinutos }.coerceAtLeast(15L)
    if (duration > 105L || selected.size > 7) return fail("La reserva admite hasta 105 minutos. Divide los servicios en dos citas.")
    if (selected.map { it.id }.distinct().size != selected.size) return fail("Hay servicios repetidos.")
    val start = fechaHora(fechaEnLima(date), time) ?: return fail("Fecha inválida.")
    if (!start.after(Date())) return fail("El horario ya pasó. Elige otro.")
    val end = Date(start.time + duration * 60_000L)
    val slots = construirSlots(barber.uid, start, duration)
    val appointment = db.collection("citas").document()
    val refs = slots.map { db.collection("disponibilidad").document(it) }
    db.runTransaction { tx ->
        // Read schedule/catalog before any writes, including when the owner changes them.
        val schedule = horarioDesdeDatos(tx.get(db.collection("configuracion").document("horarios")).data)
        check(diaSemanaEnLima(start) in schedule.diasAbiertos &&
            citaCabeEnHorario(time, duration, schedule.apertura, schedule.cierre)) { "HORARIO_CAMBIO" }
        val current = selected.map { tx.get(db.collection("servicios").document(it.id)) }
        current.forEachIndexed { index, document ->
            val item = selected[index]
            check(document.exists() && document.getBoolean("activo") == true &&
                document.getDouble("precio") == item.precio &&
                (document.getLong("duracionMinutos") ?: 30L) == item.duracionMinutos) { "SERVICIO_CAMBIO" }
        }
        val busy = refs.map { tx.get(it) }.any { it.exists() && it.getBoolean("activo") != false }
        check(!busy) { "OCUPADO" }
        val names = current.map { it.getString("nombre").orEmpty() }
        val summary = names.joinToString(" + ")
        val total = selected.sumOf { it.precio }
        tx.set(appointment, mapOf(
            "clienteUid" to uid, "clienteNombre" to name, "clienteCorreo" to email,
            "servicioId" to selected.first().id, "servicioNombre" to summary, "corteNombre" to summary,
            "servicioPrecio" to total, "precioEstado" to "definido",
            "servicioIds" to selected.map { it.id }, "serviciosSeleccionados" to names,
            "precioTotalSolicitado" to total, "duracionMinutos" to duration,
            "fecha" to fechaEnLima(date), "hora" to time, "horaVisible" to horaParaMostrar("", time),
            "inicio" to Timestamp(start), "fin" to Timestamp(end), "slotIds" to slots,
            "estado" to "pendiente", "barberoUid" to barber.uid,
            "barberoNombre" to barber.nombre, "barberoCorreo" to barber.correo,
            "creadoEn" to FieldValue.serverTimestamp()
        ))
        refs.forEachIndexed { index, ref ->
            tx.set(ref, mapOf("barberoUid" to barber.uid, "citaId" to appointment.id,
                "reservadoPor" to uid, "inicioSlot" to Timestamp(Date(start.time + index * 15L * 60_000L)),
                "activo" to true, "actualizadoEn" to FieldValue.serverTimestamp()))
        }
    }.addOnSuccessListener { success(appointment.id) }.addOnFailureListener { error ->
        fail(when {
            error.message?.contains("HORARIO_CAMBIO") == true -> "La barbería no atiende en ese horario. Elige otra fecha u hora."
            error.message?.contains("OCUPADO") == true -> "Otro cliente ya reservó ese horario con este barbero. Elige otra hora."
            error.message?.contains("SERVICIO_CAMBIO") == true -> "Cambió un servicio. Cierra y vuelve a abrir la reserva."
            else -> "No se pudo guardar la reserva. Comprueba la conexión y vuelve a intentarlo."
        })
    }
}
@Composable private fun RefConfirmation(services: List<ServicioBarberia>, barber: UsuarioBarberia, date: Date, time: String, phone: String, onWhatsApp: () -> Unit, close: () -> Unit) { Column(Modifier.fillMaxSize().background(RefBlack).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(110.dp).background(RefGold, CircleShape), contentAlignment = Alignment.Center) { Text("✓", color = PumaPalette.OnPrimary, fontSize = 62.sp, fontWeight = FontWeight.Black) }; Text("¡Solicitud enviada!", color = PumaPalette.Text, fontSize = 33.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 28.dp)); Text("Tu solicitud se envió correctamente. Está pendiente de aceptación del barbero. Te avisaremos cuando tu reserva esté confirmada.", color = RefMuted, textAlign = TextAlign.Center, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp)); Column(Modifier.fillMaxWidth().padding(top = 28.dp).background(RefCard, RoundedCornerShape(20.dp)).border(1.dp, PumaPalette.Border, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { RefSummaryRow("Servicios", services.joinToString { it.nombre }); RefSummaryRow("Total", "S/${"%.0f".format(services.sumOf { it.precio })}", PumaPalette.Accent); RefSummaryRow("Maestro", barber.nombre); RefSummaryRow("Fecha", refDate(date)); RefSummaryRow("Hora", horaParaMostrar("", time), PumaPalette.Accent) }; Button(onClick = onWhatsApp, enabled = phone.any(Char::isDigit), modifier = Modifier.fillMaxWidth().padding(top = 28.dp).height(60.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color(0xFF103819))) { Text("◉  Consultar por WhatsApp", fontSize = 18.sp, fontWeight = FontWeight.Black) }; Button(onClick = close, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(60.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = RefGold, contentColor = PumaPalette.OnPrimary)) { Text("FINALIZAR", fontSize = 18.sp, fontWeight = FontWeight.Black) } } }
@Composable private fun RefSummaryRow(label: String, value: String, color: Color = PumaPalette.Text) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = RefMuted); Text(value, color = color, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 12.dp)) } }
