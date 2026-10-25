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

private val FondoPanel = Color(0xFF0D0D0D)
private val DoradoPanel = Color(0xFFD4AF37)
private val FondoTarjeta = Color(0xFF1A1A1A)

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
    val database = FirebaseFirestore.getInstance()
    var pantalla by rememberSaveable {
        mutableStateOf("panel")
    }
    var mostrarHerramientas by rememberSaveable { mutableStateOf(false) }
    var ultimaCita by remember { mutableStateOf<CitaBarberia?>(null) }

    DisposableEffect(Unit) {
        val listener = database.collection("citas").addSnapshotListener { resultado, _ ->
            ultimaCita = resultado?.documents?.map { documento ->
                CitaBarberia(
                    id = documento.id,
                    clienteNombre = documento.getString("clienteNombre").orEmpty(),
                    servicioNombre = documento.getString("servicioNombre").orEmpty(),
                    corteNombre = documento.getString("corteNombre").orEmpty(),
                    fecha = documento.getString("fecha").orEmpty(),
                    hora = documento.getString("hora").orEmpty(),
                    horaVisible = documento.getString("horaVisible").orEmpty(),
                    inicioMillis = documento.getTimestamp("inicio")?.toDate()?.time ?: 0L,
                    creadoEnMillis = documento.getTimestamp("creadoEn")?.toDate()?.time ?: 0L,
                    estado = documento.getString("estado") ?: "pendiente"
                )
            }?.filter { it.estado !in setOf("cancelada", "rechazada", "atendida") }
                ?.maxWithOrNull(compareBy<CitaBarberia> { it.creadoEnMillis }.thenBy { it.inicioMillis })
        }
        onDispose { listener.remove() }
    }

    BackHandler(enabled = pantalla != "panel" || mostrarHerramientas) {
        if (mostrarHerramientas) mostrarHerramientas = false else pantalla = "panel"
    }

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
            Triple("perfilado_barba", "Perfilado de barba", 10.0) to 15L,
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

    if (pantalla == "recomendador") {
        HairRecommendationScreen(volver = { pantalla = "panel" })
        return
    }

    if (pantalla == "catalogo") {
        HairCatalogScreen(volver = { pantalla = "panel" })
        return
    }

    if (pantalla == "barberos") {
        BarberManagementScreen(
            volver = {
                pantalla = "panel"
            }
        )

        return
    }

    if (pantalla == "servicios") {
        ServiceManagementScreen(
            volver = {
                pantalla = "panel"
            }
        )

        return
    }

    if (pantalla == "citas") {
        AppointmentManagementScreen(
            volver = { pantalla = "panel" }
        )
        return
    }

    if (pantalla == "mis_citas") {
        BarberAppointmentsScreen(
            barberoUid = uid,
            barberoNombre = nombre,
            barberoCorreo = correo,
            volver = { pantalla = "panel" }
        )
        return
    }

    if (pantalla == "ventas" || pantalla == "comisiones") {
        OwnerFinanceScreen(
            modo = pantalla,
            volver = { pantalla = "panel" }
        )
        return
    }

    if (pantalla == "gastos") {
        OperationsManagementScreen(
            modo = pantalla,
            volver = { pantalla = "panel" }
        )
        return
    }

    if (pantalla == "horarios") {
        ScheduleManagementScreen(volver = { pantalla = "panel" })
        return
    }

    if (pantalla == "cortes") {
        CutsSummaryScreen(volver = { pantalla = "panel" })
        return
    }

    if (pantalla == "negocio") {
        BusinessSettingsScreen(volver = { pantalla = "panel" })
        return
    }

    if (pantalla == "cobrar") {
        BarberBusinessScreen(
            modo = "cobrar",
            barberoUid = uid,
            barberoNombre = nombre,
            barberoCorreo = correo,
            volver = { pantalla = "panel" }
        )
        return
    }

    val opciones = listOf(
        OpcionAdministrador(
            icono = "📷",
            titulo = "Recomendar corte con IA",
            descripcion = "Analiza rostro y perfil lateral en dos fotos"
        ),
        OpcionAdministrador(
            icono = "💇",
            titulo = "Catálogo de cortes",
            descripcion = "Consulta estilos para mostrarlos al cliente"
        ),
        OpcionAdministrador(
            icono = "✂️",
            titulo = "Barberos",
            descripcion = "Autorizar, desactivar y consultar barberos"
        ),
        OpcionAdministrador(
            icono = "📅",
            titulo = "Citas",
            descripcion = "Consultar y administrar todas las reservas"
        ),
        OpcionAdministrador(
            icono = "🗓️",
            titulo = "Mis citas",
            descripcion = "Atender tus reservas y clientes sin cita"
        ),
        OpcionAdministrador(
            icono = "💰",
            titulo = "Ventas",
            descripcion = "Ver ingresos diarios, semanales y mensuales"
        ),
        OpcionAdministrador(
            icono = "📊",
            titulo = "Comisiones",
            descripcion = "Calcular el pago correspondiente a cada barbero"
        ),
        OpcionAdministrador(
            icono = "🧴",
            titulo = "Servicios",
            descripcion = "Crear servicios y modificar sus precios"
        ),
        OpcionAdministrador(
            icono = "🧾",
            titulo = "Gastos",
            descripcion = "Registrar gastos y calcular la ganancia neta"
        ),
        OpcionAdministrador(
            icono = "💳",
            titulo = "Cobrar",
            descripcion = "Cobrar las atenciones realizadas por el dueño"
        ),
        OpcionAdministrador(
            icono = "🕐",
            titulo = "Horarios",
            descripcion = "Configurar días y horas de atención"
        ),
        OpcionAdministrador(
            icono = "✂️",
            titulo = "Cortes realizados",
            descripcion = "Consulta tus cortes por día, semana y mes"
        ),
        OpcionAdministrador(
            icono = "🏪",
            titulo = "Mi barbería",
            descripcion = "Editar dirección, teléfono y mensaje"
        )
    )

    Column(Modifier.fillMaxSize().background(FondoPanel)) {
    LazyColumn(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(34.dp))

            Text(
                text = "🐆 BARBERÍA PUMA",
                color = DoradoPanel,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Hola, $nombre",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Todo tu negocio, en un solo vistazo.",
                color = Color.LightGray,
                fontSize = 17.sp,
                modifier = Modifier.padding(top = 6.dp)
            )

            ultimaCita?.let { cita ->
                Column(
                    Modifier.fillMaxWidth().padding(top = 18.dp)
                        .background(FondoTarjeta, RoundedCornerShape(16.dp))
                        .border(1.dp, DoradoPanel.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .clickable { pantalla = "citas" }
                        .padding(16.dp)
                ) {
                    Text("ÚLTIMA CITA REGISTRADA", color = DoradoPanel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(cita.clienteNombre.ifBlank { "Cliente" }, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = Color.LightGray, fontSize = 14.sp)
                    Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = Color.LightGray, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    .background(FondoTarjeta, RoundedCornerShape(16.dp))
                    .border(1.dp, DoradoPanel.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .clickable { pantalla = "citas" }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📅", fontSize = 28.sp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("VER TODAS LAS CITAS", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Administra reservas y la agenda del negocio", color = Color.LightGray, fontSize = 13.sp)
                }
                Text("›", color = DoradoPanel, fontSize = 28.sp)
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (!mostrarHerramientas) {
                Text("ADMINISTRA SIN COMPLICACIONES", color = DoradoPanel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Usa la barra inferior para gestionar citas, servicios y finanzas.", color = Color.LightGray, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
            } else {
                Text("HERRAMIENTAS DEL NEGOCIO", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (mostrarHerramientas) items(opciones.chunked(2)) { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                fila.forEach { opcion ->
                    TarjetaAdministrador(
                        opcion = opcion,
                        modifier = Modifier.weight(1f),
                        alPulsar = {
                            when (opcion.titulo) {
                                "Recomendar corte con IA" -> pantalla = "recomendador"
                                "Catálogo de cortes" -> pantalla = "catalogo"
                                "Barberos" -> pantalla = "barberos"
                                "Servicios" -> pantalla = "servicios"
                                "Citas" -> pantalla = "citas"
                                "Mis citas" -> pantalla = "mis_citas"
                                "Ventas" -> pantalla = "ventas"
                                "Comisiones" -> pantalla = "comisiones"
                                "Gastos" -> pantalla = "gastos"
                                "Cobrar" -> pantalla = "cobrar"
                                "Horarios" -> pantalla = "horarios"
                                "Cortes realizados" -> pantalla = "cortes"
                                "Mi barbería" -> pantalla = "negocio"
                            }
                        }
                    )
                }
                if (fila.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        item {
            TextButton(
                onClick = cerrarSesion,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            ) {
                Text(
                    text = "Cerrar sesión",
                    color = DoradoPanel,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
    OwnerBottomBar(
        onCitas = { pantalla = "citas" },
        onServicios = { pantalla = "servicios" },
        onFinanzas = { pantalla = "ventas" },
        onHerramientas = { mostrarHerramientas = true }
    )
    }
}

@Composable
private fun OwnerBottomBar(
    onCitas: () -> Unit,
    onServicios: () -> Unit,
    onFinanzas: () -> Unit,
    onHerramientas: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF151515)).border(1.dp, Color(0xFF303030)).padding(vertical = 10.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        listOf("📅" to "Citas", "✂" to "Servicios", "💰" to "Finanzas", "⚙" to "Más").forEachIndexed { index, item ->
            Column(
                Modifier.weight(1f).clickable { when (index) { 0 -> onCitas(); 1 -> onServicios(); 2 -> onFinanzas(); else -> onHerramientas() } }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(item.first, fontSize = 20.sp)
                Text(item.second, color = if (index == 0) DoradoPanel else Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TarjetaAdministrador(
    opcion: OpcionAdministrador,
    modifier: Modifier = Modifier,
    alPulsar: () -> Unit
) {
    val forma = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .aspectRatio(1f)
            .background(FondoTarjeta, forma)
            .border(
                width = 1.dp,
                color = DoradoPanel.copy(alpha = 0.45f),
                shape = forma
            )
            .clickable {
                alPulsar()
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = opcion.icono,
            fontSize = 36.sp
        )

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = opcion.titulo.uppercase(),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = opcion.descripcion,
                color = Color.LightGray,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

    }
}
