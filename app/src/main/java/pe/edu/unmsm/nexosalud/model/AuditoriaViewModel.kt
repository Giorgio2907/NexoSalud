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
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaConsultaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaVista
import pe.edu.unmsm.nexosalud.data.repository.FiltroAuditoria
import javax.inject.Inject

@HiltViewModel
class AuditoriaViewModel @Inject constructor(
    private val repository: AuditoriaConsultaRepository
) : ViewModel() {

    private val _filtro = MutableStateFlow(FiltroAuditoria())
    val filtro: StateFlow<FiltroAuditoria> = _filtro.asStateFlow()

    private val _registros = MutableStateFlow<Carga<List<AuditoriaVista>>>(Carga.Cargando)
    val registros: StateFlow<Carga<List<AuditoriaVista>>> = _registros.asStateFlow()

    private var trabajo: Job? = null

    // Cambia el filtro de día
    fun cambiarDia(valor: String) { _filtro.value = _filtro.value.copy(dia = valor) }
    // Cambia el filtro de usuario
    fun cambiarUsuario(valor: String) { _filtro.value = _filtro.value.copy(usuario = valor) }
    // Cambia el filtro de paciente
    fun cambiarPaciente(valor: String) { _filtro.value = _filtro.value.copy(paciente = valor) }

    // El resultado se aplica de inmediato: es un chip, no un texto
    fun cambiarResultado(valor: String?) {
        _filtro.value = _filtro.value.copy(resultado = valor)
        buscar()
    }

    // Quita todos los filtros y vuelve a buscar
    fun limpiarFiltros() {
        _filtro.value = FiltroAuditoria()
        buscar()
    }

    // Consulta la auditoría con los filtros actuales
    fun buscar() {
        trabajo?.cancel()
        trabajo = viewModelScope.launch {
            _registros.value = Carga.Cargando
            _registros.value = try {
                when (val r = repository.consultar(_filtro.value)) {
                    is Resultado.Exito -> Carga.Listo(r.datos)
                    is Resultado.Error -> Carga.Fallo(r.mensaje, r.denegado, r.sesionVencida)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                Carga.Fallo(e.message ?: "Dato inválido")
            } catch (e: Exception) {
                Log.e("AUDITORIA", "Error en la consulta", e)
                Carga.Fallo("No se pudo consultar la auditoría")
            }
        }
    }

    // Al cerrar sesión no debe quedar nada del usuario anterior
    fun limpiar() {
        trabajo?.cancel()
        _filtro.value = FiltroAuditoria()
        _registros.value = Carga.Cargando
    }
}
