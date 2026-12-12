package pe.edu.unmsm.nexosalud.data.remote

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import java.io.IOException

interface ServidorApi {
    // Inicia sesión en el servidor y devuelve el token
    suspend fun iniciarSesion(direccion: String, usuario: String, clave: String): Resultado<LoginResponse>

    // Cierra la sesión en el servidor e invalida el token
    suspend fun cerrarSesion(direccion: String, token: String): Resultado<Unit>

    // Envía una referencia (paquete FHIR) al hospital de destino
    suspend fun enviarReferencia(
        direccion: String,
        request: ReferenciaRequest
    ): Resultado<ConfirmacionResponse>

    // Comprueba que el servidor responde en la dirección indicada
    suspend fun probarConexion(direccion: String): Resultado<String>

    // Lista las referencias que recibió el hospital
    suspend fun listarReferencias(direccion: String): Resultado<List<ReferenciaResponse>>

    // Obtiene el detalle de una referencia recibida
    suspend fun obtenerReferencia(direccion: String, id: Int): Resultado<ReferenciaDetalleResponse>

    // Avisa al hospital que una autorización fue revocada
    suspend fun revocarAutorizacion(
        direccion: String,
        request: RevocacionRequest
    ): Resultado<RevocacionResponse>

    // Consulta la bitácora de auditoría del servidor con filtros opcionales
    suspend fun listarAuditoria(
        direccion: String,
        desde: String?,
        hasta: String?,
        usuario: String?,
        paciente: String?,
        resultado: String?
    ): Resultado<List<AuditoriaDto>>

    // Envía la contrarreferencia del hospital al CMI de origen
    suspend fun enviarContrarreferencia(
        direccion: String,
        idServidor: Int,
        request: ContrarreferenciaRequest
    ): Resultado<ContrarreferenciaResponse>

    // Lista las contrarreferencias pendientes de recoger por el CMI
    suspend fun listarContrarreferencias(direccion: String): Resultado<List<ContrarreferenciaPendienteDto>>

    // Confirma al servidor que el CMI recibió una contrarreferencia
    suspend fun confirmarContrarreferencia(
        direccion: String,
        request: ConfirmacionContrarreferenciaRequest
    ): Resultado<Unit>
}

