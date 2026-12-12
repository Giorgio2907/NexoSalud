package pe.edu.unmsm.nexosalud.model

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaResponse
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.DetalleRecibido
import pe.edu.unmsm.nexosalud.data.repository.RecibidasRepository
import javax.inject.Inject

// El formulario de la contrarreferencia en el detalle
data class EstadoContrarreferencia(
    val texto: String = "",
    val enviando: Boolean = false,
    val error: String? = null,
    val exito: String? = null
)

@HiltViewModel
class RecibidasViewModel @Inject constructor(
    private val repository: RecibidasRepository
) : ViewModel() {

    private val _lista = MutableStateFlow<Carga<List<ReferenciaResponse>>>(Carga.Cargando)
    val lista: StateFlow<Carga<List<ReferenciaResponse>>> = _lista.asStateFlow()

    private val _detalle = MutableStateFlow<Carga<DetalleRecibido>>(Carga.Cargando)
    val detalle: StateFlow<Carga<DetalleRecibido>> = _detalle.asStateFlow()

    private val _contra = MutableStateFlow(EstadoContrarreferencia())
    val contrarreferencia: StateFlow<EstadoContrarreferencia> = _contra.asStateFlow()

    private var trabajoLista: Job? = null
    private var trabajoDetalle: Job? = null

    // Descarga del servidor la lista de referencias recibidas
    fun cargar() {
        trabajoLista?.cancel()   // si ya había una consulta en curso, se descarta
        trabajoLista = viewModelScope.launch {
            _lista.value = Carga.Cargando
            _lista.value = ejecutar { repository.listar() }
        }
    }

    // Descarga el detalle de una referencia recibida
    fun abrir(id: Int) {
        trabajoDetalle?.cancel()
        trabajoDetalle = viewModelScope.launch {
            _detalle.value = Carga.Cargando
            _detalle.value = ejecutar { repository.abrir(id) }
        }
    }

    // Actualiza el texto de las indicaciones de la contrarreferencia
    fun cambiarIndicaciones(valor: String) {
        _contra.value = _contra.value.copy(texto = valor.take(1000), error = null, exito = null)
    }

    // Envía la contrarreferencia de una referencia al servidor
    fun enviarContrarreferencia(idServidor: Int) {
        if (_contra.value.enviando) return
        viewModelScope.launch {
            _contra.value = _contra.value.copy(enviando = true, error = null, exito = null)
            _contra.value = try {
                when (val r = repository.enviarContrarreferencia(idServidor, _contra.value.texto)) {
                    is Resultado.Exito -> {
                        abrir(idServidor)   // se vuelve a leer para mostrar el nuevo estado
                        EstadoContrarreferencia(exito = r.datos.mensaje)
                    }
                    is Resultado.Error -> _contra.value.copy(enviando = false, error = r.mensaje)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _contra.value.copy(enviando = false, error = e.message)
            } catch (e: Exception) {
                Log.e("RECIBIDAS", "Error al enviar la contrarreferencia", e)
                _contra.value.copy(enviando = false, error = "No se pudo enviar la contrarreferencia")
            }
        }
    }

    // Al abrir otra referencia, el formulario empieza vacío
    fun reiniciarContrarreferencia() {
        _contra.value = EstadoContrarreferencia()
    }

    // Al cerrar sesión no debe quedar nada del usuario anterior
    fun limpiar() {
        _contra.value = EstadoContrarreferencia()
        trabajoLista?.cancel()
        trabajoDetalle?.cancel()
        _lista.value = Carga.Cargando
        _detalle.value = Carga.Cargando
    }

    // Ejecuta una llamada al servidor y la convierte en estado de carga
    private suspend fun <T> ejecutar(bloque: suspend () -> Resultado<T>): Carga<T> =
        try {
            when (val r = bloque()) {
                is Resultado.Exito -> Carga.Listo(r.datos)
                is Resultado.Error -> Carga.Fallo(r.mensaje, r.denegado, r.sesionVencida)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalArgumentException) {
            Carga.Fallo(e.message ?: "Dato inválido")
        } catch (e: Exception) {
            Log.e("RECIBIDAS", "Error en la consulta", e)
            Carga.Fallo("No se pudo completar la consulta")
        }
}
