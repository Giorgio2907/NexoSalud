package pe.edu.unmsm.nexosalud.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import pe.edu.unmsm.nexosalud.data.repository.VencimientoAutomatico

// Semana 15: proceso en segundo plano con WorkManager. Es un CoroutineWorker, así que doWork
// es suspend y llama a Room sin runBlocking. No usa el token del servidor (vive solo en
// memoria, M1): todo lo que hace es local y por eso funciona con la app cerrada.
class VencimientoWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    // WorkManager crea el worker por su cuenta: las dependencias se piden a Hilt con un
    // EntryPoint, así se usa la misma base de datos que el resto de la app.
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencias {
        // Entrega el caso de uso que vence las autorizaciones
        fun vencimientoAutomatico(): VencimientoAutomatico
    }

    // Trabajo en segundo plano: vence las autorizaciones caducadas
    override suspend fun doWork(): Result {
        // El valor que se pasó con setInputData al programar el trabajo
        val origen = inputData.getString(SegundoPlano.CLAVE_ORIGEN) ?: SegundoPlano.ORIGEN_PERIODICO
        return try {
            val vencidas = EntryPointAccessors
                .fromApplication(applicationContext, Dependencias::class.java)
                .vencimientoAutomatico()
                .ejecutar(origen)
            Log.i(TAG, "Revisión de vencimientos ($origen): $vencidas vencidas")
            Result.success(workDataOf(SegundoPlano.CLAVE_VENCIDAS to vencidas))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error al revisar los vencimientos", e)
            Result.retry()
        }
    }

    private companion object {
        const val TAG = "SEGUNDO_PLANO"
    }
}
