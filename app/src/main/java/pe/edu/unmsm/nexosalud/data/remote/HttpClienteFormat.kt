package pe.edu.unmsm.nexosalud.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.URLProtocol
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

// M5: se lanza antes de abrir la conexión, así que nada sale sin cifrar
class ConexionSinCifrarException(direccion: String) :
    IllegalStateException("Conexión sin HTTPS bloqueada: $direccion")

object HttpClienteFormat {

    // M5: el motor CIO abre sus propios sockets y no consulta el network_security_config,
    // por eso la regla "solo HTTPS fuera de debug" también se aplica aquí
    private val SoloHttps = createClientPlugin("SoloHttps") {
        onRequest { peticion, _ ->
            if (peticion.url.protocol != URLProtocol.HTTPS) {
                throw ConexionSinCifrarException(peticion.url.buildString())
            }
        }
    }

    // El motor se recibe como parámetro para poder usar MockEngine en las pruebas.
    // permitirHttp: true solo en debug (BuildConfig.DEBUG), para el servidor local.
    fun crear(engine: HttpClientEngine, permitirHttp: Boolean): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(
                Json {
                    prettyPrint = true
                    ignoreUnknownKeys = true
                }
            )
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            requestTimeoutMillis = 10_000
        }
        if (!permitirHttp) install(SoloHttps)
    }
}
