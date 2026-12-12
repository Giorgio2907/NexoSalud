package pe.edu.unmsm.nexosalud.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

// Semana 15: programa, ejecuta y cancela VencimientoWorker con WorkManager
object SegundoPlano {
    const val TRABAJO_PERIODICO = "vencimiento-autorizaciones"
    const val TRABAJO_MANUAL = "vencimiento-autorizaciones-ahora"

    const val CLAVE_ORIGEN = "origen"
    const val CLAVE_VENCIDAS = "vencidas"
    const val ORIGEN_PERIODICO = "revisión periódica"
    const val ORIGEN_MANUAL = "revisión manual"

    // 15 minutos es el mínimo que acepta WorkManager; Android puede demorarlo más
    // según la batería y la carga del equipo
    const val INTERVALO_MINUTOS = 15L

    // KEEP: al abrir la app no se reinicia el reloj de un trabajo que ya estaba programado.
    // UPDATE: se usa al reactivarlo desde la tarjeta de Inicio.
    fun programar(
        context: Context,
        politica: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.KEEP
    ) {
        val trabajo = PeriodicWorkRequestBuilder<VencimientoWorker>(INTERVALO_MINUTOS, TimeUnit.MINUTES)
            .setInputData(workDataOf(CLAVE_ORIGEN to ORIGEN_PERIODICO))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(TRABAJO_PERIODICO, politica, trabajo)
    }

    // Una sola ejecución inmediata, para no esperar 15 minutos en una demostración
    fun revisarAhora(context: Context) {
        val trabajo = OneTimeWorkRequestBuilder<VencimientoWorker>()
            .setInputData(workDataOf(CLAVE_ORIGEN to ORIGEN_MANUAL))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(TRABAJO_MANUAL, ExistingWorkPolicy.REPLACE, trabajo)
    }

    // Cancela la revisión periódica en segundo plano
    fun detener(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(TRABAJO_PERIODICO)
    }
}
