package com.example.barberia_puma

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.rememberCoroutineScope
import com.google.firebase.firestore.Blob
import java.util.Calendar
import java.util.TimeZone

data class CitaNegocio(
    val id: String = "",
    val clienteUid: String = "",
    val clienteNombre: String = "",
    val clienteCorreo: String = "",
    val clienteTelefono: String = "",
    val fidelidadId: String = "",
    val servicioNombre: String = "",
    val corteNombre: String = "",
    val fecha: String = "",
    val hora: String = "",
    val horaVisible: String = "",
    val estado: String = "",
    val precio: Double = 0.0,
    val barberoUid: String = "",
    val inicio: Timestamp? = null
)

data class VentaBarberia(
    val id: String = "",
    val citaId: String = "",
    val servicioNombre: String = "",
    val clienteNombre: String = "",
    val barberoUid: String = "",
    val barberoNombre: String = "",
    val metodo: String = "",
    val monto: Double = 0.0,
    val porcentajeComision: Double = 0.0,
    val comisionMonto: Double = 0.0,
    val comisionRegistrada: Boolean = false,
    val tipo: String = "servicio",
    val comprobanteDisponible: Boolean = false,
    val creadoEn: Timestamp? = null
)

@Composable
fun BarberBusinessScreen(
    modo: String,
    barberoUid: String,
    barberoNombre: String,
    barberoCorreo: String,
    volver: () -> Unit
) {
    val database = remember { FirebaseFirestore.getInstance() }
    var citas by remember { mutableStateOf(emptyList<CitaNegocio>()) }
    var ventas by remember { mutableStateOf(emptyList<VentaBarberia>()) }
    var precios by remember { mutableStateOf(emptyMap<String, Double>()) }
    var mensaje by remember { mutableStateOf("") }
    var montos by remember { mutableStateOf(emptyMap<String, String>()) }
    var cobrandoId by remember { mutableStateOf<String?>(null) }
    var porcentajeComision by remember { mutableStateOf(0.0) }
    var citasCargadas by remember { mutableStateOf(false) }
    var ventasCargadas by remember { mutableStateOf(false) }
    var comisionCargada by remember { mutableStateOf(false) }
    var fidelidades by remember { mutableStateOf(emptyMap<String, FidelidadCliente>()) }
    var operacionesYape by remember { mutableStateOf(emptyMap<String, String>()) }
    var comprobantesYape by remember { mutableStateOf(emptyMap<String, Blob>()) }
    var citaParaComprobante by remember { mutableStateOf<String?>(null) }
    var filtroCliente by remember { mutableStateOf("") }
    var ordenClientes by remember { mutableStateOf("Recientes") }
    val context = LocalContext.current
    val recibosScope = rememberCoroutineScope()
    var preparandoComprobante by remember { mutableStateOf(false) }
    val elegirComprobante = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val citaId = citaParaComprobante
        if (uri != null && citaId != null) {
            preparandoComprobante = true
            recibosScope.launch {
                try {
                    val copia = withContext(Dispatchers.IO) { prepararComprobante(context.contentResolver, uri) }
                    comprobantesYape = comprobantesYape + (citaId to copia)
                    mensaje = "Comprobante listo para guardarse con el cobro."
                } catch (error: Exception) {
                    mensaje = error.message ?: "No se pudo leer la captura. Elige una imagen válida."
                } finally { preparandoComprobante = false }
            }
        }
        citaParaComprobante = null
    }

    DisposableEffect(Unit) {
        val citasListener = database.collection("citas").whereEqualTo("barberoUid", barberoUid).addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudieron cargar las citas."
                return@addSnapshotListener
            }
            citas = resultado?.documents?.map { d ->
                CitaNegocio(
                    id = d.id,
                    clienteUid = d.getString("clienteUid").orEmpty(),
                    clienteNombre = d.getString("clienteNombre").orEmpty(),
                    clienteCorreo = d.getString("clienteCorreo").orEmpty(),
                    clienteTelefono = d.getString("clienteTelefono").orEmpty(),
                    fidelidadId = d.getString("fidelidadId").orEmpty(),
                    servicioNombre = d.getString("servicioNombre").orEmpty(),
                    corteNombre = d.getString("corteNombre").orEmpty(),
                    fecha = d.getString("fecha").orEmpty(),
                    hora = d.getString("hora").orEmpty(),
                    horaVisible = d.getString("horaVisible").orEmpty(),
                    estado = d.getString("estado").orEmpty(),
                    precio = d.getDouble("servicioPrecio") ?: 0.0,
                    barberoUid = d.getString("barberoUid").orEmpty(),
                    inicio = d.getTimestamp("inicio")
                )
            }.orEmpty()
            citasCargadas = true
        }
        val ventasListener = database.collection("ventas").whereEqualTo("barberoUid", barberoUid).addSnapshotListener { resultado, error ->
            if (error != null) {
                mensaje = "No se pudieron cargar los cobros."
                return@addSnapshotListener
            }
            ventas = resultado?.documents?.map { d ->
                VentaBarberia(
                    id = d.id,
                    citaId = d.getString("citaId").orEmpty(),
                    servicioNombre = d.getString("servicioNombre").orEmpty(),
                    clienteNombre = d.getString("clienteNombre").orEmpty(),
                    barberoUid = d.getString("barberoUid").orEmpty(),
                    barberoNombre = d.getString("barberoNombre").orEmpty(),
                    metodo = d.getString("metodo").orEmpty(),
                    monto = d.getDouble("monto") ?: 0.0,
                    porcentajeComision = d.getDouble("porcentajeComision") ?: 0.0,
                    comisionMonto = d.getDouble("comisionMonto") ?: 0.0,
                    comisionRegistrada = d.contains("comisionMonto"),
                    tipo = d.getString("tipo") ?: "servicio",
                    comprobanteDisponible = d.getBoolean("comprobanteDisponible") == true,
                    creadoEn = d.getTimestamp("creadoEn")
                )
            }.orEmpty()
            ventasCargadas = true
        }
        val serviciosListener = database.collection("servicios").addSnapshotListener { resultado, _ ->
            precios = resultado?.documents?.associate { d ->
                d.getString("nombre").orEmpty() to (d.getDouble("precio") ?: 0.0)
            }.orEmpty()
        }
        val comisionListener = database.collection("configuracion").document("comisiones")
            .addSnapshotListener { documento, error ->
                if (error != null) {
                    mensaje = "No se pudo cargar la comisión. El cobro está bloqueado para evitar un cálculo incorrecto."
                    comisionCargada = false
                } else if (documento?.exists() == true && documento.getDouble("porcentaje") != null) {
                    porcentajeComision = documento.getDouble("porcentaje")!!.coerceIn(0.0, 100.0)
                    comisionCargada = true
                    if (
                        mensaje.startsWith("El dueño debe configurar primero") ||
                        mensaje.startsWith("No se pudo cargar la comisión")
                    ) {
                        mensaje = ""
                    }
                } else {
                    mensaje = "El dueño debe configurar primero el porcentaje de comisión."
                    comisionCargada = false
                }
            }
        val fidelidadListener = database.collection("clientesFidelidad").addSnapshotListener { resultado, _ ->
            fidelidades = resultado?.documents?.associate { d -> d.id to FidelidadCliente(
                id = d.id,
                clienteUid = d.getString("clienteUid").orEmpty(),
                nombre = d.getString("nombre").orEmpty(),
                telefono = d.getString("telefono").orEmpty(),
                totalServicios = d.getLong("totalServicios") ?: 0,
                recompensasCanjeadas = d.getLong("recompensasCanjeadas") ?: 0,
                actualizadoEn = d.getTimestamp("actualizadoEn")
            ) }.orEmpty()
        }
        onDispose { citasListener.remove(); ventasListener.remove(); serviciosListener.remove(); comisionListener.remove(); fidelidadListener.remove() }
    }

    val titulo = when (modo) {
        "clientes" -> "Mis clientes"
        "actividades" -> "Actividades"
        "cobrar" -> "Cobrar"
        else -> "Mis ingresos"
    }
    val ventasMias = ventas.filter { it.barberoUid == barberoUid }

    LazyColumn(
        Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text(titulo, color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }

        when (modo) {
            "clientes" -> {
                item {
                    OutlinedTextField(
                        value = filtroCliente,
                        onValueChange = { filtroCliente = it.take(60) },
                        label = { Text("Buscar cliente por nombre") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Recientes", "Nombre A-Z", "Antiguas").forEach { opcion ->
                            Button(
                                onClick = { ordenClientes = opcion },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (ordenClientes == opcion) PumaPalette.Primary else PumaPalette.SurfaceAlt,
                                    contentColor = if (ordenClientes == opcion) PumaPalette.OnPrimary else PumaPalette.Text
                                )
                            ) { Text(opcion, fontSize = 10.sp) }
                        }
                    }
                }
                val agrupados = citas
                    .filter {
                        (it.clienteUid.isNotBlank() || it.clienteCorreo.isNotBlank() || it.clienteNombre.isNotBlank()) &&
                            it.clienteNombre.contains(filtroCliente.trim(), ignoreCase = true)
                    }
                    .groupBy {
                        it.clienteUid.ifBlank {
                            it.clienteCorreo.trim().lowercase().ifBlank { it.clienteNombre.trim().lowercase() }
                        }
                    }
                    .toList()
                val historiales = when (ordenClientes) {
                    "Nombre A-Z" -> agrupados.sortedBy { (_, historial) -> historial.firstOrNull()?.clienteNombre?.lowercase().orEmpty() }
                    "Antiguas" -> agrupados.sortedBy { (_, historial) ->
                        historial.maxOfOrNull {
                            it.inicio?.toDate()?.time ?: fechaHora(it.fecha, it.hora)?.time ?: 0L
                        } ?: 0L
                    }
                    else -> agrupados.sortedByDescending { (_, historial) ->
                        historial.maxOfOrNull {
                            it.inicio?.toDate()?.time ?: fechaHora(it.fecha, it.hora)?.time ?: 0L
                        } ?: 0L
                    }
                }
                if (historiales.isEmpty()) item { EmptyBusiness("No hay clientes con atenciones terminadas.") }
                else items(historiales, key = { it.first }) { (_, historial) ->
                    val primera = historial.first()
                    val idFidelidad = primera.fidelidadId.ifBlank { fidelidadId(primera.clienteUid, primera.clienteTelefono) }
                    ClientHistoryCard(
                        historial = historial,
                        fidelidad = fidelidades[idFidelidad],
                        compartir = { fidelidades[idFidelidad]?.let { compartirProgresoFidelidad(context, it) } },
                        canjear = { recompensa ->
                            val ficha = fidelidades[idFidelidad] ?: return@ClientHistoryCard
                            if (ficha.recompensasDisponibles <= 0) return@ClientHistoryCard
                            val fichaRef = database.collection("clientesFidelidad").document(idFidelidad)
                            val movimientoRef = database.collection("movimientosFidelidad").document()
                            database.runTransaction { tx ->
                                val actual = tx.get(fichaRef)
                                val total = actual.getLong("totalServicios") ?: 0
                                val canjeadas = actual.getLong("recompensasCanjeadas") ?: 0
                                check(total / SERVICIOS_POR_RECOMPENSA > canjeadas) { "SIN_PREMIO" }
                                tx.update(fichaRef, mapOf(
                                    "recompensasCanjeadas" to canjeadas + 1,
                                    "ultimoMovimientoId" to movimientoRef.id,
                                    "ultimoMovimientoTipo" to "canje",
                                    "actualizadoEn" to FieldValue.serverTimestamp()
                                ))
                                tx.set(movimientoRef, mapOf(
                                    "fidelidadId" to idFidelidad,
                                    "tipo" to "canje",
                                    "recompensa" to recompensa,
                                    "barberoUid" to barberoUid,
                                    "barberoNombre" to barberoNombre,
                                    "creadoEn" to FieldValue.serverTimestamp()
                                ))
                            }.addOnSuccessListener { mensaje = "Recompensa canjeada correctamente." }
                                .addOnFailureListener { mensaje = "No se pudo canjear la recompensa." }
                        }
                    )
                }
            }
            "actividades" -> {
                val atendidas = citas.filter { it.barberoUid == barberoUid && it.estado == "atendida" }
                if (atendidas.isEmpty()) item { EmptyBusiness("No hay actividades terminadas.") }
                else items(atendidas, key = { it.id }) { c -> BusinessCard(c.servicioNombre, "${c.fecha} · ${horaParaMostrar(c.horaVisible, c.hora)} · ${c.clienteNombre}") }
            }
            "cobrar" -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PumaPalette.Surface, RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Text(
                            "Paga rápido con Yape",
                            color = PumaPalette.Text,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Escanea este QR para realizar el pago.",
                            color = PumaPalette.Muted,
                            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                        )
                        Image(
                            painter = painterResource(R.drawable.yape_qr_cristhian),
                            contentDescription = "QR de Yape de Cristhian Junior Puma Adco",
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(904f / 1280f),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
                val cobroListo = citasCargadas && ventasCargadas && comisionCargada
                val cobrables = citas.filter { it.barberoUid == barberoUid && it.estado == "atendida" && ventas.none { v -> v.citaId == it.id } }
                if (!cobroListo) item { EmptyBusiness("Cargando y verificando los cobros…") }
                else if (cobrables.isEmpty()) item { EmptyBusiness("No hay servicios pendientes de cobro.") }
                else items(cobrables, key = { it.id }) { c ->
                    val sugerido = if (c.precio > 0) c.precio else (precios[c.servicioNombre] ?: 0.0)
                    val montoTexto = montos[c.id] ?: if (sugerido > 0) "%.2f".format(sugerido) else ""
                    val monto = montoTexto.replace(",", ".").toDoubleOrNull() ?: 0.0
                    Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
                        Text(c.servicioNombre, color = PumaPalette.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(c.clienteNombre, color = PumaPalette.Accent)
                        OutlinedTextField(
                            value = montoTexto,
                            onValueChange = { valor -> montos = montos + (c.id to valor.filter { it.isDigit() || it == '.' || it == ',' }) },
                            label = { Text("Monto final (S/)") },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                        OutlinedTextField(
                            value = operacionesYape[c.id].orEmpty(),
                            onValueChange = { valor ->
                                operacionesYape = operacionesYape +
                                    (c.id to valor.filter { it.isLetterOrDigit() || it == '-' }.take(30))
                            },
                            label = { Text("Número de operación Yape") },
                            supportingText = { Text("Se exige únicamente cuando cobras con Yape") },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                        Button(
                            onClick = {
                                citaParaComprobante = c.id
                                elegirComprobante.launch(arrayOf("image/*"))
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.SurfaceAlt, contentColor = PumaPalette.Text)
                        ) {
                            Text(if (preparandoComprobante) "PREPARANDO COMPROBANTE…" else if (comprobantesYape[c.id] != null) "COMPROBANTE ADJUNTADO ✓" else "ADJUNTAR CAPTURA DE YAPE")
                        }
                        listOf("Efectivo", "Yape", "Plin", "Tarjeta").chunked(2).forEach { fila ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                fila.forEach { metodo ->
                                    Button(
                                        onClick = {
                                            if (!monto.isFinite() || monto <= 0.0) {
                                                mensaje = "Escribe un monto finito mayor que cero."
                                            } else if (metodo == "Yape" && !Regex("^[0-9]{5,30}$").matches(operacionesYape[c.id].orEmpty())) {
                                                mensaje = "Escribe el número de operación de Yape (entre 5 y 30 dígitos)."
                                            } else if (metodo == "Yape" && comprobantesYape[c.id] == null) {
                                                mensaje = "Adjunta la captura del pago de Yape."
                                            } else if (cobrandoId == null) {
                                                cobrandoId = c.id
                                                val comprobante = comprobantesYape[c.id]
                                                val ventaRef = database.collection("ventas").document(c.id)
                                                val citaRef = database.collection("citas").document(c.id)
                                                val comisionRef = database.collection("configuracion").document("comisiones")
                                                val idFidelidad = c.fidelidadId.ifBlank { fidelidadId(c.clienteUid, c.clienteTelefono) }
                                                if (idFidelidad.isBlank()) {
                                                    mensaje = "Este cliente no tiene teléfono. Agrégalo para registrar su fidelidad."
                                                    cobrandoId = null
                                                    return@Button
                                                }
                                                val fidelidadRef = database.collection("clientesFidelidad").document(idFidelidad)
                                                val movimientoRef = database.collection("movimientosFidelidad").document(c.id)
                                                database.runTransaction { transaccion ->
                                                    val ventaExistente = transaccion.get(ventaRef)
                                                    val citaActual = transaccion.get(citaRef)
                                                    val comisionActual = transaccion.get(comisionRef)
                                                    val fidelidadActual = transaccion.get(fidelidadRef)
                                                    val movimientoActual = transaccion.get(movimientoRef)
                                                    check(!ventaExistente.exists()) { "YA_COBRADA" }
                                                    check(
                                                        citaActual.getString("estado") == "atendida" &&
                                                            citaActual.getString("barberoUid") == barberoUid
                                                    ) { "CITA_CAMBIO" }
                                                    val porcentajeConfigurado = comisionActual.getDouble("porcentaje")
                                                    check(comisionActual.exists() && porcentajeConfigurado != null) { "SIN_COMISION" }
                                                    check(!movimientoActual.exists()) { "SELLO_EXISTENTE" }
                                                    val porcentajeSeguro = porcentajeConfigurado.coerceIn(0.0, 100.0)
                                                    transaccion.set(ventaRef, mapOf(
                                                    "citaId" to c.id,
                                                    "servicioNombre" to c.servicioNombre,
                                                    "clienteNombre" to c.clienteNombre,
                                                    "clienteUid" to c.clienteUid,
                                                    "clienteTelefono" to c.clienteTelefono,
                                                    "fidelidadId" to idFidelidad,
                                                    "barberoUid" to barberoUid,
                                                    "barberoNombre" to barberoNombre,
                                                    "barberoCorreo" to barberoCorreo,
                                                    "metodo" to metodo,
                                                    "pagoRecibido" to true,
                                                    "numeroOperacion" to if (metodo == "Yape") operacionesYape[c.id].orEmpty() else "",
                                                    "comprobanteDisponible" to (metodo == "Yape"),
                                                    "monto" to monto,
                                                    "tipo" to "servicio",
                                                    "porcentajeComision" to porcentajeSeguro,
                                                    "comisionMonto" to (monto * porcentajeSeguro / 100.0),
                                                    "creadoEn" to FieldValue.serverTimestamp()
                                                    ))
                                                    if (metodo == "Yape") {
                                                        transaccion.set(ventaRef.collection("comprobantes").document("pago"), mapOf(
                                                            "imagen" to checkNotNull(comprobante),
                                                            "mime" to "image/jpeg", "creadoEn" to FieldValue.serverTimestamp()))
                                                    }
                                                    val totalAnterior = fidelidadActual.getLong("totalServicios") ?: 0L
                                                    val canjeadas = fidelidadActual.getLong("recompensasCanjeadas") ?: 0L
                                                    transaccion.set(fidelidadRef, mapOf(
                                                        "clienteUid" to c.clienteUid,
                                                        "nombre" to c.clienteNombre,
                                                        "telefono" to c.clienteTelefono,
                                                        "totalServicios" to totalAnterior + 1,
                                                        "recompensasCanjeadas" to canjeadas,
                                                        "ultimoMovimientoId" to c.id,
                                                        "ultimoMovimientoTipo" to "sello",
                                                        "ultimaVentaId" to c.id,
                                                        "actualizadoEn" to FieldValue.serverTimestamp()
                                                    ))
                                                    transaccion.set(movimientoRef, mapOf(
                                                        "fidelidadId" to idFidelidad,
                                                        "ventaId" to c.id,
                                                        "tipo" to "sello",
                                                        "servicioNombre" to c.servicioNombre,
                                                        "barberoUid" to barberoUid,
                                                        "barberoNombre" to barberoNombre,
                                                        "creadoEn" to FieldValue.serverTimestamp()
                                                    ))
                                                }.addOnSuccessListener {
                                                    mensaje = "Cobro registrado y sello de fidelidad agregado."
                                                    cobrandoId = null
                                                }.addOnFailureListener { error ->
                                                    mensaje = if (error.message?.contains("YA_COBRADA") == true) {
                                                        "Esta atención ya había sido cobrada."
                                                    } else {
                                                        "No se pudo registrar el cobro. Verifica que la cita siga atendida."
                                                    }
                                                    cobrandoId = null
                                                }
                                            }
                                        },
                                        enabled = cobrandoId == null,
                                        modifier = Modifier.weight(1f).padding(top = 8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)
                                    ) { Text(metodo) }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                val bruto = ventasMias.sumOf { it.monto }
                val comision = ventasMias.sumOf { venta ->
                    if (venta.comisionRegistrada) venta.comisionMonto
                    else venta.monto * porcentajeComision / 100.0
                }
                item { BusinessCard("Ventas realizadas", "S/ ${"%.2f".format(bruto)}") }
                item { BusinessCard("Mi comisión", "S/ ${"%.2f".format(comision)}") }
                items(ventasMias, key = { it.id }) { v ->
                    val comisionVenta = if (v.comisionRegistrada) v.comisionMonto else v.monto * porcentajeComision / 100.0
                    VerComprobanteYape(v.id, v.comprobanteDisponible)
                    BusinessCard(v.servicioNombre, "${v.clienteNombre} · ${v.metodo} · Venta S/ ${"%.2f".format(v.monto)} · Comisión S/ ${"%.2f".format(comisionVenta)}")
                }
            }
        }
        if (mensaje.isNotBlank()) item { Text(mensaje, color = PumaPalette.Accent) }
    }
}

@Composable
fun OwnerFinanceScreen(modo: String, volver: () -> Unit) {
    val database = remember { FirebaseFirestore.getInstance() }
    var ventas by remember { mutableStateOf(emptyList<VentaBarberia>()) }
    var porcentaje by remember { mutableStateOf("40") }
    var mensajeComision by remember { mutableStateOf("") }
    var periodo by remember { mutableStateOf("hoy") }

    DisposableEffect(Unit) {
        val listener = database.collection("ventas").addSnapshotListener { resultado, _ ->
            ventas = resultado?.documents?.map { d ->
                VentaBarberia(
                    id = d.id,
                    citaId = d.getString("citaId").orEmpty(),
                    servicioNombre = d.getString("servicioNombre").orEmpty(),
                    clienteNombre = d.getString("clienteNombre").orEmpty(),
                    barberoUid = d.getString("barberoUid").orEmpty(),
                    barberoNombre = d.getString("barberoNombre").orEmpty(),
                    metodo = d.getString("metodo").orEmpty(),
                    monto = d.getDouble("monto") ?: 0.0,
                    porcentajeComision = d.getDouble("porcentajeComision") ?: 0.0,
                    comisionMonto = d.getDouble("comisionMonto") ?: 0.0,
                    comisionRegistrada = d.contains("comisionMonto"),
                    tipo = d.getString("tipo") ?: "servicio",
                    comprobanteDisponible = d.getBoolean("comprobanteDisponible") == true,
                    creadoEn = d.getTimestamp("creadoEn")
                )
            }.orEmpty()
        }
        onDispose { listener.remove() }
    }

    DisposableEffect(Unit) {
        val listener = database.collection("configuracion").document("comisiones")
            .addSnapshotListener { documento, _ ->
                documento?.getDouble("porcentaje")?.let { porcentaje = it.toInt().toString() }
            }
        onDispose { listener.remove() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(PumaPalette.Background).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TextButton(onClick = volver) { Text("← Volver", color = PumaPalette.Accent) }
            Text(if (modo == "ventas") "Ventas" else "Comisiones", color = PumaPalette.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            if (modo == "comisiones") {
                OutlinedTextField(
                    value = porcentaje,
                    onValueChange = { porcentaje = it.filter(Char::isDigit) },
                    label = { Text("Porcentaje de comisión") },
                    suffix = { Text("%") },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
                Button(
                    onClick = {
                        val valor = porcentaje.toDoubleOrNull()
                        if (valor == null || !valor.isFinite() || valor < 0 || valor > 100) {
                            mensajeComision = "El porcentaje debe estar entre 0 y 100."
                        } else {
                            database.collection("configuracion").document("comisiones")
                                .set(mapOf("porcentaje" to valor, "actualizadoEn" to FieldValue.serverTimestamp()))
                                .addOnSuccessListener { mensajeComision = "Porcentaje guardado." }
                                .addOnFailureListener { mensajeComision = "No se pudo guardar." }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)
                ) { Text("GUARDAR PORCENTAJE") }
                if (mensajeComision.isNotBlank()) Text(mensajeComision, color = PumaPalette.Accent, modifier = Modifier.padding(top = 8.dp))
            }
        }
        if (ventas.isEmpty()) item { EmptyBusiness("Todavía no hay ventas registradas.") }
        else if (modo == "ventas") {
            val zonaLima = TimeZone.getTimeZone("America/Lima")
            val inicioHoy = Calendar.getInstance(zonaLima).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val inicioSemana = (inicioHoy.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
            val inicioMes = (inicioHoy.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            val ventasFiltradas = ventas.filter { venta ->
                val fechaVenta = venta.creadoEn?.toDate()?.time
                when (periodo) {
                    "hoy" -> fechaVenta != null && fechaVenta >= inicioHoy.timeInMillis
                    "semana" -> fechaVenta != null && fechaVenta >= inicioSemana.timeInMillis
                    "mes" -> fechaVenta != null && fechaVenta >= inicioMes.timeInMillis
                    else -> true
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("hoy" to "HOY", "semana" to "7 DÍAS", "mes" to "MES", "todo" to "TODO").forEach { (valor, etiqueta) ->
                        Button(
                            onClick = { periodo = valor },
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (periodo == valor) PumaPalette.Primary else PumaPalette.SurfaceAlt,
                                contentColor = if (periodo == valor) PumaPalette.OnPrimary else PumaPalette.Text
                            )
                        ) { Text(etiqueta, fontSize = 10.sp) }
                    }
                }
                BusinessCard("Total de ventas", "S/ ${"%.2f".format(ventasFiltradas.sumOf { it.monto })}")
            }
            if (ventasFiltradas.isEmpty()) item { EmptyBusiness("No hay ventas en este periodo.") }
            else items(ventasFiltradas, key = { it.id }) { v -> VerComprobanteYape(v.id, v.comprobanteDisponible); BusinessCard(v.servicioNombre, "${v.barberoNombre} · ${v.metodo} · S/ ${"%.2f".format(v.monto)}") }
        } else {
            val tasa = (porcentaje.toDoubleOrNull() ?: 0.0) / 100.0
            val grupos = ventas.groupBy { it.barberoUid }
            items(grupos.entries.toList(), key = { it.key }) { grupo ->
                val total = grupo.value.sumOf { it.monto }
                val comisionHistorica = grupo.value.sumOf { venta ->
                    if (venta.comisionRegistrada) venta.comisionMonto else venta.monto * tasa
                }
                BusinessCard(grupo.value.firstOrNull()?.barberoNombre.orEmpty(), "Ventas: S/ ${"%.2f".format(total)} · Comisión: S/ ${"%.2f".format(comisionHistorica)}")
            }
        }
    }
}

@Composable
private fun ClientHistoryCard(
    historial: List<CitaNegocio>,
    fidelidad: FidelidadCliente?,
    compartir: () -> Unit,
    canjear: (String) -> Unit
) {
    var mostrarCanje by remember { mutableStateOf(false) }
    val ordenado = historial.sortedByDescending {
        it.inicio?.toDate()?.time ?: fechaHora(it.fecha, it.hora)?.time ?: 0L
    }
    val cliente = ordenado.first()
    val preferencias = ordenado
        .map { cita -> cita.corteNombre.ifBlank { cita.servicioNombre } }
        .filter { it.isNotBlank() }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(2)
        .joinToString(" y ") { it.key }
    val ultima = ordenado.firstOrNull()

    if (mostrarCanje) {
        AlertDialog(
            onDismissRequest = { mostrarCanje = false },
            title = { Text("Canjear recompensa") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Elige el premio que recibirá el cliente:")
                    Button(onClick = { mostrarCanje = false; canjear("Corte gratis") }, modifier = Modifier.fillMaxWidth()) { Text("CORTE GRATIS") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { mostrarCanje = false }) { Text("Cancelar") } }
        )
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(PumaPalette.Surface, RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            cliente.clienteNombre.ifBlank { "Cliente" },
            color = PumaPalette.Text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "${ordenado.size} ${if (ordenado.size == 1) "atención" else "atenciones"}" +
                (ultima?.let { " · Última: ${it.fecha} ${horaParaMostrar(it.horaVisible, it.hora)}" } ?: ""),
            color = PumaPalette.Accent
        )
        if (preferencias.isNotBlank()) {
            Text("Preferencias frecuentes: $preferencias", color = PumaPalette.Text)
        }
        fidelidad?.let { ficha ->
            val progreso = if (ficha.recompensasDisponibles > 0) 10 else ficha.sellosActuales
            Text("FIDELIDAD: $progreso de 10 · ${if (ficha.recompensasDisponibles > 0) "PREMIO DISPONIBLE" else "faltan ${ficha.faltantes}"}", color = PumaPalette.Accent, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = compartir, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color(0xFF103819))) { Text("COMPARTIR") }
                if (ficha.recompensasDisponibles > 0) {
                    Button(onClick = { mostrarCanje = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = PumaPalette.Primary, contentColor = PumaPalette.OnPrimary)) { Text("CANJEAR") }
                }
            }
        }
        Text(
            "HISTORIAL",
            color = PumaPalette.Accent,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
        ordenado.forEach { cita ->
            val corte = cita.corteNombre.ifBlank { cita.servicioNombre.ifBlank { "Servicio realizado" } }
            val servicio = cita.servicioNombre
                .takeIf { it.isNotBlank() && !it.equals(corte, ignoreCase = true) }
                ?.let { " · $it" }
                .orEmpty()
            Text(
                "• ${cita.fecha} · ${horaParaMostrar(cita.horaVisible, cita.hora)} · ${cita.estado.uppercase()}\n  $corte$servicio",
                color = PumaPalette.Muted,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun BusinessCard(titulo: String, detalle: String) {
    Column(Modifier.fillMaxWidth().background(PumaPalette.Surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
        Text(titulo, color = PumaPalette.Text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(detalle, color = PumaPalette.Accent, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun EmptyBusiness(texto: String) {
    Text(texto, color = PumaPalette.Muted, modifier = Modifier.padding(24.dp))
}
