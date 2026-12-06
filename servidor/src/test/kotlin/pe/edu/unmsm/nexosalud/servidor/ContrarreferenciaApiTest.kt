package pe.edu.unmsm.nexosalud.servidor

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContrarreferenciaApiTest {

    @BeforeTest
    fun preparar() = Pruebas.prepararBase()

    private suspend fun ApplicationTestBuilder.enviar(json: String): HttpResponse =
        client.post("/api/referencias") {
            contentType(ContentType.Application.Json)
            bearerAuth(tokenDe("admin.cmi"))
            setBody(json)
        }

    private suspend fun ApplicationTestBuilder.recibida(codigo: String = "PAC-0500"): Int =
        Json.parseToJsonElement(enviar(solicitudJson(codigo = codigo)).bodyAsText())
            .jsonObject["idServidor"]!!.jsonPrimitive.int

    private suspend fun ApplicationTestBuilder.contrarreferir(
        id: Int,
        token: String,
        indicaciones: String = "Control por consultorio externo en 30 días"
    ): HttpResponse = client.post("/api/referencias/$id/contrarreferencia") {
        contentType(ContentType.Application.Json)
        bearerAuth(token)
        setBody("""{"indicaciones":"$indicaciones"}""")
    }

    @Test
    fun elHospitalRegistraLaContrarreferenciaYLaReferenciaPasaAContrarreferida() = probarApi {
        val id = recibida()
        val token = tokenDe("admin.hospital")

        val respuesta = contrarreferir(id, token)

        assertEquals(HttpStatusCode.Created, respuesta.status)
        val detalle = Json.parseToJsonElement(
            client.get("/api/referencias/$id") { bearerAuth(token) }.bodyAsText()
        ).jsonObject["referencia"]!!.jsonObject
        assertEquals("CONTRARREFERIDA", detalle["estado"]!!.jsonPrimitive.content)
        assertEquals(
            "Control por consultorio externo en 30 días",
            detalle["contrarreferenciaIndicaciones"]!!.jsonPrimitive.content
        )
    }

    @Test
    fun noSePuedeRegistrarDosVeces() = probarApi {
        val id = recibida()
        val token = tokenDe("admin.hospital")
        contrarreferir(id, token)

        val segunda = contrarreferir(id, token, "Otra indicación distinta")

        assertEquals(HttpStatusCode.Conflict, segunda.status)
    }

    @Test
    fun elCmiNoPuedeRegistrarContrarreferencias() = probarApi {
        val id = recibida()

        assertEquals(HttpStatusCode.Forbidden, contrarreferir(id, tokenDe("admin.cmi")).status)
    }

    @Test
    fun indicacionesDemasiadoCortasSeRechazan() = probarApi {
        val id = recibida()

        val respuesta = contrarreferir(id, tokenDe("admin.hospital"), "  ok  ")

        assertEquals(HttpStatusCode.BadRequest, respuesta.status)
    }

    @Test
    fun unaReferenciaInexistenteDevuelve404() = probarApi {
        assertEquals(HttpStatusCode.NotFound, contrarreferir(999, tokenDe("admin.hospital")).status)
    }

    @Test
    fun laContrarreferenciaQuedaEnLaAuditoria() = probarApi {
        val id = recibida("PAC-0501")
        val token = tokenDe("admin.hospital")
        contrarreferir(id, token)

        val lista = Json.parseToJsonElement(
            client.get("/api/auditoria?paciente=PAC-0501") { bearerAuth(token) }.bodyAsText()
        ).jsonArray

        assertTrue(lista.any {
            it.jsonObject["accion"]!!.jsonPrimitive.content == "REGISTRO_CONTRARREFERENCIA"
        })
    }

    @Test
    fun elServidorRechazaUnaReferenciaActivaDuplicadaConOtroId() = probarApi {
        recibida("PAC-0502")

        val repetida = enviar(solicitudJson(id = 2, codigo = "PAC-0502"))
        val otraEspecialidad = enviar(solicitudJson(id = 3, codigo = "PAC-0502", especialidad = "Neurología"))

        assertEquals(HttpStatusCode.Conflict, repetida.status)
        assertTrue(repetida.bodyAsText().contains("activa"))
        assertEquals(HttpStatusCode.Created, otraEspecialidad.status)
    }
}
