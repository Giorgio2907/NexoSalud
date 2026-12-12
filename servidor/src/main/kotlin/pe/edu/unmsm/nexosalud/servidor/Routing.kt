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
import pe.edu.unmsm.nexosalud.servidor.modelo.ContrarreferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.ContrarreferenciaResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.RegistroContrarreferencia
import pe.edu.unmsm.nexosalud.servidor.modelo.ConfirmacionContrarreferencia
import pe.edu.unmsm.nexosalud.servidor.modelo.ConfirmacionContrarreferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.ReferenciaRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionRequest
import pe.edu.unmsm.nexosalud.servidor.modelo.RevocacionResponse
import pe.edu.unmsm.nexosalud.servidor.modelo.Roles
import pe.edu.unmsm.nexosalud.servidor.repositorio.ReferenciaRepositorio
import pe.edu.unmsm.nexosalud.servidor.repositorio.AuditoriaRepositorio
import pe.edu.unmsm.nexosalud.servidor.modelo.AccionAuditoria
import pe.edu.unmsm.nexosalud.servidor.modelo.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.servidor.repositorio.UsuarioRepositorio
import pe.edu.unmsm.nexosalud.servidor.servicio.AutenticacionServicio
import pe.edu.unmsm.nexosalud.servidor.servicio.ReferenciaServicio
import pe.edu.unmsm.nexosalud.servidor.servicio.ResultadoLogin

