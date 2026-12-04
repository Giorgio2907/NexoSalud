package pe.edu.unmsm.nexosalud.servidor.modelo

import kotlinx.serialization.Serializable

object Roles {
    const val CMI = "CMI"
    const val HOSPITAL = "HOSPITAL"
}

@Serializable
data class LoginRequest(val usuario: String = "", val clave: String = "")

@Serializable
data class LoginResponse(
    val token: String,
    val expiraEnEpoch: Long,
    val usuario: String,
    val rol: String,
    val establecimiento: String
)

@Serializable
data class MensajeResponse(val mensaje: String)

// Quién hace la petición, según el token ya verificado
data class Identidad(
    val usuario: String,
    val rol: String,
    val establecimiento: String,
    val idToken: String,
    val expiraEnEpoch: Long
)

data class UsuarioServidor(
    val nombre: String,
    val claveHash: String,
    val rol: String,
    val establecimiento: String
)
