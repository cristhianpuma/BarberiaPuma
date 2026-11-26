package com.example.barberia_puma

internal data class PumaPanelAction(val route: String, val title: String, val icon: PumaNavigationIcon)

internal object PumaPanelMenus {
    val styles = listOf(
        PumaPanelAction("recomendador", "Recomendar corte", PumaNavigationIcon.SCISSORS),
        PumaPanelAction("catalogo", "Catálogo de cortes", PumaNavigationIcon.SCISSORS)
    )
    val barberCash = listOf(
        PumaPanelAction("cobrar", "Cobrar atención", PumaNavigationIcon.WALLET),
        PumaPanelAction("ingresos", "Mis ingresos y comisiones", PumaNavigationIcon.REPORT)
    )
    val ownerCash = listOf(
        PumaPanelAction("cobrar", "Cobrar mis atenciones", PumaNavigationIcon.WALLET),
        PumaPanelAction("ventas", "Ventas de la barbería", PumaNavigationIcon.REPORT),
        PumaPanelAction("comisiones", "Comisiones del personal", PumaNavigationIcon.WALLET),
        PumaPanelAction("gastos", "Gastos del negocio", PumaNavigationIcon.WALLET),
        PumaPanelAction("cortes", "Resumen de cortes", PumaNavigationIcon.SCISSORS)
    )
    val ownerSettings = listOf(
        PumaPanelAction("barberos", "Personal", PumaNavigationIcon.CLIENTS),
        PumaPanelAction("servicios", "Servicios y precios", PumaNavigationIcon.SCISSORS),
        PumaPanelAction("horarios", "Horario del negocio", PumaNavigationIcon.CALENDAR),
        PumaPanelAction("negocio", "Datos y redes de la barbería", PumaNavigationIcon.SETTINGS),
        PumaPanelAction("perfil", "Mi perfil", PumaNavigationIcon.PROFILE)
    )
}
