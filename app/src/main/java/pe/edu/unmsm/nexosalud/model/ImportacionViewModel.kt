package pe.edu.unmsm.nexosalud.model

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pe.edu.unmsm.nexosalud.data.repository.ImportacionRepository
import pe.edu.unmsm.nexosalud.data.repository.ResumenImportacion
import javax.inject.Inject

// RF17: carga del CSV de validación. Nulo = todavía no se cargó nada.
@HiltViewModel
class ImportacionViewModel @Inject constructor(
    private val repository: ImportacionRepository
) : ViewModel() {

    private val _estado = MutableStateFlow<Carga<ResumenImportacion>?>(null)
    val estado: StateFlow<Carga<ResumenImportacion>?> = _estado.asStateFlow()

    // Importa el archivo CSV elegido y muestra el resultado
    fun importar(uri: Uri) {
        if (_estado.value == Carga.Cargando) return
        viewModelScope.launch {
            _estado.value = Carga.Cargando
            _estado.value = try {
                Carga.Listo(repository.importar(uri))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                Carga.Fallo(e.message ?: "Archivo no válido")
            } catch (e: Exception) {
                Log.e("IMPORTACION", "Error al cargar el CSV", e)
                Carga.Fallo("No se pudo leer el archivo")
            }
        }
    }

    // Al cerrar sesión no debe quedar el resultado de la carga anterior
    fun limpiar() {
        _estado.value = null
    }
}
