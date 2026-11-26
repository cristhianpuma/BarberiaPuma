package com.example.barberia_puma

internal data class AvisoCitaProgramado(val indice: Int, val instante: Long)
internal fun planRecordatoriosCliente(inicio: Long, ahora: Long): List<AvisoCitaProgramado> {
    if (inicio <= ahora) return emptyList()
    val avisos = listOf(0 to 24L * 60 * 60 * 1000, 1 to 60L * 60 * 1000)
        .map { (indice, margen) -> AvisoCitaProgramado(indice, inicio - margen) }
        .filter { it.instante > ahora }
    if (avisos.isNotEmpty()) return avisos
    // Bookings confirmed less than an hour ahead still get a reminder before the start.
    val cercano = (inicio - 15L * 60 * 1000).coerceAtLeast(ahora + 5_000).coerceAtMost(inicio - 1_000)
    return if (cercano > ahora) listOf(AvisoCitaProgramado(2, cercano)) else emptyList()
}

internal fun recordatorioClienteVigente(cita: CitaBarberia, uid: String?, inicioEsperado: Long, ahora: Long): Boolean =
    !uid.isNullOrBlank() && cita.clienteUid == uid && cita.estado == "confirmada" &&
        cita.inicioMillis == inicioEsperado && cita.inicioMillis > ahora

internal fun detalleRecordatorioCliente(cita: CitaBarberia): String =
    "Te esperamos para ${cita.servicioNombre.ifBlank { cita.corteNombre }.ifBlank { "tu servicio" }} el ${cita.fecha} a las ${horaParaMostrar(cita.horaVisible, cita.hora)}" +
        cita.barberoNombre.takeIf { it.isNotBlank() }?.let { ", con $it." }.orEmpty()
