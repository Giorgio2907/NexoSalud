package pe.edu.unmsm.nexosalud.servidor

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.CancellationException
import pe.edu.unmsm.nexosalud.servidor.modelo.ConfirmacionResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.ErrorResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.Recepcion
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.repositorio.ReferenciaRepositorio
import pe.edu.unmsm.nexosalud.servidor.servicio.ReferenciaServicio

fun Application.configureRouting() {
    routing {
        get("/") {
            call.respondText("NEXO SALUD: servidor del hospital de referencia")
        }

        get("/salud") {
            call.respondText("OK")
        }

        post("/api/referencias") {
            val request = try {
                call.receive<ReferenciaRequest>()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("El cuerpo no es un JSON válido"))
                return@post
            }

            try {
                val servicio = ReferenciaServicio(ReferenciaRepositorio())
                when (val resultado = servicio.recibir(request)) {
                    is Recepcion.Nueva -> call.respond(
                        HttpStatusCode.Created,
                        ConfirmacionResponse(resultado.idServidor, request.idReferenciaOrigen, "Referencia recibida")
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
                call.respond(HttpStatusCode.BadRequest, ErrorResponse(e.message ?: "Dato inválido"))
            }
        }

        get("/api/referencias") {
            call.respond(ReferenciaRepositorio().listar())
        }

        get("/api/referencias/{id}") {
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(HttpStatusCode.BadRequest, ErrorResponse("Identificador inválido"))
                return@get
            }
            val detalle = ReferenciaRepositorio().obtenerPorId(id)
            if (detalle == null) {
                call.respond(HttpStatusCode.NotFound, ErrorResponse("Referencia no encontrada"))
                return@get
            }
            call.respond(detalle)
        }
    }
}
