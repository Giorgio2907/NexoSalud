package com.echm

import com.echm.modelo.PersonaRequest
import com.echm.repositorio.PersonaRepositorio
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.configureRouting() {
    routing {
        get("/") {
            call.respondText("Demo de implementacion KTor")
        }
        get("/listarresponse") {
            val localPersonaRepositorio = PersonaRepositorio()
            val listapersonas = localPersonaRepositorio.listarTodosResponse()
            call.respond(listapersonas)
        }
        get("/listar") {
            val localPersonaRepositorio = PersonaRepositorio()
            val personas = localPersonaRepositorio.listar()
            call.respond(personas)
        }
        post("/personas") {
            val localPersonaRepositorio = PersonaRepositorio()
            val request = call.receive<PersonaRequest>()
            localPersonaRepositorio.adicionar(request.nombre, request.apellido, request.direccion)
            call.respond(HttpStatusCode.Created)
        }
        get("/personas/{id}") {
            val localPersonaRepositorio = PersonaRepositorio()
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond(
                    HttpStatusCode.BadRequest,
                    "Id inválido"
                )
                return@get
            }
            val persona = localPersonaRepositorio.obtenerPorId(id)
            if (persona == null) {
                call.respond(
                    HttpStatusCode.NotFound,
                    "Persona no encontrada"
                )
                return@get
            }
            call.respond(persona)
        }
        put("/personas/{id}") {
            val localPersonaRepositorio = PersonaRepositorio()
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond( HttpStatusCode.BadRequest )
                return@put
            }
            val request = call.receive<PersonaRequest>()
            val actualizado =   localPersonaRepositorio.actualizarPersona(id,request)
            if (!actualizado) {
                call.respond( HttpStatusCode.NotFound )
                return@put
            }
            call.respond(HttpStatusCode.OK, "Actualizado")
        }
        delete("/personas/{id}") {
            val localPersonaRepositorio = PersonaRepositorio()
            val id = call.parameters["id"]?.toIntOrNull()
            if (id == null) {
                call.respond( HttpStatusCode.BadRequest )
                return@delete
            }
            val eliminado = localPersonaRepositorio.eliminar(id)
            if (!eliminado) {
                call.respond( HttpStatusCode.NotFound )
                return@delete
            }
            call.respond( HttpStatusCode.OK, "Eliminado" )
        }
    }
}