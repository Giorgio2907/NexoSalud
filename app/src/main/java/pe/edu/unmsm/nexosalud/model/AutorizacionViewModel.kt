package pe.edu.unmsm.nexosalud.model

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.edu.unmsm.nexosalud.data.repository.AutorizacionRepository
import pe.edu.unmsm.nexosalud.data.repository.AutorizacionVista
import pe.edu.unmsm.nexosalud.data.repository.ResultadoRevocacion
import javax.inject.Inject

data class BorradorAutorizacion(
    val idHospital: Int? = null,
    val dias: Int? = null,
    val consentimiento: Boolean = false
)

@HiltViewModel
class AutorizacionViewModel @Inject constructor(
    private val repository: AutorizacionRepository
) : ViewModel() {

    val hospitales = repository.hospitales.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _borrador = MutableStateFlow(BorradorAutorizacion())
    val borrador: StateFlow<BorradorAutorizacion> = _borrador.asStateFlow()

    private val _mensaje = MutableStateFlow<MensajeUi?>(null)
    val mensaje: StateFlow<MensajeUi?> = _mensaje.asStateFlow()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    private val _revocando = MutableStateFlow<Int?>(null)
    val revocando: StateFlow<Int?> = _revocando.asStateFlow()

    private val _resultadoRevocacion = MutableStateFlow<MensajeUi?>(null)
    val resultadoRevocacion: StateFlow<MensajeUi?> = _resultadoRevocacion.asStateFlow()

    // Se llama al abrir la app y al entrar al detalle de un paciente
    fun actualizarVencimientos() {
        viewModelScope.launch {
            try {
                repository.vencerCaducadas()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AUTORIZACION", "Error al actualizar vencimientos", e)
            }
        }
    }

    // Revoca una autorización y avisa al hospital
    fun revocar(idAutorizacion: Int, alExito: () -> Unit) {
        if (_revocando.value != null) return
        viewModelScope.launch {
            _revocando.value = idAutorizacion
            try {
                when (val resultado = repository.revocar(idAutorizacion)) {
                    ResultadoRevocacion.Completa -> {
                        _mensaje.value = MensajeUi("Autorización revocada", esError = false)
                        alExito()
                    }
                    is ResultadoRevocacion.SoloLocal -> {
                        // La revocación SÍ quedó guardada; lo pendiente es avisar al hospital
                        _resultadoRevocacion.value = MensajeUi(
                            "La autorización quedó revocada en el CMI, pero no se pudo avisar " +
                                "al hospital (${resultado.motivo}). Mientras no se le avise, " +
                                "podría seguir viéndola hasta que venza. Se reintentará al abrir " +
                                "la app y al entrar al detalle de un paciente",
                            esError = true
                        )
                        alExito()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _mensaje.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("AUTORIZACION", "Error al revocar", e)
                _mensaje.value = MensajeUi("No se pudo revocar la autorización", esError = true)
            } finally {
                _revocando.value = null
            }
        }
    }

    // Reintenta avisar al hospital las revocaciones que quedaron pendientes
    fun sincronizarRevocaciones() {
        viewModelScope.launch {
            try {
                repository.avisarRevocacionesPendientes()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AUTORIZACION", "Error al sincronizar revocaciones", e)
            }
        }
    }

    // Cierra el aviso con el resultado de la revocación
    fun cerrarResultadoRevocacion() {
        _resultadoRevocacion.value = null
    }

    // Devuelve las autorizaciones del paciente para mostrarlas
    fun autorizacionesDe(idPaciente: Int): Flow<List<AutorizacionVista>> =
        repository.listarPorPaciente(idPaciente)

    // Guarda en el borrador el hospital elegido
    fun elegirHospital(id: Int) {
        _borrador.update { it.copy(idHospital = id) }
    }

    // Guarda en el borrador la duración en días
    fun elegirDuracion(dias: Int) {
        _borrador.update { it.copy(dias = dias) }
        _mensaje.value = null
    }

    // Marca si el paciente dio su consentimiento
    fun marcarConsentimiento(valor: Boolean) {
        _borrador.update { it.copy(consentimiento = valor) }
        _mensaje.value = null
    }

    // El consentimiento nunca se hereda: cada autorización parte de cero
    fun reiniciar() {
        _borrador.value = BorradorAutorizacion()
        _mensaje.value = null
        _resultadoRevocacion.value = null
    }

    // Borra el mensaje después de mostrarlo
    fun mensajeMostrado() {
        _mensaje.value = null
    }

    // Registra la autorización del borrador y avisa si se guardó
    fun guardar(idPaciente: Int, alExito: () -> Unit) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            try {
                val actual = _borrador.value
                // Si hay un solo hospital, es el autorizado por defecto
                val hospital = actual.idHospital ?: hospitales.value.singleOrNull()?.id
                repository.registrar(idPaciente, hospital, actual.dias, actual.consentimiento)
                _borrador.value = BorradorAutorizacion()
                _mensaje.value = MensajeUi("Autorización registrada", esError = false)
                alExito()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _mensaje.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("AUTORIZACION", "Error al guardar la autorización", e)
                _mensaje.value = MensajeUi("No se pudo guardar la autorización", esError = true)
            } finally {
                _guardando.value = false
            }
        }
    }
}
