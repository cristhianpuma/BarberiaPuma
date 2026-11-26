package com.example.barberia_puma

import android.content.Context
import androidx.work.*
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

internal fun encolarReintentoRecordatorio(context: Context, id: String, uid: String, inicio: Long, indice: Int) {
    if (inicio <= System.currentTimeMillis() || !recordatorioGuardadoCoincide(context, id, uid, inicio)) return
    val work = OneTimeWorkRequestBuilder<ClientReminderRetryWorker>()
        .setInputData(workDataOf("citaId" to id, "uid" to uid, "inicio" to inicio, "indice" to indice))
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .addTag(etiquetaRecordatorioCita(id)).build()
    WorkManager.getInstance(context).enqueueUniqueWork("recordatorio:$id:$inicio:$indice", ExistingWorkPolicy.KEEP, work)
}

class ClientReminderRetryWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val id = inputData.getString("citaId") ?: return Result.failure()
        val uid = inputData.getString("uid") ?: return Result.failure()
        val inicio = inputData.getLong("inicio", 0)
        val indice = inputData.getInt("indice", -1)
        if (indice !in 0..2 || FirebaseAuth.getInstance().currentUser?.uid != uid || inicio <= System.currentTimeMillis() ||
            !recordatorioGuardadoCoincide(applicationContext, id, uid, inicio)) return Result.success()
        val snapshot = try {
            Tasks.await(FirebaseFirestore.getInstance().collection("citas").document(id).get(Source.SERVER), 20, TimeUnit.SECONDS)
        } catch (error: ExecutionException) {
            if ((error.cause as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                cancelarRecordatorioSiCoincide(applicationContext, id, uid, inicio)
                return Result.success()
            }
            return Result.retry()
        } catch (_: TimeoutException) { return Result.retry() }
        catch (_: InterruptedException) { Thread.currentThread().interrupt(); return Result.retry() }
        procesarCitaParaRecordatorio(applicationContext, snapshot.takeIf { it.exists() }?.citaParaRecordatorio(), id, uid, inicio, indice)
        return Result.success()
    }
}