// Define todas las rutas de la API (login, referencias, auditoría, etc.)
fun Application.configureRouting() {
    val autenticacion = AutenticacionServicio(
        UsuarioRepositorio(), attributes[ServicioTokenKey], attributes[LimitadorKey]
    )
    val listaNegra = attributes[ListaNegraKey]
    val auditoria = AuditoriaRepositorio()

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
                is ResultadoLogin.Exito -> {
                    val r = resultado.respuesta
                    auditoria.registrar(
                        r.usuario, r.rol, r.establecimiento, null,
                        AccionAuditoria.INICIO_SESION, ResultadoAuditoria.PERMITIDO
                    )
                    call.respond(HttpStatusCode.OK, r)
                }

                // El mismo mensaje para usuario inexistente y clave incorrecta
                ResultadoLogin.Invalido -> {
                    auditoria.registrar(
                        request.usuario, null, null, null,
                        AccionAuditoria.INICIO_SESION, ResultadoAuditoria.DENEGADO,
                        "Usuario o clave incorrectos"
                    )
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        ErrorResponse("Usuario o clave incorrectos")
                    )
                }

                is ResultadoLogin.Bloqueado -> {
                    auditoria.registrar(
                        request.usuario, null, null, null,
                        AccionAuditoria.INICIO_SESION, ResultadoAuditoria.DENEGADO,
                        "Bloqueado por intentos fallidos"
                    )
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
                    auditoria.registrar(
                        yo.usuario, yo.rol, yo.establecimiento, request.codigoPaciente,
                        AccionAuditoria.ENVIO_REFERENCIA, ResultadoAuditoria.DENEGADO,
                        "Origen declarado distinto al de la cuenta"
                    )
                    return@post
                }

                try {
                    val servicio = ReferenciaServicio(ReferenciaRepositorio())
                    val resultado = servicio.recibir(request)
                    val (estadoAuditoria, detalleAuditoria) = when (resultado) {
                        Recepcion.SinAutorizacion ->
                            ResultadoAuditoria.DENEGADO to "Autorización no vigente"
                        Recepcion.Conflicto ->
                            ResultadoAuditoria.DENEGADO to "Identificador repetido con datos distintos"
                        Recepcion.Duplicada ->
                            ResultadoAuditoria.DENEGADO to "Ya hay una referencia activa igual"
                        else ->
                            ResultadoAuditoria.PERMITIDO to "Referencia ${request.idReferenciaOrigen}"
                    }
                    auditoria.registrar(
                        yo.usuario, yo.rol, yo.establecimiento, request.codigoPaciente,
                        AccionAuditoria.ENVIO_REFERENCIA, estadoAuditoria, detalleAuditoria
                    )
                    when (resultado) {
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

                        Recepcion.Duplicada -> call.respond(
                            HttpStatusCode.Conflict,
                            ErrorResponse("Ya hay una referencia activa de este paciente a esa especialidad")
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
                val yo = call.exigirRol(Roles.HOSPITAL) ?: return@get
                val id = call.parameters["id"]?.toIntOrNull()
                if (id == null) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Identificador inválido"))
                    return@get
                }
                val consulta = ReferenciaServicio(ReferenciaRepositorio()).abrir(id)
                // RF11: cada lectura del resumen queda registrada, permitida o denegada
                when (consulta) {
                    is Consulta.Permitida -> auditoria.registrar(
                        yo.usuario, yo.rol, yo.establecimiento,
                        consulta.detalle.referencia.codigoPaciente,
                        AccionAuditoria.CONSULTA_RESUMEN, ResultadoAuditoria.PERMITIDO,
                        "Referencia $id"
                    )
                    Consulta.Denegada -> auditoria.registrar(
                        yo.usuario, yo.rol, yo.establecimiento,
                        ReferenciaRepositorio().codigoPacienteDe(id),
                        AccionAuditoria.CONSULTA_RESUMEN, ResultadoAuditoria.DENEGADO,
                        "Autorización no vigente"
                    )
                    Consulta.NoExiste -> Unit
                }
                when (consulta) {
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

            // RF13: el hospital registra la contrarreferencia y queda para el CMI
            post("/api/referencias/{id}/contrarreferencia") {
                val yo = call.exigirRol(Roles.HOSPITAL) ?: return@post
                val id = call.parameters["id"]?.toIntOrNull()
                if (id == null) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Identificador inválido"))
                    return@post
                }
                val request = call.recibirOError<ContrarreferenciaRequest>() ?: return@post
                val indicaciones = request.indicaciones.trim()
                if (indicaciones.length !in 10..1000) {
                    call.respond(
                        HttpStatusCode.BadRequest,
                        ErrorResponse("Las indicaciones deben tener entre 10 y 1000 caracteres")
                    )
                    return@post
                }
                when (val r = ReferenciaRepositorio().registrarContrarreferencia(id, indicaciones)) {
                    is RegistroContrarreferencia.Registrada -> {
                        auditoria.registrar(
                            yo.usuario, yo.rol, yo.establecimiento, r.codigoPaciente,
                            AccionAuditoria.REGISTRO_CONTRARREFERENCIA, ResultadoAuditoria.PERMITIDO,
                            "Referencia $id"
                        )
                        call.respond(
                            HttpStatusCode.Created,
                            ContrarreferenciaResponse(r.id, id, r.fechaEnvio, "Contrarreferencia enviada al CMI")
                        )
                    }
                    RegistroContrarreferencia.NoExiste -> call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse("Referencia no encontrada")
                    )
                    RegistroContrarreferencia.YaRegistrada -> call.respond(
                        HttpStatusCode.Conflict,
                        ErrorResponse("La referencia ya tiene contrarreferencia")
                    )
                }
            }

            // RF14: el CMI descarga las contrarreferencias que aún no confirma
            get("/api/contrarreferencias") {
                val yo = call.exigirRol(Roles.CMI) ?: return@get
                call.respond(ReferenciaRepositorio().pendientesDe(yo.establecimiento))
            }

            // RF14: el CMI confirma la recepción; solo de sus propias referencias (sale del token)
            post("/api/contrarreferencias/confirmar") {
                val yo = call.exigirRol(Roles.CMI) ?: return@post
                val request = call.recibirOError<ConfirmacionContrarreferenciaRequest>() ?: return@post
                val r = ReferenciaRepositorio().confirmarContrarreferencia(
                    yo.establecimiento, request.idReferenciaOrigen
                )
                when (r) {
                    is ConfirmacionContrarreferencia.Confirmada -> {
                        auditoria.registrar(
                            yo.usuario, yo.rol, yo.establecimiento, r.codigoPaciente,
                            AccionAuditoria.CONFIRMACION_CONTRARREFERENCIA, ResultadoAuditoria.PERMITIDO,
                            "Referencia ${request.idReferenciaOrigen}"
                        )
                        call.respond(HttpStatusCode.OK, MensajeResponse("Recepción confirmada"))
                    }
                    ConfirmacionContrarreferencia.SinReferencia -> call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse("Referencia no encontrada")
                    )
                    ConfirmacionContrarreferencia.SinContrarreferencia -> call.respond(
                        HttpStatusCode.NotFound,
                        ErrorResponse("La referencia todavía no tiene contrarreferencia")
                    )
                }
            }

            // RF12: el hospital consulta y filtra la auditoría del servidor
            get("/api/auditoria") {
                call.exigirRol(Roles.HOSPITAL) ?: return@get
                val parametros = call.request.queryParameters
                // Lee un parámetro de la consulta; si viene vacío devuelve null
                fun texto(nombre: String) = parametros[nombre]?.trim()?.takeIf { it.isNotEmpty() }
                call.respond(
                    auditoria.listar(
                        desde = texto("desde"),
                        hasta = texto("hasta"),
                        usuario = texto("usuario")?.lowercase(),
                        codigoPaciente = texto("paciente")?.uppercase(),
                        resultado = texto("resultado")?.uppercase()
                    )
                )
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
                    auditoria.registrar(
                        yo.usuario, yo.rol, yo.establecimiento, null,
                        AccionAuditoria.REVOCACION_AUTORIZACION, ResultadoAuditoria.DENEGADO,
                        "Origen declarado distinto al de la cuenta"
                    )
                    return@post
                }

                try {
                    val afectadas = ReferenciaServicio(ReferenciaRepositorio()).revocar(request)
                    auditoria.registrar(
                        yo.usuario, yo.rol, yo.establecimiento, null,
                        AccionAuditoria.REVOCACION_AUTORIZACION, ResultadoAuditoria.PERMITIDO,
                        "Autorización ${request.idAutorizacionOrigen}; referencias afectadas: $afectadas"
                    )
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