class KtorServidorApi(
    private val client: HttpClient,
    private val almacen: AlmacenToken
) : ServidorApi {

    // Llama a /api/auth/login y guarda el token recibido
    override suspend fun iniciarSesion(
        direccion: String,
        usuario: String,
        clave: String
    ): Resultado<LoginResponse> = llamar {
        val respuesta = client.post("${base(direccion)}/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(usuario, clave))
        }
        // Un 401 aquí es "clave incorrecta", no "sesión vencida": se muestra el mensaje del servidor
        if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.body<LoginResponse>())
        else Resultado.Error(mensajeDe(respuesta))
    }

    // Llama a /api/auth/logout con el token actual
    override suspend fun cerrarSesion(direccion: String, token: String): Resultado<Unit> = llamar {
        val respuesta = client.post("${base(direccion)}/api/auth/logout") { bearerAuth(token) }
        if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(Unit)
        else Resultado.Error(mensajeDe(respuesta))
    }

    // Hace POST de la referencia con el token de la sesión
    override suspend fun enviarReferencia(
        direccion: String,
        request: ReferenciaRequest
    ): Resultado<ConfirmacionResponse> = conSesion { token ->
        val respuesta = client.post("${base(direccion)}/api/referencias") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        when (respuesta.status) {
            HttpStatusCode.Created, HttpStatusCode.OK ->
                Resultado.Exito(respuesta.body<ConfirmacionResponse>())

            else -> errorDe(respuesta)
        }
    }

    // /salud es público: no necesita sesión
    override suspend fun probarConexion(direccion: String): Resultado<String> = llamar {
        val respuesta = client.get("${base(direccion)}/salud")
        if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.bodyAsText())
        else Resultado.Error("El servidor respondió con el código ${respuesta.status.value}")
    }

    // Hace GET de /api/referencias
    override suspend fun listarReferencias(direccion: String): Resultado<List<ReferenciaResponse>> =
        obtener(direccion, "/api/referencias")

    // Hace GET del detalle de una referencia por su id
    override suspend fun obtenerReferencia(
        direccion: String,
        id: Int
    ): Resultado<ReferenciaDetalleResponse> =
        obtener(direccion, "/api/referencias/$id")

    // Hace POST de la revocación con el token de la sesión
    override suspend fun revocarAutorizacion(
        direccion: String,
        request: RevocacionRequest
    ): Resultado<RevocacionResponse> = conSesion { token ->
        val respuesta = client.post("${base(direccion)}/api/autorizaciones/revocar") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.body<RevocacionResponse>())
        else errorDe(respuesta)
    }

    // Hace POST de la contrarreferencia de una referencia del servidor
    override suspend fun enviarContrarreferencia(
        direccion: String,
        idServidor: Int,
        request: ContrarreferenciaRequest
    ): Resultado<ContrarreferenciaResponse> = conSesion { token ->
        val respuesta = client.post("${base(direccion)}/api/referencias/$idServidor/contrarreferencia") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (respuesta.status == HttpStatusCode.Created) {
            Resultado.Exito(respuesta.body<ContrarreferenciaResponse>())
        } else {
            errorDe(respuesta)
        }
    }

    // Hace GET de /api/contrarreferencias
    override suspend fun listarContrarreferencias(
        direccion: String
    ): Resultado<List<ContrarreferenciaPendienteDto>> = obtener(direccion, "/api/contrarreferencias")

    // Hace POST de la confirmación de recepción de una contrarreferencia
    override suspend fun confirmarContrarreferencia(
        direccion: String,
        request: ConfirmacionContrarreferenciaRequest
    ): Resultado<Unit> = conSesion { token ->
        val respuesta = client.post("${base(direccion)}/api/contrarreferencias/confirmar") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(Unit) else errorDe(respuesta)
    }

    // Los filtros nulos no se envían
    override suspend fun listarAuditoria(
        direccion: String,
        desde: String?,
        hasta: String?,
        usuario: String?,
        paciente: String?,
        resultado: String?
    ): Resultado<List<AuditoriaDto>> = conSesion { token ->
        val respuesta = client.get("${base(direccion)}/api/auditoria") {
            bearerAuth(token)
            parameter("desde", desde)
            parameter("hasta", hasta)
            parameter("usuario", usuario)
            parameter("paciente", paciente)
            parameter("resultado", resultado)
        }
        if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.body<List<AuditoriaDto>>())
        else errorDe(respuesta)
    }

    // GET autenticado genérico: el tipo de respuesta lo decide quien llama
    private suspend inline fun <reified T> obtener(direccion: String, ruta: String): Resultado<T> =
        conSesion { token ->
            val respuesta = client.get("${base(direccion)}$ruta") { bearerAuth(token) }
            if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.body<T>())
            else errorDe(respuesta)
        }

    // Las llamadas protegidas exigen un token que todavía no haya vencido
    private suspend fun <T> conSesion(bloque: suspend (token: String) -> Resultado<T>): Resultado<T> {
        val token = almacen.vigente()
            ?: return Resultado.Error(SESION_VENCIDA, sesionVencida = true)
        return llamar { bloque(token) }
    }

    // Ejecuta una llamada y convierte los errores de red en Resultado.Error
    private suspend fun <T> llamar(bloque: suspend () -> Resultado<T>): Resultado<T> =
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ConexionSinCifrarException) {
            Log.e("API", "Conexión sin HTTPS bloqueada", e)
            Resultado.Error(SIN_HTTPS)
        } catch (e: IOException) {
            Log.e("API", "Sin conexión con el servidor", e)
            Resultado.Error(SIN_CONEXION)
        } catch (e: Exception) {
            Log.e("API", "Respuesta inesperada", e)
            Resultado.Error("Respuesta inesperada del servidor")
        }

    // 401: el token no sirve o venció. 403: tiene sesión, pero no permiso.
    private suspend fun errorDe(respuesta: HttpResponse): Resultado.Error =
        when (respuesta.status) {
            HttpStatusCode.Unauthorized -> Resultado.Error(SESION_VENCIDA, sesionVencida = true)
            HttpStatusCode.Forbidden -> Resultado.Error(mensajeDe(respuesta), denegado = true)
            else -> Resultado.Error(mensajeDe(respuesta))
        }

    // Si el servidor mandó un ErrorResponse, se muestra su mensaje
    private suspend fun mensajeDe(respuesta: HttpResponse): String {
        val detalle = try {
            respuesta.body<ErrorResponse>().mensaje
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ""
        }
        return detalle.ifBlank { "El servidor respondió con el código ${respuesta.status.value}" }
    }

    // Quita la barra final de la dirección del servidor
    private fun base(direccion: String) = direccion.trimEnd('/')

    companion object {
        const val SIN_CONEXION = "No se pudo conectar con el servidor"
        const val SIN_HTTPS = "La dirección del servidor debe usar https://"
        const val SESION_VENCIDA =
            "La sesión con el servidor venció o no se pudo abrir: cierre sesión y vuelva a ingresar"
    }
}
