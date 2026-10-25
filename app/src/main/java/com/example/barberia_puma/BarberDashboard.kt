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
import com.google.firebase.firestore.FirebaseFirestore

private val FondoBarbero = Color(0xFF0D0D0D)
private val DoradoBarbero = Color(0xFFD4AF37)
private val TarjetaBarbero = Color(0xFF1A1A1A)

data class OpcionBarbero(
    val icono: String,
    val titulo: String,
    val descripcion: String
)

@Composable
fun BarberDashboard(
    nombre: String,
    correo: String,
    uid: String,
    cerrarSesion: () -> Unit
) {
    AppointmentChangeNotificationListener(uid = uid, esBarbero = true)
    var pantalla by rememberSaveable { mutableStateOf("panel") }
    var mostrarHerramientas by rememberSaveable { mutableStateOf(false) }
    var ultimaCita by remember { mutableStateOf<CitaBarberia?>(null) }
    val database = remember { FirebaseFirestore.getInstance() }

    DisposableEffect(uid) {
        val listener = database.collection("citas")
            .whereEqualTo("barberoUid", uid)
            .addSnapshotListener { resultado, _ ->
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

    if (pantalla == "recomendador") {
        HairRecommendationScreen(volver = { pantalla = "panel" })
        return
    }

    if (pantalla == "catalogo") {
        HairCatalogScreen(volver = { pantalla = "panel" })
        return
    }

    if (pantalla == "citas") {
        BarberAppointmentsScreen(
            barberoUid = uid,
            barberoNombre = nombre,
            barberoCorreo = correo,
            volver = { pantalla = "panel" }
        )
        return
    }

    if (pantalla == "disponibilidad") {
        BarberAvailabilityScreen(barberoUid = uid, volver = { pantalla = "panel" })
        return
    }

    if (pantalla in listOf("clientes", "cobrar", "ingresos")) {
        BarberBusinessScreen(
            modo = pantalla,
            barberoUid = uid,
            barberoNombre = nombre,
            barberoCorreo = correo,
            volver = { pantalla = "panel" }
        )
        return
    }

    val opciones = listOf(
        OpcionBarbero(
            icono = "📅",
            titulo = "Mis citas",
            descripcion = "Confirma, reprograma y finaliza atenciones"
        ),
        OpcionBarbero(
            icono = "💳",
            titulo = "Cobrar",
            descripcion = "Registra el pago de una atención"
        ),
        OpcionBarbero(
            icono = "👥",
            titulo = "Mis clientes",
            descripcion = "Historial y preferencias de cada cliente"
        ),
        OpcionBarbero(
            icono = "📷",
            titulo = "Recomendar corte con IA",
            descripcion = "Encuentra estilos a partir de dos fotos"
        ),
        OpcionBarbero(
            icono = "💇",
            titulo = "Catálogo de cortes",
            descripcion = "Muestra estilos para elegir con el cliente"
        ),
        OpcionBarbero(
            icono = "💰",
            titulo = "Mis ingresos",
            descripcion = "Revisa tus ventas y comisiones"
        ),
        OpcionBarbero(
            icono = "⏰",
            titulo = "Mi disponibilidad",
            descripcion = "Bloquea descansos, días libres y vacaciones"
        )
    )

    Column(Modifier.fillMaxSize().background(FondoBarbero)) {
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
                color = DoradoBarbero,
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
                text = "Tu jornada, en un solo vistazo.",
                color = Color.LightGray,
                fontSize = 17.sp,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            ultimaCita?.let { cita ->
                Column(
                    Modifier.fillMaxWidth().padding(top = 12.dp)
                        .background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp))
                        .border(1.dp, DoradoBarbero.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .clickable { pantalla = "citas" }
                        .padding(16.dp)
                ) {
                    Text("ÚLTIMA CITA REGISTRADA", color = DoradoBarbero, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(cita.clienteNombre.ifBlank { "Cliente" }, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    Text(nombreCorteParaMostrar(cita.corteNombre.ifBlank { cita.servicioNombre }), color = Color.LightGray, fontSize = 14.sp)
                    Text("${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)}", color = Color.LightGray, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    .background(Color(0xFF1A1A1A), RoundedCornerShape(16.dp))
                    .border(1.dp, DoradoBarbero.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .clickable { pantalla = "citas" }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📅", fontSize = 28.sp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("ABRIR MI AGENDA", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Revisa y gestiona tus próximas citas", color = Color.LightGray, fontSize = 13.sp)
                }
                Text("›", color = DoradoBarbero, fontSize = 28.sp)
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (!mostrarHerramientas) {
                Spacer(modifier = Modifier.height(18.dp))
                Text("TODO LISTO PARA ATENDER", color = DoradoBarbero, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Usa la barra inferior para ver tu agenda, cobrar o consultar clientes.", color = Color.LightGray, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
            } else {
                Text("HERRAMIENTAS", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (mostrarHerramientas) items(opciones.chunked(2)) { fila ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                fila.forEach { opcion ->
                    TarjetaOpcionBarbero(
                        opcion = opcion,
                        modifier = Modifier.weight(1f),
                        alPulsar = {
                            when (opcion.titulo) {
                                "Recomendar corte con IA" -> pantalla = "recomendador"
                                "Catálogo de cortes" -> pantalla = "catalogo"
                                "Mis citas" -> pantalla = "citas"
                                "Mis clientes" -> pantalla = "clientes"
                                "Cobrar" -> pantalla = "cobrar"
                                "Mis ingresos" -> pantalla = "ingresos"
                                "Mi disponibilidad" -> pantalla = "disponibilidad"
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
                    color = DoradoBarbero,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
    BarberBottomBar(
        onAgenda = { pantalla = "citas" },
        onCobrar = { pantalla = "cobrar" },
        onClientes = { pantalla = "clientes" },
        onTools = { mostrarHerramientas = true }
    )
    }
}

@Composable
private fun BarberBottomBar(onAgenda: () -> Unit, onCobrar: () -> Unit, onClientes: () -> Unit, onTools: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF151515)).border(1.dp, Color(0xFF303030)).padding(vertical = 10.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        listOf("📅" to "Agenda", "💳" to "Cobrar", "👥" to "Clientes", "✂" to "Herramientas").forEachIndexed { index, item ->
            Column(
                Modifier.weight(1f).clickable { when (index) { 0 -> onAgenda(); 1 -> onCobrar(); 2 -> onClientes(); else -> onTools() } }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(item.first, fontSize = 20.sp)
                Text(item.second, color = if (index == 0) DoradoBarbero else Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TarjetaOpcionBarbero(
    opcion: OpcionBarbero,
    modifier: Modifier = Modifier,
    alPulsar: () -> Unit
) {
    val forma = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .aspectRatio(1f)
            .background(TarjetaBarbero, forma)
            .border(
                width = 1.dp,
                color = DoradoBarbero.copy(alpha = 0.45f),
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
