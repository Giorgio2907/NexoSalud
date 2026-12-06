package pe.edu.unmsm.nexosalud

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.remote.AutorizacionRequest
import pe.edu.unmsm.nexosalud.data.remote.AlmacenToken
import pe.edu.unmsm.nexosalud.data.remote.TokenServidor
import pe.edu.unmsm.nexosalud.data.remote.HttpClienteFormat
import pe.edu.unmsm.nexosalud.data.remote.KtorServidorApi
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaRequest
import pe.edu.unmsm.nexosalud.data.remote.RevocacionRequest
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
import java.net.ConnectException

class KtorServidorApiTest {

    private val solicitud = ReferenciaRequest(
        idReferenciaOrigen = 5,
        origen = "CMI El Progreso",
        codigoPaciente = "PAC-0001",
        especialidad = "Cardiología",
        fecha = "2026-11-27T10:00:00",
        autorizacion = AutorizacionRequest(3, "2026-11-27T10:00:00", "2026-12-27T10:00:00", "VIGENTE"),
        paquete = JsonObject(mapOf("resourceType" to JsonPrimitive("Bundle")))
    )

    private val almacen = AlmacenToken().apply {
        guardar(TokenServidor("tok", 4_102_444_800, "admin.cmi", "CMI"))
    }

    private fun apiCon(motor: MockEngine, almacen: AlmacenToken = this.almacen): ServidorApi =
        KtorServidorApi(HttpClienteFormat.crear(motor, permitirHttp = true), almacen)

