package com.example.barberia_puma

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

private val RefBlack = Color(0xFF050505)
private val RefCard = Color(0xFF121212)
private val RefGold = Color(0xFFFFA000)
private val RefMuted = Color(0xFF89868E)

private fun refDurationToShow(service: ServicioBarberia): Long = when (service.nombre) {
    "Perfilación de cejas" -> 10L
    else -> service.duracionMinutos
}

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
    val context = LocalContext.current
    if (completed) {
        RefConfirmation(selectedServices, barber!!, day!!, hour!!, businessPhone, onWhatsApp = {
            val text = "Hola, confirmo mi cita en Barbería Puma: ${selectedServices.joinToString { it.nombre }}, ${barber!!.nombre}, ${refDate(day!!)} a las ${horaParaMostrar("", hour!!)}."
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${businessPhone.filter(Char::isDigit)}?text=${Uri.encode(text)}")))
        }, onClose)
        return
    }
    Column(Modifier.fillMaxSize().background(RefBlack)) {
        RefHeader(step, onClose)
        Box(Modifier.weight(1f)) {
            when (step) {
                1 -> RefService(services, selectedServices) { item ->
                    selectedServices = if (item in selectedServices) selectedServices - item else selectedServices + item
                }
                2 -> RefBarbers(barbers, barber) { barber = it }
                else -> RefDateTime(day, hour, { day = it; hour = null }, { hour = it })
            }
        }
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF6B6B), modifier = Modifier.padding(horizontal = 24.dp))
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (step > 1) Button(onClick = { step-- }, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = RefMuted)) { Text("‹  REGRESAR", fontWeight = FontWeight.Bold) } else Spacer(Modifier.weight(1f))
            Button(onClick = {
                error = ""
                when (step) {
                    1 -> if (selectedServices.isEmpty()) error = "Selecciona al menos un servicio." else step = 2
                    2 -> if (barber == null) error = "Selecciona un barbero." else step = 3
                    else -> if (day == null || hour == null) error = "Elige fecha y horario." else {
                        saving = true
                        refSaveBooking(database, uid, clientName, clientEmail, selectedServices, barber!!, day!!, hour!!,
                            { saving = false; completed = true }, { saving = false; error = it })
                    }
                }
            }, enabled = !saving, modifier = Modifier.weight(1f).height(58.dp), shape = RoundedCornerShape(17.dp), colors = ButtonDefaults.buttonColors(containerColor = RefGold, contentColor = Color.Black)) { Text(if (saving) "RESERVANDO..." else if (step == 3) "RESERVAR CITA   ›" else "CONTINUAR   ›", fontWeight = FontWeight.Black) }
        }
    }
}

@Composable private fun RefHeader(step: Int, close: () -> Unit) {
    val labels = listOf("SERVICIO", "BARBERO", "FECHA")
    Column(Modifier.fillMaxWidth().background(Color(0xFF080808), RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).border(1.dp, Color(0xFF292929), RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).padding(24.dp)) {
        Box(Modifier.width(46.dp).height(5.dp).background(Color(0xFF3A3A3A), RoundedCornerShape(4.dp)).align(Alignment.CenterHorizontally))
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("RESERVA", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black); Text("PASO $step DE 4 — ${labels[step - 1]}", color = RefGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp) }; Text("×", color = RefMuted, fontSize = 34.sp, modifier = Modifier.clickable { close() }) }
        Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically) { listOf("✂", "♙", "▣", "☎").forEachIndexed { i, icon -> Box(Modifier.size(54.dp).background(if (i + 1 == step) RefGold else RefCard, RoundedCornerShape(16.dp)).border(1.dp, if (i + 1 == step) RefGold else Color(0xFF292929), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Text(icon, color = if (i + 1 == step) Color.Black else RefMuted, fontSize = 23.sp) }; if (i < 3) Box(Modifier.weight(1f).height(1.dp).background(if (i < step - 1) RefGold else Color(0xFF2C251B))) } }
    }
}

