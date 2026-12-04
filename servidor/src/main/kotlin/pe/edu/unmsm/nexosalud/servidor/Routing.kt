package pe.edu.unmsm.nexosalud.servidor

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.CancellationException
import pe.edu.unmsm.nexosalud.servidor.modelo.Consulta
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionResponse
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

        post("/api/autorizaciones/revocar") {
            val request = try {
                call.receive<RevocacionRequest>()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse("El cuerpo no es un JSON válido")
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
