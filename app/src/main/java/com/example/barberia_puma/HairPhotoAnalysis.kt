package com.example.barberia_puma

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

internal class HairPhotoAnalyzer : AutoCloseable {
    // Contour mode only returns the prominent face: a separate detector checks the real face count.
    private val presencia = FaceDetection.getClient(FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL).setMinFaceSize(0.1f).build())
    private val contornos = FaceDetection.getClient(FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
        .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL).build())

    private suspend fun rostroUnico(bitmap: Bitmap): Face {
        require(bitmap.width >= 360 && bitmap.height >= 360 && maxOf(bitmap.width, bitmap.height) >= 480) { "La imagen es pequeña. Repite la foto con mayor resolución." }
        val rostros = presencia.process(InputImage.fromBitmap(bitmap, 0)).esperarFoto()
        require(rostros.size == 1) { if (rostros.isEmpty()) "No se detectó un rostro. Usa buena luz y vuelve a tomar la foto." else "Debe aparecer una sola persona en la fotografía." }
        return rostros.single().also {
            require(it.boundingBox.width() >= 200 && it.boundingBox.height() >= 200) { "Acerca el rostro: se necesita más detalle para medirlo." }
            require(it.boundingBox.left >= 0 && it.boundingBox.top >= 0 && it.boundingBox.right <= bitmap.width && it.boundingBox.bottom <= bitmap.height) { "El rostro está recortado. Incluye la frente y el mentón completos." }
        }
    }

    suspend fun frontal(bitmap: Bitmap): ResultadoFrente {
        val rostro = rostroUnico(bitmap)
        require(abs(rostro.headEulerAngleY) <= 12 && abs(rostro.headEulerAngleX) <= 12 && abs(rostro.headEulerAngleZ) <= 10) { "Mira de frente, sin levantar ni inclinar la cabeza." }
        val face = contornos.process(InputImage.fromBitmap(bitmap, 0)).esperarFoto().singleOrNull()
            ?: error("No se pudo medir el contorno. Repite la foto frontal.")
        val ojoA = face.getLandmark(FaceLandmark.LEFT_EYE)?.position?.let { PuntoFacial(it.x.toDouble(), it.y.toDouble()) }
        val ojoB = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position?.let { PuntoFacial(it.x.toDouble(), it.y.toDouble()) }
        require(ojoA != null && ojoB != null) { "No se ven ambos ojos con claridad. Repite la foto frontal." }
        val medidas = medirContornoFrontal(face.getContour(FaceContour.FACE)?.points.orEmpty().map { PuntoFacial(it.x.toDouble(), it.y.toDouble()) }, ojoA, ojoB)
            ?: error("No hay suficientes puntos del contorno. Descubre el rostro y repite la foto.")
        return ResultadoFrente(formaFacialAproximada(medidas) ?: error("No se pudieron estimar las proporciones. Repite la foto."), medidas)
    }

    suspend fun lateral(bitmap: Bitmap): MedidasLateral {
        val face = rostroUnico(bitmap)
        require(abs(face.headEulerAngleY) in 35f..55f && abs(face.headEulerAngleX) <= 15 && abs(face.headEulerAngleZ) <= 10) { "Gira hacia un lado aproximadamente 45°, sin inclinar la cabeza. No es necesario llegar a 90°." }
        val derecha = face.headEulerAngleY > 0
        fun punto(tipo: Int) = face.getLandmark(tipo)?.position?.let { PuntoFacial(it.x.toDouble(), it.y.toDouble()) }
        val ojo = punto(if (derecha) FaceLandmark.RIGHT_EYE else FaceLandmark.LEFT_EYE)
        val boca = punto(if (derecha) FaceLandmark.MOUTH_RIGHT else FaceLandmark.MOUTH_LEFT)
        val nariz = punto(FaceLandmark.NOSE_BASE)
        require(ojo != null && boca != null && nariz != null) { "No se distinguen ojo, nariz y boca. Usa buena luz y gira un poco menos." }
        return medirRelieveLateral(ojo, nariz, boca, face.headEulerAngleY.toDouble())
            ?: error("La toma lateral no permite medir los puntos visibles. Repite la foto.")
    }

    override fun close() { presencia.close(); contornos.close() }
}

private suspend fun <T> Task<T>.esperarFoto(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
    addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}