@Composable private fun RefService(services: List<ServicioBarberia>, selected: List<ServicioBarberia>, choose: (ServicioBarberia) -> Unit) {
    val orden = listOf(
        "Corte clásico",
        "Corte clásico semidegradado",
        "Corte degradado",
        "Corte degradado con diseño",
        "Perfilación de cejas",
        "Diseño en corte",
        "Perfilado de barba",
        "Ondulación"
    )
    val visibles = services.filter { it.nombre in orden }
        .sortedBy { orden.indexOf(it.nombre) }
        .distinctBy { it.nombre }
    LazyColumn(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Selecciona tus\nservicios", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black); Text("Puedes elegir un corte y agregar servicios extra.", color = RefMuted, fontSize = 17.sp, modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)); Row(Modifier.fillMaxWidth().background(Color(0xFF211B12), RoundedCornerShape(18.dp)).padding(17.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(43.dp).background(RefGold, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("✂", fontSize = 22.sp) }; Text("CORTES Y ADICIONALES", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 13.dp)) } }
        if (visibles.isEmpty()) item { Text("Los servicios se están preparando. Vuelve a abrir la reserva en unos segundos.", color = RefMuted, modifier = Modifier.padding(20.dp)) }
        items(visibles) { item -> val chosen = item in selected; Row(Modifier.fillMaxWidth().background(if (chosen) Color(0xFF211B12) else RefCard, RoundedCornerShape(2.dp)).border(1.dp, if (chosen) RefGold else Color(0xFF292929), RoundedCornerShape(2.dp)).clickable { choose(item) }.padding(17.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(30.dp).border(2.dp, if (chosen) RefGold else Color(0xFF333333), CircleShape), contentAlignment = Alignment.Center) { if (chosen) Box(Modifier.size(14.dp).background(RefGold, CircleShape)) }; Column(Modifier.weight(1f).padding(start = 16.dp)) { Text(item.nombre, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }; Column(horizontalAlignment = Alignment.End) { Text("S/${"%.0f".format(item.precio)}", color = RefGold, fontSize = 23.sp, fontWeight = FontWeight.Black); Text("◷ ${refDurationToShow(item)} MIN", color = RefMuted, fontSize = 11.sp) } } }
        if (selected.isNotEmpty()) item { Text("${selected.size} servicio(s) · Total S/${"%.0f".format(selected.sumOf { it.precio })}", color = RefGold, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable private fun RefBarbers(barbers: List<UsuarioBarberia>, selected: UsuarioBarberia?, choose: (UsuarioBarberia) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Elige tu barbero", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black); Text("Estos atienden en Barbería Puma.", color = RefMuted, fontSize = 17.sp, modifier = Modifier.padding(top = 8.dp)) }
        items(barbers.chunked(2)) { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) { row.forEach { barber -> val chosen = barber.uid == selected?.uid; Column(Modifier.weight(1f).height(188.dp).background(RefCard, RoundedCornerShape(20.dp)).border(1.dp, if (chosen) RefGold else Color(0xFF292929), RoundedCornerShape(20.dp)).clickable { choose(barber) }.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(70.dp).background(if (chosen) RefGold else Color(0xFF292929), CircleShape), contentAlignment = Alignment.Center) { Text("✂", color = if (chosen) Color.Black else RefGold, fontSize = 30.sp) }; Text(barber.nombre, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp)); Text("PROFESSIONAL\nBARBER", color = RefGold, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 7.dp)) } }; if (row.size == 1) Spacer(Modifier.weight(1f)) } }
    }
}

@Composable private fun RefDateTime(date: Date?, time: String?, chooseDate: (Date) -> Unit, chooseTime: (String) -> Unit) {
    val days = remember { (0..13).map { Calendar.getInstance(TimeZone.getTimeZone("America/Lima")).apply { add(Calendar.DAY_OF_YEAR, it); set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0) }.time } }
    val hours = (8 * 60 until 22 * 60 step 30).map { minutes ->
        "%02d:%02d".format(minutes / 60, minutes % 60)
    }
    val availableHours = if (date == null) {
        hours
    } else {
        hours.filter { candidate ->
            fechaHora(fechaEnLima(date), candidate)?.after(Date()) == true
        }
    }
    var otraFecha by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Elige fecha y hora", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black); Text("Horario de atención: 8:00 AM a 10:00 PM", color = RefMuted, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp)); Text("▣  FECHA", color = RefGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 22.dp)) }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { days.forEach { item -> val selected = item == date; Column(Modifier.width(60.dp).background(if (selected) RefGold else RefCard, RoundedCornerShape(14.dp)).clickable { chooseDate(item) }.padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(SimpleDateFormat("EEE", Locale("es", "PE")).format(item).uppercase(), color = if (selected) Color.Black else RefMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(SimpleDateFormat("dd", Locale.US).format(item), color = if (selected) Color.Black else Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black); Text(SimpleDateFormat("MMM", Locale("es", "PE")).format(item).uppercase(), color = if (selected) Color.Black else RefMuted, fontSize = 9.sp) } } } }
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
        item { Text("◷  HORA", color = RefGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.padding(top = 10.dp)); if (date == null) { Text("Primero elige una fecha.", color = RefMuted, modifier = Modifier.padding(top = 12.dp)) } else if (availableHours.isEmpty()) { Text("Ya no hay horarios disponibles para esta fecha.", color = RefMuted, modifier = Modifier.padding(top = 12.dp)) } else { FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { availableHours.forEach { item -> val selected = item == time; Box(Modifier.width(96.dp).background(if (selected) RefGold else RefCard, RoundedCornerShape(14.dp)).border(1.dp, if (selected) RefGold else Color(0xFF303030), RoundedCornerShape(14.dp)).clickable { chooseTime(item) }.padding(vertical = 15.dp), contentAlignment = Alignment.Center) { Text(horaParaMostrar("", item), color = if (selected) Color.Black else Color.White, fontWeight = FontWeight.Bold) } } } } }
    }
}

