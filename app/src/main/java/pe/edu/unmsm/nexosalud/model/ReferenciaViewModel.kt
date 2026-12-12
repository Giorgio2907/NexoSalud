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
import pe.edu.unmsm.nexosalud.data.remote.Resultado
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

    private val _enviando = MutableStateFlow<Int?>(null)
    val enviando: StateFlow<Int?> = _enviando.asStateFlow()

    private val _resultadoEnvio = MutableStateFlow<MensajeUi?>(null)
    val resultadoEnvio: StateFlow<MensajeUi?> = _resultadoEnvio.asStateFlow()

    private val _estadoServidor = MutableStateFlow<MensajeUi?>(null)
    val estadoServidor: StateFlow<MensajeUi?> = _estadoServidor.asStateFlow()

    private val _probando = MutableStateFlow(false)
    val probando: StateFlow<Boolean> = _probando.asStateFlow()

    // Devuelve las referencias del paciente para mostrarlas en pantalla
    fun referenciasDe(idPaciente: Int): Flow<List<ReferenciaVista>> =
        repository.listarPorPaciente(idPaciente)

    // Guarda en el borrador el establecimiento de destino elegido
    fun elegirDestino(id: Int) {
        _borrador.update { it.copy(idDestino = id) }
    }

    // Guarda en el borrador la especialidad elegida
    fun elegirEspecialidad(especialidad: String) {
        _borrador.update { it.copy(especialidad = especialidad) }
        _mensaje.value = null
    }

    // Quita la especialidad del borrador
    fun quitarEspecialidad() {
        _borrador.update { it.copy(especialidad = null) }
    }

    // Limpia el borrador y el mensaje para empezar una referencia nueva
    fun reiniciar() {
        _borrador.value = BorradorReferencia()
        _mensaje.value = null
    }

    // Borra el mensaje después de mostrarlo
    fun mensajeMostrado() {
        _mensaje.value = null
    }

    // Registra la referencia del borrador y avisa si se guardó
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

    // Arma el paquete FHIR de la referencia para verlo en pantalla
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

    // Cierra la vista del paquete FHIR
    fun cerrarPaquete() {
        _paquete.value = null
    }

    // Envía la referencia al servidor del hospital y guarda el resultado
    fun enviar(idReferencia: Int) {
        if (_enviando.value != null) return
        viewModelScope.launch {
            _enviando.value = idReferencia
            try {
                _resultadoEnvio.value = when (val r = repository.enviar(idReferencia)) {
                    is Resultado.Exito -> MensajeUi(
                        "Referencia enviada al hospital (registro ${r.datos.idServidor})",
                        esError = false
                    )
                    is Resultado.Error -> MensajeUi(r.mensaje, esError = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _resultadoEnvio.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("REFERENCIA", "Error al enviar", e)
                _resultadoEnvio.value = MensajeUi("No se pudo enviar la referencia", esError = true)
            } finally {
                _enviando.value = null
            }
        }
    }

    // Cierra el aviso con el resultado del envío
    fun cerrarResultadoEnvio() {
        _resultadoEnvio.value = null
    }

    // Guarda la dirección del servidor del hospital
    fun guardarDireccion(idHospital: Int, direccion: String) {
        viewModelScope.launch {
            try {
                repository.guardarDireccion(idHospital, direccion)
                _estadoServidor.value = MensajeUi("Dirección guardada", esError = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _estadoServidor.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            }
        }
    }

    // Prueba la conexión con el servidor del hospital
    fun probarConexion(direccion: String) {
        if (_probando.value) return
        viewModelScope.launch {
            _probando.value = true
            try {
                _estadoServidor.value = when (val r = repository.probarConexion(direccion)) {
                    is Resultado.Exito -> MensajeUi("Conexión correcta con el hospital", esError = false)
                    is Resultado.Error -> MensajeUi(r.mensaje, esError = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _estadoServidor.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } finally {
                _probando.value = false
            }
        }
    }

    // Borra el estado de la prueba de conexión
    fun limpiarEstadoServidor() {
        _estadoServidor.value = null
    }

    private companion object {
        // prettyPrint: JSON legible, como el HttpClienteFormat de la bitácora del profesor
        val FORMATO = Json { prettyPrint = true }
    }
}