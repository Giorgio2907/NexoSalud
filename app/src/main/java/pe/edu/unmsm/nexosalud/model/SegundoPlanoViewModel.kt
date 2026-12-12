package pe.edu.unmsm.nexosalud.model

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import pe.edu.unmsm.nexosalud.worker.SegundoPlano
import javax.inject.Inject

// Lo que muestra la tarjeta de Inicio sobre el trabajo en segundo plano
data class EstadoSegundoPlano(
    val activo: Boolean = false,
    val proximaRevision: Long? = null,
    val revisando: Boolean = false,
    // Resultado de la última "Revisar ahora": cuántas venció. Nulo si no hubo ninguna.
    val vencidasUltimaRevision: Int? = null
)

// Semana 15: la pantalla observa el estado del trabajo con getWorkInfosForUniqueWorkFlow
@HiltViewModel
class SegundoPlanoViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val workManager = WorkManager.getInstance(context)

    val estado: StateFlow<EstadoSegundoPlano> = combine(
        workManager.getWorkInfosForUniqueWorkFlow(SegundoPlano.TRABAJO_PERIODICO),
        workManager.getWorkInfosForUniqueWorkFlow(SegundoPlano.TRABAJO_MANUAL)
    ) { periodico, manual ->
        val trabajo = periodico.firstOrNull { !it.state.isFinished }
        val ultimaManual = manual.firstOrNull()
        EstadoSegundoPlano(
            activo = trabajo != null,
            proximaRevision = trabajo?.nextScheduleTimeMillis?.takeIf { it != Long.MAX_VALUE },
            revisando = ultimaManual?.state == WorkInfo.State.ENQUEUED ||
                ultimaManual?.state == WorkInfo.State.RUNNING,
            vencidasUltimaRevision = ultimaManual
                ?.takeIf { it.state == WorkInfo.State.SUCCEEDED }
                ?.outputData?.getInt(SegundoPlano.CLAVE_VENCIDAS, 0)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoSegundoPlano())

    // "Iniciar WorkManager" de la clase: UPDATE reemplaza la programación anterior
    fun activar() = SegundoPlano.programar(context, ExistingPeriodicWorkPolicy.UPDATE)

    // "Cancelar Worker" de la clase
    fun detener() = SegundoPlano.detener(context)

    // Lanza ahora una revisión de vencimientos
    fun revisarAhora() = SegundoPlano.revisarAhora(context)
}