    private fun api(
        estado: HttpStatusCode,
        cuerpo: String,
        alRecibir: (HttpRequestData) -> Unit = {}
    ): ServidorApi = apiCon(
        MockEngine { peticion ->
            alRecibir(peticion)
            respond(
                content = cuerpo,
                status = estado,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
    )

    @Test
    fun un201ProduceExitoConElIdDelServidor() = runBlocking {
        val api = api(
            HttpStatusCode.Created,
            """{"idServidor":7,"idReferenciaOrigen":5,"mensaje":"Referencia recibida"}"""
        )
        val resultado = api.enviarReferencia("http://10.0.2.2:8080", solicitud)
        assertTrue(resultado is Resultado.Exito)
        assertEquals(7, (resultado as Resultado.Exito).datos.idServidor)
    }

    @Test
    fun un200DeUnReintentoTambienProduceExito() = runBlocking {
        val api = api(
            HttpStatusCode.OK,
            """{"idServidor":7,"idReferenciaOrigen":5,"mensaje":"La referencia ya había sido recibida"}"""
        )
        val resultado = api.enviarReferencia("http://10.0.2.2:8080", solicitud)
        assertTrue(resultado is Resultado.Exito)
    }

    @Test
    fun un409DevuelveElMensajeDelServidor() = runBlocking {
        val api = api(
            HttpStatusCode.Conflict,
            """{"mensaje":"Ya existe una referencia con ese identificador y datos distintos"}"""
        )
        val resultado = api.enviarReferencia("http://10.0.2.2:8080", solicitud)
        assertEquals(
            Resultado.Error("Ya existe una referencia con ese identificador y datos distintos"),
            resultado
        )
    }

    @Test
    fun unaRespuestaDeErrorSinJsonMuestraElCodigo() = runBlocking {
        val api = api(HttpStatusCode.InternalServerError, "falló")
        val resultado = api.enviarReferencia("http://10.0.2.2:8080", solicitud)
        assertEquals(Resultado.Error("El servidor respondió con el código 500"), resultado)
    }

    @Test
    fun siNoHayConexionDevuelveErrorEnVezDeLanzarUnaExcepcion() = runBlocking {
        val motor = MockEngine { throw ConnectException("Conexión rechazada") }
        val api = apiCon(motor)
        val resultado = api.enviarReferencia("http://10.0.2.2:8080", solicitud)
        assertEquals(Resultado.Error("No se pudo conectar con el servidor"), resultado)
    }

    @Test
    fun elEnvioUsaPostALaRutaYLlevaLosCamposDelContrato() = runBlocking {
        var recibida: HttpRequestData? = null
        val api = api(
            HttpStatusCode.Created,
            """{"idServidor":1,"idReferenciaOrigen":5,"mensaje":"ok"}"""
        ) { recibida = it }

        // La barra final de la dirección no debe duplicarse en la ruta
        api.enviarReferencia("http://10.0.2.2:8080/", solicitud)

        val peticion = recibida!!
        assertEquals(HttpMethod.Post, peticion.method)
        assertEquals("/api/referencias", peticion.url.encodedPath)
        val texto = (peticion.body as TextContent).text
        val json = Json.parseToJsonElement(texto).jsonObject
        assertEquals(5, json["idReferenciaOrigen"]!!.jsonPrimitive.int)
        assertEquals("PAC-0001", json["codigoPaciente"]!!.jsonPrimitive.content)
        assertEquals("Bundle", json["paquete"]!!.jsonObject["resourceType"]!!.jsonPrimitive.content)
        assertEquals(
            3,
            json["autorizacion"]!!.jsonObject["idAutorizacionOrigen"]!!.jsonPrimitive.int
        )
    }

    @Test
    fun probarLaConexionConSaludOkProduceExito() = runBlocking {
        val api = api(HttpStatusCode.OK, "OK")
        val resultado = api.probarConexion("http://10.0.2.2:8080")
        assertTrue(resultado is Resultado.Exito)
    }

    private val referenciaJson =
        """{"id":1,"idReferenciaOrigen":5,"origen":"CMI El Progreso",""" +
            """"codigoPaciente":"PAC-0001","especialidad":"Cardiología","fecha":"2026-11-27T10:00:00",""" +
            """"estado":"RECIBIDA","fechaRecepcion":"2026-11-27T10:01:00"}"""

    @Test
    fun listarReferenciasDevuelveLaLista() = runBlocking {
        val api = api(HttpStatusCode.OK, "[$referenciaJson]")
        val resultado = api.listarReferencias("http://10.0.2.2:8080")
        assertTrue(resultado is Resultado.Exito)
        assertEquals("PAC-0001", (resultado as Resultado.Exito).datos[0].codigoPaciente)
    }

    @Test
    fun obtenerReferenciaDevuelveElDetalleConElPaquete() = runBlocking {
        var recibida: HttpRequestData? = null
        val api = api(
            HttpStatusCode.OK,
            """{"referencia":$referenciaJson,"paquete":{"resourceType":"Bundle"}}"""
        ) { recibida = it }
        val resultado = api.obtenerReferencia("http://10.0.2.2:8080", 7)
        assertEquals("/api/referencias/7", recibida!!.url.encodedPath)
        assertTrue(resultado is Resultado.Exito)
        val datos = (resultado as Resultado.Exito).datos
        assertEquals("Cardiología", datos.referencia.especialidad)
        assertEquals("Bundle", datos.paquete["resourceType"]!!.jsonPrimitive.content)
    }

    @Test
    fun unaReferenciaInexistenteDevuelveElMensajeDelServidor() = runBlocking {
        val api = api(HttpStatusCode.NotFound, """{"mensaje":"Referencia no encontrada"}""")
        val resultado = api.obtenerReferencia("http://10.0.2.2:8080", 99)
        assertEquals(Resultado.Error("Referencia no encontrada"), resultado)
    }

    @Test
    fun un403MuestraElMensajeDeAutorizacionDelServidor() = runBlocking {
        val api = api(
            HttpStatusCode.Forbidden,
            """{"mensaje":"La autorización del paciente no está vigente"}"""
        )

        val resultado = api.enviarReferencia("http://10.0.2.2:8080", solicitud)

        assertEquals(
            Resultado.Error("La autorización del paciente no está vigente", denegado = true),
            resultado
        )
    }

    @Test
    fun revocarAutorizacionUsaPostYDevuelveLasAfectadas() = runBlocking {
        var recibida: HttpRequestData? = null
        val api = api(HttpStatusCode.OK, """{"afectadas":2,"mensaje":"ok"}""") { recibida = it }

        val resultado = api.revocarAutorizacion(
            "http://10.0.2.2:8080/", RevocacionRequest("CMI El Progreso", 3)
        )

        assertEquals(HttpMethod.Post, recibida!!.method)
        assertEquals("/api/autorizaciones/revocar", recibida!!.url.encodedPath)
        assertEquals(2, (resultado as Resultado.Exito).datos.afectadas)
    }

    @Test
    fun revocarSinConexionDevuelveError() = runBlocking {
        val motor = MockEngine { throw ConnectException("Conexión rechazada") }
        val api = apiCon(motor)

        val resultado = api.revocarAutorizacion("http://10.0.2.2:8080", RevocacionRequest("CMI", 1))

        assertEquals(Resultado.Error("No se pudo conectar con el servidor"), resultado)
    }

    @Test
    fun lasLlamadasAutenticadasLlevanElTokenEnLaCabecera() = runBlocking {
        var recibida: HttpRequestData? = null
        val api = api(
            HttpStatusCode.Created,
            """{"idServidor":1,"idReferenciaOrigen":5,"mensaje":"ok"}"""
        ) { recibida = it }

        api.enviarReferencia("http://10.0.2.2:8080", solicitud)

        assertEquals("Bearer tok", recibida!!.headers[HttpHeaders.Authorization])
    }

    @Test
    fun sinTokenNoLlamaAlServidorYPideIniciarSesion() = runBlocking {
        var llamado = false
        val api = apiCon(
            MockEngine {
                llamado = true
                respond("{}", HttpStatusCode.OK)
            },
            AlmacenToken()
        )

        val resultado = api.enviarReferencia("http://10.0.2.2:8080", solicitud)

        assertTrue((resultado as Resultado.Error).sesionVencida)
        assertEquals(false, llamado)
    }

    @Test
    fun un401MarcaLaSesionComoVencida() = runBlocking {
        val api = api(HttpStatusCode.Unauthorized, """{"mensaje":"Sesión no válida o vencida"}""")

        val resultado = api.listarReferencias("http://10.0.2.2:8080")

        assertTrue((resultado as Resultado.Error).sesionVencida)
    }

    @Test
    fun iniciarSesionDevuelveElTokenYNoLlevaCabeceraDeAutorizacion() = runBlocking {
        var recibida: HttpRequestData? = null
        val api = api(
            HttpStatusCode.OK,
            """{"token":"abc","expiraEnEpoch":4102444800,"usuario":"admin.cmi",
                "rol":"CMI","establecimiento":"CMI El Progreso"}"""
        ) { recibida = it }

        val resultado = api.iniciarSesion("http://10.0.2.2:8080", "admin.cmi", "Nexo2026!")

        assertEquals("/api/auth/login", recibida!!.url.encodedPath)
        assertEquals(null, recibida!!.headers[HttpHeaders.Authorization])
        assertEquals("abc", (resultado as Resultado.Exito).datos.token)
    }

    @Test
    fun iniciarSesionConClaveIncorrectaMuestraElMensajeDelServidor() = runBlocking {
        val api = api(HttpStatusCode.Unauthorized, """{"mensaje":"Usuario o clave incorrectos"}""")

        val resultado = api.iniciarSesion("http://10.0.2.2:8080", "admin.cmi", "mala")

        // Un 401 de login no es "sesión vencida"
        assertEquals(Resultado.Error("Usuario o clave incorrectos"), resultado)
    }

    @Test
    fun iniciarSesionBloqueadoMuestraElMensajeDelServidor() = runBlocking {
        val api = api(
            HttpStatusCode.TooManyRequests,
            """{"mensaje":"Demasiados intentos fallidos: espere 120 segundos"}"""
        )

        val resultado = api.iniciarSesion("http://10.0.2.2:8080", "admin.cmi", "mala")

        assertEquals(
            Resultado.Error("Demasiados intentos fallidos: espere 120 segundos"),
            resultado
        )
    }

    @Test
    fun cerrarSesionUsaElTokenIndicadoYNoElDelAlmacen() = runBlocking {
        var recibida: HttpRequestData? = null
        val api = api(HttpStatusCode.OK, """{"mensaje":"Sesión cerrada"}""") { recibida = it }

        api.cerrarSesion("http://10.0.2.2:8080", "token-anterior")

        assertEquals("/api/auth/logout", recibida!!.url.encodedPath)
        assertEquals("Bearer token-anterior", recibida!!.headers[HttpHeaders.Authorization])
    }

    @Test
    fun listarAuditoriaEnviaSoloLosFiltrosConValor() = runBlocking {
        var url = ""
        val api = api(
            HttpStatusCode.OK,
            """[{"id":1,"usuario":"admin.hospital","fechaHora":"2026-12-05T10:00:00",
               "accion":"CONSULTA_RESUMEN","resultado":"PERMITIDO"}]"""
        ) { url = it.url.toString() }

        val resultado = api.listarAuditoria(
            "http://10.0.2.2:8080", null, null, null, "PAC-0001", "DENEGADO"
        )

        assertTrue(resultado is Resultado.Exito)
        assertEquals(
            "http://10.0.2.2:8080/api/auditoria?paciente=PAC-0001&resultado=DENEGADO",
            url
        )
    }

    @Test
    fun enviarContrarreferenciaUsaLaRutaDeLaReferenciaYAceptaUn201() = runBlocking {
        var url = ""
        val api = api(
            HttpStatusCode.Created,
            """{"idContrarreferencia":1,"idServidor":4,"fechaEnvio":"2026-12-05T12:00:00",
               "mensaje":"Contrarreferencia enviada al CMI"}"""
        ) { url = it.url.toString() }

        val resultado = api.enviarContrarreferencia(
            "http://10.0.2.2:8080", 4,
            pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaRequest("Control en 30 días")
        )

        assertTrue(resultado is Resultado.Exito)
        assertEquals("http://10.0.2.2:8080/api/referencias/4/contrarreferencia", url)
    }

    @Test
    fun confirmarContrarreferenciaEnviaElIdDeLaReferenciaDelCmi() = runBlocking {
        var url = ""
        var cuerpo = ""
        val api = api(HttpStatusCode.OK, """{"mensaje":"Recepción confirmada"}""") {
            url = it.url.toString()
            cuerpo = (it.body as TextContent).text
        }

        val resultado = api.confirmarContrarreferencia(
            "http://10.0.2.2:8080",
            pe.edu.unmsm.nexosalud.data.remote.ConfirmacionContrarreferenciaRequest(5)
        )

        assertTrue(resultado is Resultado.Exito)
        assertEquals("http://10.0.2.2:8080/api/contrarreferencias/confirmar", url)
        assertEquals(5, Json.parseToJsonElement(cuerpo).jsonObject["idReferenciaOrigen"]!!.jsonPrimitive.int)
    }

    @Test
    fun fueraDeDebugUnaDireccionHttpSeBloqueaAntesDeConectar() = runBlocking {
        // M5: CIO no consulta el network_security_config, así que el cliente lo impide
        val urls = mutableListOf<String>()
        val motor = MockEngine { peticion ->
            urls += peticion.url.toString()
            respond("OK", HttpStatusCode.OK)
        }
        val api = KtorServidorApi(HttpClienteFormat.crear(motor, permitirHttp = false), almacen)

        val http = api.probarConexion("http://10.0.2.2:8080")
        val https = api.probarConexion("https://nexo-salud.onrender.com")

        assertEquals(Resultado.Error(KtorServidorApi.SIN_HTTPS), http)
        assertTrue(https is Resultado.Exito)
        // La petición HTTP nunca llegó a salir
        assertEquals(listOf("https://nexo-salud.onrender.com/salud"), urls)
    }
}
