package pe.edu.unmsm.nexosalud.model

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaEntity
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.ContrarreferenciaRepository
import javax.inject.Inject

@HiltViewModel
class ContrarreferenciaViewModel @Inject constructor(
    private val repository: ContrarreferenciaRepository
) : ViewModel() {

    // Por id de referencia, para mostrarla en la tarjeta de cada referencia
    val porReferencia: StateFlow<Map<Int, ContrarreferenciaEntity>> = repository.todas
        .map { lista -> lista.associateBy { it.idReferencia } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _mensaje = MutableStateFlow<MensajeUi?>(null)
    val mensaje: StateFlow<MensajeUi?> = _mensaje.asStateFlow()

    private val _ocupado = MutableStateFlow(false)
    val ocupado: StateFlow<Boolean> = _ocupado.asStateFlow()

    // silencioso: al abrir sesión se sincroniza sin mostrar avisos si no hay nada
    fun sincronizar(silencioso: Boolean = false) {
        if (_ocupado.value) return
        viewModelScope.launch {
            _ocupado.value = true
            try {
                val r = repository.sincronizar()
                val texto = when {
                    r.hospitalesConError.isNotEmpty() ->
                        "No respondió: ${r.hospitalesConError.joinToString()}. Llegaron ${r.nuevas} nuevas"
                    r.nuevas > 0 -> "Llegaron ${r.nuevas} contrarreferencias nuevas"
                    else -> "No hay contrarreferencias nuevas"
                }
                if (!silencioso || r.nuevas > 0) {
                    _mensaje.value = MensajeUi(texto, esError = r.hospitalesConError.isNotEmpty())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CONTRARREFERENCIA", "Error al sincronizar", e)
                if (!silencioso) _mensaje.value = MensajeUi("No se pudo sincronizar", esError = true)
            } finally {
                _ocupado.value = false
            }
        }
    }

    // Confirma la recepción de la contrarreferencia de una referencia
    fun confirmar(idReferencia: Int) {
        if (_ocupado.value) return
        viewModelScope.launch {
            _ocupado.value = true
            try {
                _mensaje.value = when (val r = repository.confirmar(idReferencia)) {
                    is Resultado.Exito -> MensajeUi("Recepción confirmada: la referencia quedó cerrada", esError = false)
                    is Resultado.Error -> MensajeUi(r.mensaje, esError = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _mensaje.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("CONTRARREFERENCIA", "Error al confirmar", e)
                _mensaje.value = MensajeUi("No se pudo confirmar la recepción", esError = true)
            } finally {
                _ocupado.value = false
            }
        }
    }

    // Borra el mensaje después de mostrarlo
    fun mensajeMostrado() {
        _mensaje.value = null
    }
}
