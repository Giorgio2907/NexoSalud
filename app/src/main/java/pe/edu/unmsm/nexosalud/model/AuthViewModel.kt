package pe.edu.unmsm.nexosalud.model

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.EstadoSesionServidor
import pe.edu.unmsm.nexosalud.data.repository.SesionServidorRepository
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repository: AuthRepository,
    private val sesionServidor: SesionServidorRepository
) : ViewModel() {

    val sesion: StateFlow<Sesion?> = repository.sesion
    val estadoServidor: StateFlow<EstadoSesionServidor> = sesionServidor.estado

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // Inicia sesión con usuario y clave
    fun iniciarSesion(usuario: String, clave: String) {
        if (_cargando.value) return
        viewModelScope.launch {
            _cargando.value = true
            _error.value = null
            try {
                val abierta = repository.iniciarSesion(usuario, clave)
                // Con esa misma clave se abre sesión en el servidor, sin esperar:
                // si el servidor está apagado, la app sigue funcionando localmente
                launch { sesionServidor.abrir(abierta, usuario, clave) }
            } catch (e: IllegalArgumentException) {
                _error.value = e.message
            } finally {
                _cargando.value = false
            }
        }
    }

    // Borra el mensaje de error
    fun limpiarError() {
        _error.value = null
    }

    // Cierra la sesión local y la del servidor
    fun cerrarSesion() {
        val actual = repository.sesion.value
        repository.cerrarSesion()
        viewModelScope.launch { sesionServidor.cerrar(actual) }
    }
}
