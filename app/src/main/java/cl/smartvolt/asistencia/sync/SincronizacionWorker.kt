package cl.smartvolt.asistencia.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cl.smartvolt.asistencia.datos.Contenedor

// Envía los usuarios saneados, las marcas, los intentos fallidos y las
// solicitudes pendientes al backend opcional. Si no hay servidor, falla la red
// o el backend responde mal, los datos siguen en Room y WorkManager reintenta
// con backoff.
class SincronizacionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        Contenedor.iniciar(applicationContext)
        val resultado = Contenedor.repositorio.sincronizarPendientes()
        return when {
            !resultado.configurado -> Result.success()
            resultado.exito -> Result.success()
            else -> Result.retry()
        }
    }
}
