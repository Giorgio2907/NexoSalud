package pe.edu.unmsm.nexosalud.servidor

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.response.respond
import io.ktor.util.AttributeKey
import pe.edu.unmsm.nexosalud.servidor.modelo.ErrorResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.Roles
import pe.edu.unmsm.nexosalud.servidor.repositorio.UsuarioRepositorio
import pe.edu.unmsm.nexosalud.servidor.seguridad.LimitadorIntentos
import pe.edu.unmsm.nexosalud.servidor.seguridad.ListaNegraTokens
import pe.edu.unmsm.nexosalud.servidor.seguridad.ServicioToken

// Las rutas toman estas piezas de los atributos de la aplicación
val ServicioTokenKey = AttributeKey<ServicioToken>("nexo.servicioToken")
val ListaNegraKey = AttributeKey<ListaNegraTokens>("nexo.listaNegra")
val LimitadorKey = AttributeKey<LimitadorIntentos>("nexo.limitador")

// Módulo de arranque (application.yaml)
fun Application.configurarAutenticacion() {
    instalarAutenticacion(ServicioToken.desdeEntorno(), ListaNegraTokens(), LimitadorIntentos())
}

// Separada para que las pruebas usen un secreto conocido
fun Application.instalarAutenticacion(
    tokens: ServicioToken,
    listaNegra: ListaNegraTokens,
    limitador: LimitadorIntentos
) {
    attributes.put(ServicioTokenKey, tokens)
    attributes.put(ListaNegraKey, listaNegra)
    attributes.put(LimitadorKey, limitador)

    install(Authentication) {
        jwt("auth-jwt") {
            realm = "NEXO SALUD"
            verifier(tokens.verificador)
            validate { credential ->
                val payload = credential.payload
                val id = payload.id
                val usuario = payload.getClaim("usuario").asString()
                val rol = payload.getClaim("rol").asString()
                val establecimiento = payload.getClaim("establecimiento").asString()
                when {
                    id.isNullOrBlank() || usuario.isNullOrBlank() ||
                        establecimiento.isNullOrBlank() -> null
                    // Un token sin vencimiento no se acepta nunca
                    payload.expiresAt == null -> null
                    rol != Roles.CMI && rol != Roles.HOSPITAL -> null
                    listaNegra.estaRevocado(id) -> null
                    // Si la cuenta ya no existe, el token deja de servir aunque no haya vencido
                    !UsuarioRepositorio().existe(usuario) -> null
                    else -> JWTPrincipal(payload)
                }
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Sesión no válida o vencida"))
            }
        }
    }
}
