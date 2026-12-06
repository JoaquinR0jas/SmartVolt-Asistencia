package cl.smartvolt.asistencia.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

// Programa el envío de pendientes. Hay un solo trabajo con nombre fijo:
// "smartvolt-sync", con red conectada y reintento exponencial.
object ProgramadorSync {

    const val TRABAJO = "smartvolt-sync"
    private const val BACKOFF_SEGUNDOS = 30L

    fun encolar(context: Context) {
        val solicitud = OneTimeWorkRequestBuilder<SincronizacionWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                BACKOFF_SEGUNDOS,
                TimeUnit.SECONDS
            )
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            TRABAJO,
            ExistingWorkPolicy.REPLACE,
            solicitud
        )
    }
}
