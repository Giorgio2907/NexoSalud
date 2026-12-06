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
    suspend fun iniciarSesion(direccion: String, usuario: String, clave: String): Resultado<LoginResponse>

    suspend fun cerrarSesion(direccion: String, token: String): Resultado<Unit>

    suspend fun enviarReferencia(
        direccion: String,
        request: ReferenciaRequest
    ): Resultado<ConfirmacionResponse>

    suspend fun probarConexion(direccion: String): Resultado<String>

    suspend fun listarReferencias(direccion: String): Resultado<List<ReferenciaResponse>>

    suspend fun obtenerReferencia(direccion: String, id: Int): Resultado<ReferenciaDetalleResponse>

    suspend fun revocarAutorizacion(
        direccion: String,
        request: RevocacionRequest
    ): Resultado<RevocacionResponse>

    suspend fun listarAuditoria(
        direccion: String,
        desde: String?,
        hasta: String?,
        usuario: String?,
        paciente: String?,
        resultado: String?
    ): Resultado<List<AuditoriaDto>>

    suspend fun enviarContrarreferencia(
        direccion: String,
        idServidor: Int,
        request: ContrarreferenciaRequest
    ): Resultado<ContrarreferenciaResponse>

    suspend fun listarContrarreferencias(direccion: String): Resultado<List<ContrarreferenciaPendienteDto>>

    suspend fun confirmarContrarreferencia(
        direccion: String,
        request: ConfirmacionContrarreferenciaRequest
    ): Resultado<Unit>
}

class KtorServidorApi(
    private val client: HttpClient,
    private val almacen: AlmacenToken
) : ServidorApi {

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

    override suspend fun cerrarSesion(direccion: String, token: String): Resultado<Unit> = llamar {
        val respuesta = client.post("${base(direccion)}/api/auth/logout") { bearerAuth(token) }
        if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(Unit)
        else Resultado.Error(mensajeDe(respuesta))
    }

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

    override suspend fun listarReferencias(direccion: String): Resultado<List<ReferenciaResponse>> =
        obtener(direccion, "/api/referencias")

    override suspend fun obtenerReferencia(
        direccion: String,
        id: Int
    ): Resultado<ReferenciaDetalleResponse> =
        obtener(direccion, "/api/referencias/$id")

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

    override suspend fun listarContrarreferencias(
        direccion: String
    ): Resultado<List<ContrarreferenciaPendienteDto>> = obtener(direccion, "/api/contrarreferencias")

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

    private fun base(direccion: String) = direccion.trimEnd('/')

    companion object {
        const val SIN_CONEXION = "No se pudo conectar con el servidor"
        const val SIN_HTTPS = "La dirección del servidor debe usar https://"
        const val SESION_VENCIDA =
            "La sesión con el servidor venció o no se pudo abrir: cierre sesión y vuelva a ingresar"
    }
}