private fun refDate(date: Date) = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "PE")).apply { timeZone = TimeZone.getTimeZone("America/Lima") }.format(date)
private fun refSaveBooking(db: FirebaseFirestore, uid: String, name: String, email: String, selected: List<ServicioBarberia>, barber: UsuarioBarberia, date: Date, time: String, success: () -> Unit, fail: (String) -> Unit) {
    val service = selected.first()
    val start = fechaHora(fechaEnLima(date), time) ?: return fail("Fecha inválida."); val end = Date(start.time + service.duracionMinutos * 60_000L); val slots = construirSlots(barber.uid, start, service.duracionMinutos); val appointment = db.collection("citas").document(); val refs = slots.map { db.collection("disponibilidad").document(it) }
    db.runTransaction { tx -> check(refs.none { ref -> tx.get(ref).exists() && tx.get(ref).getBoolean("activo") != false }) { "OCUPADO" }; tx.set(appointment, mapOf("clienteUid" to uid, "clienteNombre" to name, "clienteCorreo" to email, "servicioId" to service.id, "servicioNombre" to service.nombre, "corteNombre" to service.nombre, "servicioPrecio" to service.precio, "precioEstado" to "definido", "serviciosSeleccionados" to selected.map { it.nombre }, "precioTotalSolicitado" to selected.sumOf { it.precio }, "duracionMinutos" to service.duracionMinutos, "fecha" to fechaEnLima(date), "hora" to time, "horaVisible" to horaParaMostrar("", time), "inicio" to Timestamp(start), "fin" to Timestamp(end), "slotIds" to slots, "estado" to "pendiente", "barberoUid" to barber.uid, "barberoNombre" to barber.nombre, "barberoCorreo" to barber.correo, "creadoEn" to FieldValue.serverTimestamp())); refs.forEachIndexed { index, ref -> tx.set(ref, mapOf("barberoUid" to barber.uid, "citaId" to appointment.id, "reservadoPor" to uid, "inicioSlot" to Timestamp(Date(start.time + index * 15L * 60_000L)), "activo" to true, "actualizadoEn" to FieldValue.serverTimestamp())) } }.addOnSuccessListener { success() }.addOnFailureListener { fail(if (it.message?.contains("OCUPADO") == true) "Ese horario ya fue tomado. Elige otro." else "No se pudo guardar la reserva.") }
}
@Composable private fun RefConfirmation(services: List<ServicioBarberia>, barber: UsuarioBarberia, date: Date, time: String, phone: String, onWhatsApp: () -> Unit, close: () -> Unit) { Column(Modifier.fillMaxSize().background(RefBlack).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(110.dp).background(RefGold, CircleShape), contentAlignment = Alignment.Center) { Text("✓", color = Color.Black, fontSize = 62.sp, fontWeight = FontWeight.Black) }; Text("¡Cita Reservada!", color = Color.White, fontSize = 33.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 28.dp)); Text("Tu sesión ha sido registrada. Confírmala por WhatsApp y te respondemos al momento.", color = RefMuted, textAlign = TextAlign.Center, fontSize = 17.sp, modifier = Modifier.padding(top = 12.dp)); Column(Modifier.fillMaxWidth().padding(top = 28.dp).background(RefCard, RoundedCornerShape(20.dp)).border(1.dp, Color(0xFF333333), RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { RefSummaryRow("Servicios", services.joinToString { it.nombre }); RefSummaryRow("Total", "S/${"%.0f".format(services.sumOf { it.precio })}", RefGold); RefSummaryRow("Maestro", barber.nombre); RefSummaryRow("Fecha", refDate(date)); RefSummaryRow("Hora", horaParaMostrar("", time), RefGold) }; Button(onClick = onWhatsApp, enabled = phone.any(Char::isDigit), modifier = Modifier.fillMaxWidth().padding(top = 28.dp).height(60.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color.Black)) { Text("◉  Confirmar por WhatsApp", fontSize = 18.sp, fontWeight = FontWeight.Black) }; Button(onClick = close, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(60.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = RefGold, contentColor = Color.Black)) { Text("FINALIZAR", fontSize = 18.sp, fontWeight = FontWeight.Black) } } }
@Composable private fun RefSummaryRow(label: String, value: String, color: Color = Color.White) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = RefMuted); Text(value, color = color, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 12.dp)) } }
