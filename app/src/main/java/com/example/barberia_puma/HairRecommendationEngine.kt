package com.example.barberia_puma

import kotlin.math.*

internal const val VERSION_REGLAS_CORTES = "puma-reglas-v3-preferencias-experimental"
internal enum class FormaFacial(val texto: String) {
    OVALADO("Ovalado"), REDONDO("Redondo"), CUADRADO("Cuadrado"), ALARGADO("Alargado"), CORAZON("Corazón")
}
internal enum class TexturaCabello(val texto: String) { LACIO("Lacio"), ONDULADO("Ondulado"), RIZADO("Rizado"), CRESPO("Crespo") }
internal enum class DensidadCabello(val texto: String) { BAJA("Baja"), MEDIA("Media"), ALTA("Alta") }
internal enum class LargoCabello(val texto: String, val nivel: Int) {
    MUY_CORTO("Menos de 2 cm", 0), CORTO("De 2 a 5 cm", 1), MEDIO("De 5 a 8 cm", 2), LARGO("Más de 8 cm", 3)
}
internal enum class PreferenciaEstilo(val texto: String) {
    CLASICO_DISCRETO("Clásico y discreto"), MODERNO("Moderno"), SIN_PREFERENCIA("Sin preferencia de estilo")
}
internal enum class PreferenciaLaterales(val texto: String) {
    CONSERVAR_CABELLO("Conservar cabello en los costados"), DESDE_UNO("Degradado suave desde n.º 1"), SIN_PREFERENCIA("Sin preferencia de laterales")
}
internal enum class PreferenciaPeinado(val texto: String) {
    NATURAL("Natural, sin raya marcada"), AL_MEDIO("Raya al medio"), AL_LADO("Peinado al lado"), SIN_PREFERENCIA("Sin preferencia de peinado")
}
internal data class DatosCabello(val textura: TexturaCabello, val densidad: DensidadCabello, val largo: LargoCabello,
    val estilo: PreferenciaEstilo = PreferenciaEstilo.SIN_PREFERENCIA,
    val laterales: PreferenciaLaterales = PreferenciaLaterales.SIN_PREFERENCIA,
    val peinado: PreferenciaPeinado = PreferenciaPeinado.SIN_PREFERENCIA)
internal data class PuntoFacial(val x: Double, val y: Double)
internal data class MedidasFrente(val altoAncho: Double, val superiorMandibula: Double, val mandibulaAncho: Double)
internal data class MedidasLateral(val giro: Double, val relieveVisible: Double)
internal data class ResultadoFrente(val forma: FormaFacial, val medidas: MedidasFrente)
internal data class CorteSugerido(val nombre: String, val explicacion: String, val puntuacion: Int, val indicaciones: String = "")
internal val CORTES_RECOMENDADOR = listOf(
    "Low Fade", "Mid Fade", "High Fade", "Taper Fade", "French Crop texturizado",
    "Buzz Cut", "Pompadour con Fade", "Side Part con Taper", "Burst Fade", "Corte clásico",
    "Corte ejecutivo clásico", "Side Part suave", "Clásico con raya al medio",
    "Clásico con laterales a tijera", "Degradado suave desde n.º 1"
)
internal val CORTES_CLASICOS_DISCRETOS = setOf("Corte clásico", "Corte ejecutivo clásico", "Side Part suave",
    "Clásico con raya al medio", "Clásico con laterales a tijera", "Degradado suave desde n.º 1")

/** Ratios come from the face contour aligned to the eye line, never the detection rectangle. */
internal fun medirContornoFrontal(contorno: List<PuntoFacial>, ojoA: PuntoFacial, ojoB: PuntoFacial): MedidasFrente? {
    if (contorno.size < 30 || (contorno + listOf(ojoA, ojoB)).any { !it.x.isFinite() || !it.y.isFinite() }) return null
    val (izquierda, derecha) = if (ojoA.x < ojoB.x) ojoA to ojoB else ojoB to ojoA
    if (hypot(derecha.x - izquierda.x, derecha.y - izquierda.y) < 20.0) return null
    val angulo = atan2(derecha.y - izquierda.y, derecha.x - izquierda.x)
    val puntos = contorno.map { PuntoFacial(it.x * cos(angulo) + it.y * sin(angulo), -it.x * sin(angulo) + it.y * cos(angulo)) }
    val ancho = puntos.maxOf { it.x } - puntos.minOf { it.x }
    val superior = puntos.minOf { it.y }
    val alto = puntos.maxOf { it.y } - superior
    if (ancho <= 0 || alto <= 0) return null
    fun anchoBanda(desde: Double, hasta: Double): Double? {
        val banda = puntos.filter { (it.y - superior) / alto in desde..hasta }
        if (banda.size < 2) return null
        return (banda.maxOf { it.x } - banda.minOf { it.x }).takeIf { it > ancho * 0.1 }
    }
    val zonaSuperior = anchoBanda(0.12, 0.34) ?: return null
    val mandibula = anchoBanda(0.68, 0.90) ?: return null
    return MedidasFrente(alto / ancho, zonaSuperior / mandibula, mandibula / ancho)
        .takeIf { it.altoAncho in 0.8..2.2 && it.superiorMandibula in 0.4..2.5 }
}

