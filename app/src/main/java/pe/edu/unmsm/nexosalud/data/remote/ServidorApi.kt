package pe.edu.unmsm.nexosalud.data.remote

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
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
}

class KtorServidorApi(private val client: HttpClient) : ServidorApi {

    override suspend fun enviarReferencia(
        direccion: String,
        request: ReferenciaRequest
    ): Resultado<ConfirmacionResponse> =
        try {
            val respuesta = client.post("${direccion.trimEnd('/')}/api/referencias") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            when (respuesta.status) {
                HttpStatusCode.Created, HttpStatusCode.OK ->
                    Resultado.Exito(respuesta.body<ConfirmacionResponse>())
                else -> Resultado.Error(
                    mensajeDe(respuesta),
                    denegado = respuesta.status == HttpStatusCode.Forbidden
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            registrar("Sin conexión con el servidor", e)
            Resultado.Error(SIN_CONEXION)
        } catch (e: Exception) {
            registrar("Respuesta inesperada", e)
            Resultado.Error("Respuesta inesperada del servidor")
        }

    override suspend fun probarConexion(direccion: String): Resultado<String> =
        try {
            val respuesta = client.get("${direccion.trimEnd('/')}/salud")
            if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.bodyAsText())
            else Resultado.Error("El servidor respondió con el código ${respuesta.status.value}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            registrar("Sin conexión con el servidor", e)
            Resultado.Error(SIN_CONEXION)
        } catch (e: Exception) {
            registrar("Dirección inválida", e)
            Resultado.Error("La dirección del servidor no es válida")
        }

    override suspend fun listarReferencias(direccion: String): Resultado<List<ReferenciaResponse>> =
        obtener(direccion, "/api/referencias")

    override suspend fun obtenerReferencia(
        direccion: String,
        id: Int
    ): Resultado<ReferenciaDetalleResponse> = obtener(direccion, "/api/referencias/$id")

    // GET genérico: el tipo de respuesta lo decide quien llama
    private suspend inline fun <reified T> obtener(direccion: String, ruta: String): Resultado<T> =
        try {
            val respuesta = client.get("${direccion.trimEnd('/')}$ruta")
            if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.body<T>())
            else Resultado.Error(
                mensajeDe(respuesta),
                denegado = respuesta.status == HttpStatusCode.Forbidden
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            registrar("Sin conexión con el servidor", e)
            Resultado.Error(SIN_CONEXION)
        } catch (e: Exception) {
            registrar("Respuesta inesperada", e)
            Resultado.Error("Respuesta inesperada del servidor")
        }

    override suspend fun revocarAutorizacion(
        direccion: String,
        request: RevocacionRequest
    ): Resultado<RevocacionResponse> =
        try {
            val respuesta = client.post("${direccion.trimEnd('/')}/api/autorizaciones/revocar") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            if (respuesta.status == HttpStatusCode.OK) Resultado.Exito(respuesta.body<RevocacionResponse>())
            else Resultado.Error(mensajeDe(respuesta))
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.e("API", "Sin conexión con el servidor", e)
            Resultado.Error(SIN_CONEXION)
        } catch (e: Exception) {
            Log.e("API", "Respuesta inesperada", e)
            Resultado.Error("Respuesta inesperada del servidor")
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

    // En las pruebas locales Log no existe; isReturnDefaultValues lo vuelve inofensivo
    private fun registrar(texto: String, e: Exception) {
        Log.e("API", texto, e)
    }

    private companion object {
        const val SIN_CONEXION = "No se pudo conectar con el servidor"
    }
}
