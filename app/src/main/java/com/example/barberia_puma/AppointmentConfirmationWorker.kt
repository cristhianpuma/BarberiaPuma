package com.example.barberia_puma

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private fun nombreRevision(uid: String, citaId: String) = "confirmacion-cita:$uid:$citaId"

internal fun programarRevisionDeCita(context: Context, uid: String, citaId: String) {
    if (uid.isBlank() || citaId.isBlank()) return
    val trabajo = PeriodicWorkRequestBuilder<AppointmentConfirmationWorker>(15, TimeUnit.MINUTES)
        .setInputData(workDataOf("uid" to uid, "citaId" to citaId))
        .setInitialDelay(15, TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(context)
        .enqueueUniquePeriodicWork(nombreRevision(uid, citaId), ExistingPeriodicWorkPolicy.KEEP, trabajo)
}

internal fun cancelarRevisionDeCita(context: Context, uid: String, citaId: String) =
    WorkManager.getInstance(context).cancelUniqueWork(nombreRevision(uid, citaId))

class AppointmentConfirmationWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val uid = inputData.getString("uid") ?: return Result.failure()
        val citaId = inputData.getString("citaId") ?: return Result.failure()
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser?.uid != uid) return terminar(uid, citaId)

        val documento = try {
            val consulta = FirebaseFirestore.getInstance().collection("citas")
                .document(citaId).get(Source.SERVER)
            Tasks.await(consulta, 20, TimeUnit.SECONDS)
        } catch (error: ExecutionException) {
            val causa = error.cause as? FirebaseFirestoreException
            if (causa?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                cancelarRecordatoriosCita(applicationContext, citaId)
                return terminar(uid, citaId)
            }
            return Result.retry()
        } catch (_: TimeoutException) {
            return Result.retry()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            return Result.retry()
        }

        if (!documento.exists() || auth.currentUser?.uid != uid ||
            documento.getString("clienteUid") != uid) {
            cancelarRecordatoriosCita(applicationContext, citaId)
            return terminar(uid, citaId)
        }

        val fecha = documento.getString("fecha").orEmpty()
        val hora = documento.getString("hora").orEmpty()
        return when (documento.getString("estado")) {
            "pendiente" -> {
                val inicio = documento.getTimestamp("inicio")?.toDate()?.time ?: fechaHora(fecha, hora)?.time
                if (inicio != null && inicio <= System.currentTimeMillis()) terminar(uid, citaId)
                else Result.success()
            }
            "confirmada" -> {
                val cita = documento.citaParaRecordatorio()
                if (cita.inicioMillis <= System.currentTimeMillis()) {
                    cancelarRecordatoriosCita(applicationContext, citaId)
                    return terminar(uid, citaId)
                }
                programarRecordatoriosCita(applicationContext, cita)
                avisarConfirmacionDeCita(
                    applicationContext, uid, citaId,
                    documento.getString("corteNombre").orEmpty().ifBlank {
                        documento.getString("servicioNombre").orEmpty()
                    },
                    documento.getString("barberoNombre").orEmpty(),
                    fecha,
                    horaParaMostrar(documento.getString("horaVisible").orEmpty(), hora)
                )
                // Keep monitoring: the barber may reschedule/cancel while the client app is closed.
                Result.success()
            }
            else -> {
                cancelarRecordatoriosCita(applicationContext, citaId)
                terminar(uid, citaId)
            }
        }
    }

    private fun terminar(uid: String, citaId: String): Result {
        cancelarRevisionDeCita(applicationContext, uid, citaId)
        return Result.success()
    }
}

@Synchronized
internal fun avisarConfirmacionDeCita(
    context: Context,
    uid: String,
    citaId: String,
    corte: String,
    barbero: String,
    fecha: String,
    hora: String
) {
    if (FirebaseAuth.getInstance().currentUser?.uid != uid ||
        !NotificationManagerCompat.from(context).areNotificationsEnabled()) return

    val avisos = context.getSharedPreferences("confirmaciones_citas_$uid", Context.MODE_PRIVATE)
    if (avisos.getBoolean(citaId, false)) return

    mostrarNotificacionCita(
        context, "Reserva confirmada",
        "Servicio: $corte\nBarbero: $barbero\nFecha: $fecha\nHora: $hora",
        citaId.hashCode()
    )
    avisos.edit().putBoolean(citaId, true).apply()
}
