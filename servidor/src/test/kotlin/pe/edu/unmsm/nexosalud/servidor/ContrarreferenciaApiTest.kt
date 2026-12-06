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

    private suspend fun ApplicationTestBuilder.pendientes(token: String) =
        Json.parseToJsonElement(
            client.get("/api/contrarreferencias") { bearerAuth(token) }.bodyAsText()
        ).jsonArray

    private suspend fun ApplicationTestBuilder.confirmar(idOrigen: Int, token: String) =
        client.post("/api/contrarreferencias/confirmar") {
            contentType(ContentType.Application.Json)
            bearerAuth(token)
            setBody("""{"idReferenciaOrigen":$idOrigen}""")
        }

    @Test
    fun elCmiDescargaLasContrarreferenciasPendientesDeSusReferencias() = probarApi {
        val id = recibida("PAC-0510")
        contrarreferir(id, tokenDe("admin.hospital"))

        val lista = pendientes(tokenDe("admin.cmi"))

        assertEquals(1, lista.size)
        assertEquals(1, lista[0].jsonObject["idReferenciaOrigen"]!!.jsonPrimitive.int)
        assertEquals("PAC-0510", lista[0].jsonObject["codigoPaciente"]!!.jsonPrimitive.content)
    }

    @Test
    fun confirmarCierraLaReferenciaYYaNoQuedaPendiente() = probarApi {
        val id = recibida("PAC-0511")
        val tokenHospital = tokenDe("admin.hospital")
        contrarreferir(id, tokenHospital)
        val tokenCmi = tokenDe("admin.cmi")

        assertEquals(HttpStatusCode.OK, confirmar(1, tokenCmi).status)
        // Confirmar de nuevo no es un error: el resultado es el mismo
        assertEquals(HttpStatusCode.OK, confirmar(1, tokenCmi).status)

        assertTrue(pendientes(tokenCmi).isEmpty())
        val estado = Json.parseToJsonElement(
            client.get("/api/referencias/$id") { bearerAuth(tokenHospital) }.bodyAsText()
        ).jsonObject["referencia"]!!.jsonObject["estado"]!!.jsonPrimitive.content
        assertEquals("CERRADA", estado)
    }

    @Test
    fun confirmarSinContrarreferenciaDevuelve404() = probarApi {
        recibida("PAC-0512")

        assertEquals(HttpStatusCode.NotFound, confirmar(1, tokenDe("admin.cmi")).status)
        assertEquals(HttpStatusCode.NotFound, confirmar(99, tokenDe("admin.cmi")).status)
    }

    @Test
    fun elHospitalNoDescargaNiConfirma() = probarApi {
        val token = tokenDe("admin.hospital")

        assertEquals(
            HttpStatusCode.Forbidden,
            client.get("/api/contrarreferencias") { bearerAuth(token) }.status
        )
        assertEquals(HttpStatusCode.Forbidden, confirmar(1, token).status)
    }

    @Test
    fun trasCerrarseSePuedeVolverAReferirALaMismaEspecialidad() = probarApi {
        val id = recibida("PAC-0513")
        contrarreferir(id, tokenDe("admin.hospital"))
        confirmar(1, tokenDe("admin.cmi"))

        val nueva = enviar(solicitudJson(id = 2, codigo = "PAC-0513"))

        assertEquals(HttpStatusCode.Created, nueva.status)
    }
}
