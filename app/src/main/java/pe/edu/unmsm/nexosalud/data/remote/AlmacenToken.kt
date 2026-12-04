package pe.edu.unmsm.nexosalud.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class TokenServidor(
    val valor: String,
    val expiraEnEpoch: Long,
    val usuario: String,
    val rol: String
)

// El token vive SOLO en memoria: nunca en SharedPreferences, en la base ni en un archivo.
// Si Android cierra la app, se vuelve a iniciar sesión.
@Singleton
class AlmacenToken @Inject constructor() {

    private val _token = MutableStateFlow<TokenServidor?>(null)
    val token: StateFlow<TokenServidor?> = _token.asStateFlow()

    fun guardar(token: TokenServidor) {
        _token.value = token
    }

    fun limpiar() {
        _token.value = null
    }

    fun actual(): TokenServidor? = _token.value

    // Solo devuelve el token si todavía no venció (con un margen para no enviar uno al límite)
    fun vigente(ahoraSegundos: Long = System.currentTimeMillis() / 1000): String? =
        _token.value?.takeIf { ahoraSegundos < it.expiraEnEpoch - MARGEN_SEGUNDOS }?.valor

    private companion object {
        const val MARGEN_SEGUNDOS = 5L
    }
}
