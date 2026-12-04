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

@HiltViewModel
class RecibidasViewModel @Inject constructor(
    private val repository: RecibidasRepository
) : ViewModel() {

    private val _lista = MutableStateFlow<Carga<List<ReferenciaResponse>>>(Carga.Cargando)
    val lista: StateFlow<Carga<List<ReferenciaResponse>>> = _lista.asStateFlow()

    private val _detalle = MutableStateFlow<Carga<DetalleRecibido>>(Carga.Cargando)
    val detalle: StateFlow<Carga<DetalleRecibido>> = _detalle.asStateFlow()

    private var trabajoLista: Job? = null
    private var trabajoDetalle: Job? = null

    fun cargar() {
        trabajoLista?.cancel()   // si ya había una consulta en curso, se descarta
        trabajoLista = viewModelScope.launch {
            _lista.value = Carga.Cargando
            _lista.value = ejecutar { repository.listar() }
        }
    }

    fun abrir(id: Int) {
        trabajoDetalle?.cancel()
        trabajoDetalle = viewModelScope.launch {
            _detalle.value = Carga.Cargando
            _detalle.value = ejecutar { repository.abrir(id) }
        }
    }

    // Al cerrar sesión no debe quedar nada del usuario anterior
    fun limpiar() {
        trabajoLista?.cancel()
        trabajoDetalle?.cancel()
        _lista.value = Carga.Cargando
        _detalle.value = Carga.Cargando
    }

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
