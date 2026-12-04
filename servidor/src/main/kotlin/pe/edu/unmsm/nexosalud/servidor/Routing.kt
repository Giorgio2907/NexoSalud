package pe.edu.unmsm.nexosalud.servidor

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.CancellationException
import pe.edu.unmsm.nexosalud.servidor.modelo.Consulta
import pe.edu.unmsm.nexosalud.servidor.modelo.ConfirmacionResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.ErrorResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.LoginRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.MensajeResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.Recepcion
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.Roles
import pe.edu.unmsm.nexosalud.servidor.repositorio.ReferenciaRepositorio
import pe.edu.unmsm.nexosalud.servidor.repositorio.UsuarioRepositorio
import pe.edu.unmsm.nexosalud.servidor.servicio.AutenticacionServicio
import pe.edu.unmsm.nexosalud.servidor.servicio.ReferenciaServicio
import pe.edu.unmsm.nexosalud.servidor.servicio.ResultadoLogin

fun Application.configureRouting() {
    val autenticacion = AutenticacionServicio(
        UsuarioRepositorio(), attributes[ServicioTokenKey], attributes[LimitadorKey]
    )
    val listaNegra = attributes[ListaNegraKey]

    routing {
        // ----- Públicas -----
        get("/") {
            call.respondText("NEXO SALUD: servidor del hospital de referencia")
        }

        get("/salud") {
            call.respondText("OK")
        }

        post("/api/auth/login") {
            val request = call.recibirOError<LoginRequest>() ?: return@post
            when (val resultado = autenticacion.iniciarSesion(request.usuario, request.clave)) {
                is ResultadoLogin.Exito -> call.respond(HttpStatusCode.OK, resultado.respuesta)

                // El mismo mensaje para usuario inexistente y clave incorrecta
                ResultadoLogin.Invalido -> call.respond(
                    HttpStatusCode.Unauthorized,
                    ErrorResponse("Usuario o clave incorrectos")
                )

                is ResultadoLogin.Bloqueado -> {
                    call.response.header(HttpHeaders.RetryAfter, resultado.segundos.toString())
                    call.respond(
                        HttpStatusCode.TooManyRequests,
                        ErrorResponse(
                            "Demasiados intentos fallidos: espere ${resultado.segundos} segundos"
                        )
                    )
                }
            }
        }

        // ----- Protegidas: exigen un token válido -----
        authenticate("auth-jwt") {

            post("/api/auth/logout") {
                val yo = call.exigirIdentidad() ?: return@post
                listaNegra.revocar(yo.idToken, yo.expiraEnEpoch)
                call.respond(HttpStatusCode.OK, MensajeResponse("Sesión cerrada"))
            }

            // Solo el CMI envía referencias
            post("/api/referencias") {
                val yo = call.exigirRol(Roles.CMI) ?: return@post
                val request = call.recibirOError<ReferenciaRequest>() ?: return@post

                // Nunca se confía en el origen que declara el móvil: debe ser el de su token
                if (request.origen.trim() != yo.establecimiento) {
                    call.respond(
                        HttpStatusCode.Forbidden,
                        ErrorResponse("El establecimiento de origen no coincide con su cuenta")
                    )
                    return@post
                }

                try {
                    val servicio = ReferenciaServicio(ReferenciaRepositorio())
                    when (val resultado = servicio.recibir(request)) {
                        is Recepcion.Nueva -> call.respond(
                            HttpStatusCode.Created,
                            ConfirmacionResponse(
                                resultado.idServidor,
                                request.idReferenciaOrigen,
                                "Referencia recibida"
                            )
                        )

                        is Recepcion.Repetida -> call.respond(
                            HttpStatusCode.OK,
                            ConfirmacionResponse(
                                resultado.idServidor,
                                request.idReferenciaOrigen,
                                "La referencia ya había sido recibida"
                            )
                        )

                        Recepcion.Conflicto -> call.respond(
                            HttpStatusCode.Conflict,
                            ErrorResponse("Ya existe una referencia con ese identificador y datos distintos")
                        )

                        Recepcion.SinAutorizacion -> call.respond(
                            HttpStatusCode.Forbidden,
                            ErrorResponse("La autorización del paciente no está vigente")
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(e.message ?: "Dato inválido")
                    )
                }
            }

            // Solo el hospital consulta
            get("/api/referencias") {
                call.exigirRol(Roles.HOSPITAL) ?: return@get
                call.respond(ReferenciaRepositorio().listar())
            }

            get("/api/referencias/{id}") {
                call.exigirRol(Roles.HOSPITAL) ?: return@get
                val id = call.parameters["id"]?.toIntOrNull()
                if (id == null) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Identificador inválido"))
                    return@get
                }
                when (val consulta = ReferenciaServicio(ReferenciaRepositorio()).abrir(id)) {
                    is Consulta.Permitida -> call.respond(consulta.detalle)
                    Consulta.NoExiste -> call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse("Referencia no encontrada")
                    )
                    // RF10: sin autorización vigente no se entrega el resumen
                    Consulta.Denegada -> call.respond(
                        HttpStatusCode.Forbidden,
                        ErrorResponse("La autorización del paciente no está vigente")
                    )
                }
            }

            // Solo el CMI revoca, y solo las suyas
            post("/api/autorizaciones/revocar") {
                val yo = call.exigirRol(Roles.CMI) ?: return@post
                val request = call.recibirOError<RevocacionRequest>() ?: return@post

                if (request.origen.trim() != yo.establecimiento) {
                    call.respond(
                        HttpStatusCode.Forbidden,
                        ErrorResponse("No puede revocar autorizaciones de otro establecimiento")
                    )
                    return@post
                }

                try {
                    val afectadas = ReferenciaServicio(ReferenciaRepositorio()).revocar(request)
                    call.respond(
                        HttpStatusCode.OK,
                        RevocacionResponse(afectadas, "Autorización revocada en el hospital")
                    )
                } catch (e: IllegalArgumentException) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse(e.message ?: "Dato inválido")
                    )
                }
            }
        }
    }
}

// Lee el cuerpo; si no es un JSON válido responde 400 y devuelve null
private suspend inline fun <reified T : Any> ApplicationCall.recibirOError(): T? =
    try {
        receive<T>()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        respond(HttpStatusCode.BadRequest, ErrorResponse("El cuerpo no es un JSON válido"))
        null
    }
