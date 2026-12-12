package pe.edu.unmsm.nexosalud.servidor

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import pe.edu.unmsm.nexosalud.servidor.modelo.AccionAuditoria
import pe.edu.unmsm.nexosalud.servidor.modelo.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.servidor.repositorio.AuditoriaRepositorio
import io.ktor.server.response.respond
import pe.edu.unmsm.nexosalud.servidor.modelo.ErrorResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.Identidad

// Quién hace la petición: sale SOLO del token verificado, nunca del cuerpo
fun ApplicationCall.identidad(): Identidad? {
    val payload = principal<JWTPrincipal>()?.payload ?: return null
    return Identidad(
        usuario = payload.getClaim("usuario").asString(),
        rol = payload.getClaim("rol").asString(),
        establecimiento = payload.getClaim("establecimiento").asString(),
        idToken = payload.id,
        expiraEnEpoch = payload.expiresAt?.toInstant()?.epochSecond ?: 0L
    )
}

// Devuelve el usuario del token; si no hay sesión válida responde 401
suspend fun ApplicationCall.exigirIdentidad(): Identidad? {
    val yo = identidad()
    if (yo == null) {
        respond(HttpStatusCode.Unauthorized, ErrorResponse("Sesión no válida o vencida"))
    }
    return yo
}

// Devuelve la identidad si tiene el rol; si no, responde 403 y devuelve null
suspend fun ApplicationCall.exigirRol(rol: String): Identidad? {
    val yo = exigirIdentidad() ?: return null
    if (yo.rol != rol) {
        // RF11: un intento fuera de su perfil también queda registrado
        AuditoriaRepositorio().registrar(
            yo.usuario, yo.rol, yo.establecimiento, null,
            AccionAuditoria.ACCESO_NO_PERMITIDO, ResultadoAuditoria.DENEGADO,
            "${request.httpMethod.value} ${request.path()}"
        )
        respond(
            HttpStatusCode.Forbidden,
            ErrorResponse("Su perfil no tiene permiso para esta operación")
        )
        return null
    }
    return yo
}
