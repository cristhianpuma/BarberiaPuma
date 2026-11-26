package com.example.barberia_puma

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val MINUTOS_POR_SLOT = 15L
private val ZONA_LIMA: TimeZone = TimeZone.getTimeZone("America/Lima")

fun convertirHora12A24(hora: String, periodo: String): String? {
    val coincidencia = Regex("^(0?[1-9]|1[0-2]):([0-5][0-9])$").matchEntire(hora.trim()) ?: return null
    val hora12 = coincidencia.groupValues[1].toInt()
    val minuto = coincidencia.groupValues[2]
    val hora24 = when {
        periodo.uppercase(Locale.US) == "AM" && hora12 == 12 -> 0
        periodo.uppercase(Locale.US) == "PM" && hora12 < 12 -> hora12 + 12
        periodo.uppercase(Locale.US) in listOf("AM", "PM") -> hora12
        else -> return null
    }
    return "%02d:%s".format(Locale.US, hora24, minuto)
}

fun convertirHora24A12(hora24: String): Pair<String, String>? {
    val coincidencia = Regex("^([01][0-9]|2[0-3]):([0-5][0-9])$").matchEntire(hora24.trim()) ?: return null
    val hora = coincidencia.groupValues[1].toInt()
    val minuto = coincidencia.groupValues[2]
    val periodo = if (hora < 12) "AM" else "PM"
    val hora12 = (hora % 12).takeIf { it != 0 } ?: 12
    return "$hora12:$minuto" to periodo
}

internal fun Iterable<CitaBarberia>.elegirProximaCita(ahoraMillis: Long): CitaBarberia? =
    asSequence()
        .filter { it.inicioMillis >= ahoraMillis && (it.estado == "pendiente" || it.estado == "confirmada") }
        .minByOrNull { it.inicioMillis }

fun fechaHora(fecha: String, hora24: String): Date? = runCatching {
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply {
        isLenient = false
        timeZone = ZONA_LIMA
    }
        .parse("${fecha.trim()} ${hora24.trim()}")
}.getOrNull()

fun esHoraEnIntervalo15(hora24: String): Boolean {
    val coincidencia = Regex("^([01][0-9]|2[0-3]):([0-5][0-9])$").matchEntire(hora24) ?: return false
    return coincidencia.groupValues[2].toInt() % MINUTOS_POR_SLOT.toInt() == 0
}

fun citaCabeEnHorario(
    horaInicio: String,
    duracionMinutos: Long,
    apertura: String,
    cierre: String
): Boolean {
    fun aMinutos(valor: String): Int? {
        val partes = valor.split(":")
        if (partes.size != 2) return null
        val hora = partes[0].toIntOrNull() ?: return null
        val minuto = partes[1].toIntOrNull() ?: return null
        if (hora !in 0..23 || minuto !in 0..59) return null
        return hora * 60 + minuto
    }

    val inicio = aMinutos(horaInicio) ?: return false
    val abre = aMinutos(apertura) ?: return false
    val cierra = aMinutos(cierre) ?: return false
    return inicio >= abre && inicio + duracionMinutos.coerceAtLeast(15L) <= cierra
}

fun diaSemanaEnLima(fecha: Date): Int = Calendar.getInstance(ZONA_LIMA).run {
    time = fecha
    get(Calendar.DAY_OF_WEEK)
}

fun fechaEnLima(fecha: Date): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { timeZone = ZONA_LIMA }.format(fecha)

fun horaEnLima(fecha: Date): String =
    SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = ZONA_LIMA }.format(fecha)

fun fechaHoraVisibleEnLima(instanteMillis: Long): String =
    SimpleDateFormat("dd/MM/yyyy 'a las' h:mm a", Locale.US).apply { timeZone = ZONA_LIMA }
        .format(Date(instanteMillis))

fun nombreCorteParaMostrar(nombre: String): String = when (nombre.trim()) {
    "Corte para niño" -> "Low Fade infantil"
    "Corte escolar" -> "Taper Fade escolar"
    else -> nombre.trim()
}

fun horaParaMostrar(horaVisible: String, hora24: String): String {
    if (horaVisible.isNotBlank()) return horaVisible
    val coincidencia = Regex("^([01][0-9]|2[0-3]):([0-5][0-9])$").matchEntire(hora24) ?: return hora24
    val hora = coincidencia.groupValues[1].toInt()
    val minuto = coincidencia.groupValues[2]
    val periodo = if (hora < 12) "AM" else "PM"
    val hora12 = when (val normalizada = hora % 12) { 0 -> 12; else -> normalizada }
    return "$hora12:$minuto $periodo"
}

fun construirSlots(barberoUid: String, inicio: Date, duracionMinutos: Long): List<String> {
    val formato = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply { timeZone = ZONA_LIMA }
    val fin = inicio.time + duracionMinutos.coerceAtLeast(15L) * 60_000L
    val slotMillis = MINUTOS_POR_SLOT * 60_000L
    return buildList {
        var instante = inicio.time - Math.floorMod(inicio.time, slotMillis)
        while (instante < fin) {
            add("${barberoUid}_${formato.format(Date(instante))}")
            instante += slotMillis
        }
    }
}

internal fun esCitaHistorica(cita: CitaBarberia, ahora: Long): Boolean {
    val inicio = cita.inicioMillis.takeIf { it > 0L } ?: fechaHora(cita.fecha, cita.hora)?.time
    return cita.estado in setOf("atendida", "cancelada", "rechazada") || (inicio != null && inicio <= ahora)
}
