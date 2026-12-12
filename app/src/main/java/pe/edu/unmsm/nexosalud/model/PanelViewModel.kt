package pe.edu.unmsm.nexosalud.model

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoEntity
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.IndicadoresCalculados
import pe.edu.unmsm.nexosalud.data.repository.MedicionManual
import pe.edu.unmsm.nexosalud.data.repository.PanelRepository
import javax.inject.Inject

// RF15: el panel comparativo de la línea base y el piloto (solo CMI, decisión D3)
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PanelViewModel @Inject constructor(
    private val repository: PanelRepository,
    auth: AuthRepository
) : ViewModel() {

    val lineaBase: StateFlow<MedicionProcesoEntity?> = auth.sesion
        .flatMapLatest { s ->
            if (s?.esCmi == true) repository.lineaBase(s.idEstablecimiento) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val ultimoCorte: StateFlow<MedicionProcesoEntity?> = auth.sesion
        .flatMapLatest { s ->
            if (s?.esCmi == true) repository.ultimoCorte(s.idEstablecimiento) else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // El cálculo actual, sin guardar
    private val _enVivo = MutableStateFlow<Carga<IndicadoresCalculados>>(Carga.Cargando)
    val enVivo: StateFlow<Carga<IndicadoresCalculados>> = _enVivo.asStateFlow()

    private val _mensaje = MutableStateFlow<MensajeUi?>(null)
    val mensaje: StateFlow<MensajeUi?> = _mensaje.asStateFlow()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    private var trabajo: Job? = null

    // Recalcula los indicadores del panel con los datos actuales
    fun actualizar() {
        trabajo?.cancel()
        trabajo = viewModelScope.launch {
            _enVivo.value = Carga.Cargando
            _enVivo.value = try {
                Carga.Listo(repository.calcular())
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                Carga.Fallo(e.message ?: "Dato inválido")
            } catch (e: Exception) {
                Log.e("PANEL", "Error al calcular los indicadores", e)
                Carga.Fallo("No se pudieron calcular los indicadores")
            }
        }
    }

    // alGuardar se llama solo si se guardó, para cerrar el diálogo
    fun guardarCorte(examenes: String, pasos: String, tiempo: String, alGuardar: () -> Unit) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            try {
                repository.guardarCorte(MedicionManual.leer(examenes, pasos, tiempo))
                _mensaje.value = MensajeUi("Corte del piloto guardado", esError = false)
                alGuardar()
                actualizar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _mensaje.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("PANEL", "Error al guardar el corte", e)
                _mensaje.value = MensajeUi("No se pudo guardar el corte", esError = true)
            } finally {
                _guardando.value = false
            }
        }
    }

    // Borra el mensaje después de mostrarlo
    fun mensajeMostrado() {
        _mensaje.value = null
    }

    // Al cerrar sesión no debe quedar nada del usuario anterior
    fun limpiar() {
        trabajo?.cancel()
        _enVivo.value = Carga.Cargando
        _mensaje.value = null
    }
}
