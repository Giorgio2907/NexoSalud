package pe.edu.unmsm.nexosalud.servidor.servicio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.edu.unmsm.nexosalud.servidor.modelo.LoginResponse
import pe.edu.unmsm.nexosalud.servidor.repositorio.UsuarioRepositorio
import pe.edu.unmsm.nexosalud.servidor.seguridad.HashClave
import pe.edu.unmsm.nexosalud.servidor.seguridad.LimitadorIntentos
import pe.edu.unmsm.nexosalud.servidor.seguridad.ServicioToken

sealed class ResultadoLogin {
    data class Exito(val respuesta: LoginResponse) : ResultadoLogin()
    data object Invalido : ResultadoLogin()
    data class Bloqueado(val segundos: Long) : ResultadoLogin()
}

class AutenticacionServicio(
    private val usuarios: UsuarioRepositorio,
    private val tokens: ServicioToken,
    private val limitador: LimitadorIntentos
) {
    // Valida usuario y clave, aplica el límite de intentos y emite el token
    suspend fun iniciarSesion(usuario: String, clave: String): ResultadoLogin {
        val nombre = usuario.trim().lowercase()
        // Entradas desmedidas se rechazan sin gastar el costoso cálculo del hash
        if (nombre.isEmpty() || nombre.length > 50 || clave.isEmpty() || clave.length > 200) {
            return ResultadoLogin.Invalido
        }

        val espera = limitador.segundosBloqueado(nombre)
        if (espera > 0) return ResultadoLogin.Bloqueado(espera)

        val registro = usuarios.buscarPorNombre(nombre)
        // Siempre se verifica un hash, exista o no el usuario: el tiempo no revela cuáles existen
        val claveValida = withContext(Dispatchers.Default) {
            HashClave.verificar(clave, registro?.claveHash ?: HashClave.hashDeRelleno)
        }
        if (registro == null || !claveValida) {
            limitador.registrarFallo(nombre)
            return ResultadoLogin.Invalido
        }

        limitador.registrarExito(nombre)
        val token = tokens.emitir(registro.nombre, registro.rol, registro.establecimiento)
        return ResultadoLogin.Exito(
            LoginResponse(
                token = token.valor,
                expiraEnEpoch = token.expiraEnEpoch,
                usuario = registro.nombre,
                rol = registro.rol,
                establecimiento = registro.establecimiento
            )
        )
    }
}
