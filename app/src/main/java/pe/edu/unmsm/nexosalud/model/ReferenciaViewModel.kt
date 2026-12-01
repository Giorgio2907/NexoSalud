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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.ReferenciaRepository
import pe.edu.unmsm.nexosalud.data.repository.ReferenciaVista
import javax.inject.Inject

data class BorradorReferencia(
    val idDestino: Int? = null,
    val especialidad: String? = null
)

@HiltViewModel
class ReferenciaViewModel @Inject constructor(
    private val repository: ReferenciaRepository,
    authRepository: AuthRepository
) : ViewModel() {

    val sesion = authRepository.sesion

    val hospitales = repository.destinos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _borrador = MutableStateFlow(BorradorReferencia())
    val borrador: StateFlow<BorradorReferencia> = _borrador.asStateFlow()

    private val _mensaje = MutableStateFlow<MensajeUi?>(null)
    val mensaje: StateFlow<MensajeUi?> = _mensaje.asStateFlow()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    private val _paquete = MutableStateFlow<String?>(null)
    val paquete: StateFlow<String?> = _paquete.asStateFlow()

    fun referenciasDe(idPaciente: Int): Flow<List<ReferenciaVista>> =
        repository.listarPorPaciente(idPaciente)

    fun elegirDestino(id: Int) {
        _borrador.update { it.copy(idDestino = id) }
    }

    fun elegirEspecialidad(especialidad: String) {
        _borrador.update { it.copy(especialidad = especialidad) }
        _mensaje.value = null
    }

    fun quitarEspecialidad() {
        _borrador.update { it.copy(especialidad = null) }
    }

    fun reiniciar() {
        _borrador.value = BorradorReferencia()
        _mensaje.value = null
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

    fun guardar(idPaciente: Int, mantenerConAlerta: Boolean, alExito: () -> Unit) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            try {
                val actual = _borrador.value
                // Si hay un solo hospital, es el destino por defecto
                val destino = actual.idDestino ?: hospitales.value.singleOrNull()?.id
                repository.registrar(idPaciente, destino, actual.especialidad, mantenerConAlerta)
                _borrador.value = BorradorReferencia()
                _mensaje.value = MensajeUi("Referencia registrada", esError = false)
                alExito()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _mensaje.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("REFERENCIA", "Error al guardar la referencia", e)
                _mensaje.value = MensajeUi("No se pudo guardar la referencia", esError = true)
            } finally {
                _guardando.value = false
            }
        }
    }

    fun verPaquete(idReferencia: Int) {
        viewModelScope.launch {
            try {
                val json = repository.paquetePara(idReferencia)
                _paquete.value = FORMATO.encodeToString(JsonElement.serializer(), json)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _mensaje.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("REFERENCIA", "Error al armar el paquete", e)
                _mensaje.value = MensajeUi("No se pudo armar el paquete", esError = true)
            }
        }
    }

    fun cerrarPaquete() {
        _paquete.value = null
    }

    private companion object {
        // prettyPrint: JSON legible, como el HttpClienteFormat de la bitácora del profesor
        val FORMATO = Json { prettyPrint = true }
    }
}