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
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.repository.ResumenConAlerta
import pe.edu.unmsm.nexosalud.data.repository.DiagnosticoRepository
import pe.edu.unmsm.nexosalud.data.repository.ItemNuevo
import pe.edu.unmsm.nexosalud.data.repository.ResumenRepository
import javax.inject.Inject

data class ItemBorrador(val tipo: String, val descripcion: String)

data class BorradorResumen(
    val diagnostico: DiagnosticoCie10Entity? = null,
    val items: List<ItemBorrador> = emptyList()
)

@HiltViewModel
class ResumenViewModel @Inject constructor(
    private val repository: ResumenRepository,
    diagnosticoRepository: DiagnosticoRepository
) : ViewModel() {

    val diagnosticos = diagnosticoRepository.listar().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _borrador = MutableStateFlow(BorradorResumen())
    val borrador: StateFlow<BorradorResumen> = _borrador.asStateFlow()

    private val _mensaje = MutableStateFlow<MensajeUi?>(null)
    val mensaje: StateFlow<MensajeUi?> = _mensaje.asStateFlow()

    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    // Devuelve los resúmenes del paciente con su alerta de pertinencia
    fun resumenesDe(idPaciente: Int): Flow<List<ResumenConAlerta>> =
        repository.listarPorPaciente(idPaciente)

    // Guarda en el borrador el diagnóstico CIE-10 elegido
    fun seleccionarDiagnostico(diagnostico: DiagnosticoCie10Entity) {
        _borrador.update { it.copy(diagnostico = diagnostico) }
        _mensaje.value = null
    }

    // Quita el diagnóstico del borrador
    fun quitarDiagnostico() {
        _borrador.update { it.copy(diagnostico = null) }
    }

    // Agrega un ítem (medicamento, alergia, etc.) al borrador
    fun agregarItem(tipo: String, descripcion: String) {
        _borrador.update { it.copy(items = it.items + ItemBorrador(tipo, descripcion.trim())) }
        _mensaje.value = null
    }

    // Quita del borrador el ítem en la posición indicada
    fun quitarItem(posicion: Int) {
        _borrador.update { actual ->
            actual.copy(items = actual.items.filterIndexed { i, _ -> i != posicion })
        }
    }

    // Limpia el borrador y el mensaje para empezar un resumen nuevo
    fun reiniciar() {
        _borrador.value = BorradorResumen()
        _mensaje.value = null
    }

    // Borra el mensaje después de mostrarlo
    fun mensajeMostrado() {
        _mensaje.value = null
    }

    // Registra el resumen clínico del borrador y avisa si se guardó
    fun guardar(idPaciente: Int, alExito: () -> Unit) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            try {
                val actual = _borrador.value
                repository.registrar(
                    idPaciente = idPaciente,
                    codigoCie10 = actual.diagnostico?.codigo,
                    otrosDatos = actual.items.map { ItemNuevo(it.tipo, it.descripcion) }
                )
                _borrador.value = BorradorResumen()
                _mensaje.value = MensajeUi("Resumen clínico registrado", esError = false)
                alExito()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _mensaje.value = MensajeUi(e.message ?: "Dato inválido", esError = true)
            } catch (e: Exception) {
                Log.e("RESUMEN", "Error al guardar el resumen", e)
                _mensaje.value = MensajeUi("No se pudo guardar el resumen", esError = true)
            } finally {
                _guardando.value = false
            }
        }
    }
}