/** Initial, versioned thresholds to be calibrated with consenting expert-reviewed cases. */
internal fun formaFacialAproximada(m: MedidasFrente): FormaFacial? {
    if (!m.altoAncho.isFinite() || !m.superiorMandibula.isFinite() || !m.mandibulaAncho.isFinite() ||
        m.altoAncho !in 0.8..2.2 || m.superiorMandibula !in 0.4..2.5 || m.mandibulaAncho !in 0.1..1.0) return null
    return when {
        m.altoAncho >= 1.52 -> FormaFacial.ALARGADO
        m.superiorMandibula > 1.16 -> FormaFacial.CORAZON
        m.mandibulaAncho >= 0.76 && m.altoAncho <= 1.38 -> FormaFacial.CUADRADO
        m.altoAncho <= 1.25 -> FormaFacial.REDONDO
        else -> FormaFacial.OVALADO
    }
}

/** A dimensionless 2D feature for expert review, not a cranial/3D classification. */
internal fun medirRelieveLateral(ojo: PuntoFacial, nariz: PuntoFacial, boca: PuntoFacial, giro: Double): MedidasLateral? {
    if (abs(giro) !in 35.0..55.0 || listOf(ojo, nariz, boca).any { !it.x.isFinite() || !it.y.isFinite() }) return null
    val dx = boca.x - ojo.x
    val dy = boca.y - ojo.y
    val distancia2 = dx * dx + dy * dy
    if (distancia2 < 400) return null
    val relieve = abs(dx * (nariz.y - ojo.y) - dy * (nariz.x - ojo.x)) / distancia2
    return MedidasLateral(giro, relieve).takeIf { relieve.isFinite() && relieve in 0.0..2.0 }
}

