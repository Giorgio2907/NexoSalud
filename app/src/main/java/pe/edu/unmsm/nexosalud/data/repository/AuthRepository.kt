package pe.edu.unmsm.nexosalud.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.UsuarioDao
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    private val usuarioDao: UsuarioDao,
    private val establecimientoDao: EstablecimientoDao,
    private val auditoria: AuditoriaRepository
) {
    private val _sesion = MutableStateFlow<Sesion?>(null)
    val sesion: StateFlow<Sesion?> = _sesion.asStateFlow()

    // Valida usuario y clave contra la base local y abre la sesión
    suspend fun iniciarSesion(nombreUsuario: String, clave: String): Sesion {
        val nombre = nombreUsuario.trim().lowercase()
        require(nombre.isNotEmpty() && clave.isNotEmpty()) { "Escriba usuario y clave" }

        val usuario = usuarioDao.buscarPorNombre(nombre)

        // Siempre se verifica un hash, exista o no el usuario, para que el tiempo
        // de respuesta no revele si el nombre de usuario existe.
        val claveValida = withContext(Dispatchers.Default) {
            HashClave.verificar(clave, usuario?.claveHash ?: HashClave.hashDeRelleno)
        }
        if (usuario == null || !claveValida) {
            // RF11: el intento fallido queda registrado, con el nombre que se escribió
            auditoria.registrar(
                usuario?.id, null, AccionAuditoria.INICIO_SESION, ResultadoAuditoria.DENEGADO,
                "Usuario: ${nombre.take(40)}"
            )
            throw IllegalArgumentException(MENSAJE_INVALIDO)
        }

        val establecimiento = establecimientoDao.buscarPorId(usuario.idEstablecimiento)
            ?: throw IllegalArgumentException(MENSAJE_INVALIDO)

        val nueva = Sesion(
            idUsuario = usuario.id,
            nombreUsuario = usuario.nombreUsuario,
            idEstablecimiento = establecimiento.id,
            nombreEstablecimiento = establecimiento.nombre,
            tipoEstablecimiento = establecimiento.tipo
        )
        auditoria.registrar(
            usuario.id, null, AccionAuditoria.INICIO_SESION, ResultadoAuditoria.PERMITIDO
        )
        _sesion.value = nueva
        return nueva
    }

    // Cierra la sesión local
    fun cerrarSesion() {
        _sesion.value = null
    }

    companion object {
        const val MENSAJE_INVALIDO = "Usuario o clave incorrectos"
    }
}