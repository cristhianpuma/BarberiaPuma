package com.example.barberia_puma

internal val PUMA_SERVICIO_BARBA = ServicioBarberia("perfilado_barba", "Perfilación de barba", 10.0, 15L, true)

internal val ORDEN_SERVICIOS_RESERVA = listOf(
    "Corte clásico", "Corte clásico semidegradado", "Corte degradado", "Corte degradado con diseño",
    "Perfilación de cejas", "Diseño en corte", PUMA_SERVICIO_BARBA.nombre, "Ondulación"
)

private fun esServicioBarba(service: ServicioBarberia) =
    service.id == PUMA_SERVICIO_BARBA.id || service.nombre.equals("Perfilado de barba", ignoreCase = true) ||
        service.nombre.equals(PUMA_SERVICIO_BARBA.nombre, ignoreCase = true)

internal fun serviciosParaReserva(services: List<ServicioBarberia>): List<ServicioBarberia> =
    services.filter { it.activo && (it.nombre in ORDEN_SERVICIOS_RESERVA || esServicioBarba(it)) }
        .map { if (esServicioBarba(it)) it.copy(nombre = PUMA_SERVICIO_BARBA.nombre) else it }
        .sortedBy { ORDEN_SERVICIOS_RESERVA.indexOf(it.nombre) }
        .distinctBy { it.nombre }