/** Transparent starting rules. No learned weights, accuracy claims or invented confidence. */
internal fun sugerirCortes(forma: FormaFacial, cabello: DatosCabello): List<CorteSugerido> {
    val pideSuave = cabello.estilo == PreferenciaEstilo.CLASICO_DISCRETO || cabello.laterales != PreferenciaLaterales.SIN_PREFERENCIA || cabello.peinado == PreferenciaPeinado.AL_MEDIO
    val prioridades = if (pideSuave) when (forma) {
        FormaFacial.OVALADO -> listOf("Corte clásico", "Corte ejecutivo clásico", "Clásico con laterales a tijera", "Side Part suave")
        FormaFacial.REDONDO -> listOf("Corte ejecutivo clásico", "Clásico con laterales a tijera", "Corte clásico", "Clásico con raya al medio")
        FormaFacial.CUADRADO -> listOf("Clásico con laterales a tijera", "Corte clásico", "Corte ejecutivo clásico", "Side Part suave")
        FormaFacial.ALARGADO -> listOf("Clásico con raya al medio", "Clásico con laterales a tijera", "Corte clásico", "Side Part suave")
        FormaFacial.CORAZON -> listOf("Clásico con laterales a tijera", "Clásico con raya al medio", "Corte clásico", "Corte ejecutivo clásico")
    } else when (forma) {
        FormaFacial.REDONDO -> listOf("Pompadour con Fade", "High Fade", "Taper Fade", "Mid Fade")
        FormaFacial.CUADRADO -> listOf("Buzz Cut", "High Fade", "French Crop texturizado", "Taper Fade")
        FormaFacial.ALARGADO -> listOf("French Crop texturizado", "Side Part con Taper", "Low Fade", "Corte clásico")
        FormaFacial.CORAZON -> listOf("Taper Fade", "Side Part con Taper", "Low Fade", "Corte clásico")
        FormaFacial.OVALADO -> listOf("Mid Fade", "Corte clásico", "Taper Fade", "Low Fade")
    }
    return CORTES_RECOMENDADOR.mapNotNull { nombre ->
        if (cabello.peinado == PreferenciaPeinado.AL_MEDIO &&
            (cabello.largo.nivel < 2 || nombre !in setOf("Clásico con raya al medio", "Corte clásico", "Clásico con laterales a tijera", "Degradado suave desde n.º 1"))) return@mapNotNull null
        if (cabello.peinado == PreferenciaPeinado.AL_LADO && nombre == "Clásico con raya al medio") return@mapNotNull null
        if (cabello.peinado == PreferenciaPeinado.NATURAL && nombre in setOf("Clásico con raya al medio", "Side Part suave", "Side Part con Taper", "Corte ejecutivo clásico")) return@mapNotNull null
        if (pideSuave && nombre !in CORTES_CLASICOS_DISCRETOS) return@mapNotNull null
        if (cabello.laterales == PreferenciaLaterales.CONSERVAR_CABELLO && nombre == "Degradado suave desde n.º 1") return@mapNotNull null
        val nivelMinimo = when (nombre) {
            "Pompadour con Fade", "Clásico con raya al medio" -> 2
            "Side Part con Taper", "Corte clásico", "French Crop texturizado", "Burst Fade",
            "Corte ejecutivo clásico", "Side Part suave", "Clásico con laterales a tijera" -> 1
            else -> 0
        }
        if (cabello.largo.nivel < nivelMinimo) return@mapNotNull null
        var puntos = prioridades.indexOf(nombre).let { if (it < 0) 0 else 8 - it * 2 }
        val razones = mutableListOf<String>()
        if (pideSuave) {
            puntos += 12
            razones += "respeta la preferencia por un acabado clásico o laterales suaves"
        }
        if (cabello.laterales == PreferenciaLaterales.DESDE_UNO && nombre == "Degradado suave desde n.º 1") {
            puntos += 30; razones += "coincide con el degradado desde n.º 1 solicitado"
        }
        if (cabello.peinado == PreferenciaPeinado.AL_MEDIO && nombre == "Clásico con raya al medio") {
            puntos += 40; razones += "coincide con la raya al medio que prefiere el cliente"
        }
        if (cabello.peinado == PreferenciaPeinado.AL_LADO && nombre in setOf("Side Part suave", "Side Part con Taper", "Corte ejecutivo clásico")) {
            puntos += 15; razones += "coincide con el peinado al lado solicitado"
        }
        if (nombre in prioridades) razones += "la regla de proporciones para rostro ${forma.texto.lowercase()} lo incluye entre sus opciones"
        if (cabello.textura in setOf(TexturaCabello.RIZADO, TexturaCabello.CRESPO) && nombre in setOf("Burst Fade", "Taper Fade", "Low Fade")) {
            puntos += 4; razones += "permite conservar la textura ${cabello.textura.texto.lowercase()} indicada"
        }
        if (cabello.textura in setOf(TexturaCabello.LACIO, TexturaCabello.ONDULADO) && nombre in setOf("Side Part con Taper", "French Crop texturizado", "Corte clásico", "Side Part suave", "Clásico con raya al medio")) {
            puntos += 2; razones += "se contempla para el cabello ${cabello.textura.texto.lowercase()} indicado"
        }
        if (cabello.densidad == DensidadCabello.BAJA) {
            if (nombre == "Pompadour con Fade") puntos -= 6
            if (nombre in setOf("Buzz Cut", "French Crop texturizado", "Corte clásico")) {
                puntos += 3; razones += "la regla evita depender de mucho volumen con la densidad baja indicada"
            }
        }
        if (cabello.largo == LargoCabello.MUY_CORTO && nombre == "Buzz Cut") { puntos += 5; razones += "es compatible con la longitud menor de 2 cm indicada" }
        if (razones.isEmpty()) razones += "es una alternativa compatible con la longitud indicada"
        val acabado = when {
            cabello.laterales == PreferenciaLaterales.DESDE_UNO || nombre == "Degradado suave desde n.º 1" ->
                "Iniciar el degradado en n.º 1, sin bajar a cero ni a piel. El barbero confirma la medida de su máquina y la longitud disponible. Mantener una transición baja y gradual, conectada con la parte superior, sin una línea o escalón marcado."
            cabello.laterales == PreferenciaLaterales.CONSERVAR_CABELLO || pideSuave ->
                "Conservar cabello y volumen natural en los costados; trabajar a tijera y peine según el largo acordado. Sin rasurar a piel. Conectar de forma gradual con la parte superior y revisar el peso lateral para evitar un escalón o efecto casco."
            else -> ""
        }
        val peinado = when {
            nombre == "Clásico con raya al medio" || cabello.peinado == PreferenciaPeinado.AL_MEDIO -> " Repartir el peinado desde el centro, sin imponer una raya lateral; confirmar que el largo y la caída del cabello lo permiten."
            cabello.peinado == PreferenciaPeinado.NATURAL -> " Respetar la caída natural, sin marcar una raya al lado ni al medio."
            cabello.peinado == PreferenciaPeinado.AL_LADO -> " Acordar con el cliente hacia qué lado peinar, sin imponer el sentido de la raya."
            else -> ""
        }
        CorteSugerido(nombre, "Sugerencia orientativa: ${razones.joinToString("; ")}. El barbero confirma el acabado tras revisar también la foto lateral.", puntos, acabado + peinado)
    }.sortedByDescending { it.puntuacion }.take(3)
}
