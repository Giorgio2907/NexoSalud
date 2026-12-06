package pe.edu.unmsm.nexosalud.servidor

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuditoriaApiTest {

    @BeforeTest
    fun preparar() = Pruebas.prepararBase()

    private fun campo(fila: JsonElement, nombre: String): String? =
        fila.jsonObject[nombre]?.jsonPrimitive?.contentOrNull

    private suspend fun ApplicationTestBuilder.auditoria(token: String, filtro: String = ""): JsonArray =
        Json.parseToJsonElement(
            client.get("/api/auditoria$filtro") { bearerAuth(token) }.bodyAsText()
        ).jsonArray

    private suspend fun ApplicationTestBuilder.enviar(token: String, json: String) =
        client.post("/api/referencias") {
            contentType(ContentType.Application.Json)
            bearerAuth(token)
            setBody(json)
        }

    @Test
    fun unInicioDeSesionFallidoQuedaRegistradoComoDenegado() = probarApi {
        iniciarSesion("admin.cmi", "ClaveIncorrecta1!")

        val lista = auditoria(tokenDe("admin.hospital"), "?resultado=DENEGADO")

        assertEquals(1, lista.size)
        assertEquals("INICIO_SESION", campo(lista[0], "accion"))
        assertEquals("admin.cmi", campo(lista[0], "usuario"))
    }

    @Test
    fun elEnvioYLaLecturaDelResumenQuedanPermitidosConElPaciente() = probarApi {
        val id = Json.parseToJsonElement(
            enviar(tokenDe("admin.cmi"), solicitudJson(codigo = "PAC-0400")).bodyAsText()
        ).jsonObject["idServidor"]!!.jsonPrimitive.int
        val tokenHospital = tokenDe("admin.hospital")
        client.get("/api/referencias/$id") { bearerAuth(tokenHospital) }

        // El filtro por paciente no distingue mayúsculas
        val lista = auditoria(tokenHospital, "?paciente=pac-0400")

        assertEquals(2, lista.size)
        assertEquals("CONSULTA_RESUMEN", campo(lista[0], "accion"))
        assertEquals("PERMITIDO", campo(lista[0], "resultado"))
        assertEquals("admin.hospital", campo(lista[0], "usuario"))
        assertEquals("ENVIO_REFERENCIA", campo(lista[1], "accion"))
        assertEquals("admin.cmi", campo(lista[1], "usuario"))
    }

    @Test
    fun leerElResumenTrasLaRevocacionQuedaDenegadoConElPaciente() = probarApi {
        val tokenCmi = tokenDe("admin.cmi")
        val id = Json.parseToJsonElement(
            enviar(tokenCmi, solicitudJson(codigo = "PAC-0401")).bodyAsText()
        ).jsonObject["idServidor"]!!.jsonPrimitive.int
        client.post("/api/autorizaciones/revocar") {
            contentType(ContentType.Application.Json)
            bearerAuth(tokenCmi)
            setBody("""{"origen":"CMI El Progreso","idAutorizacionOrigen":1}""")
        }
        val tokenHospital = tokenDe("admin.hospital")
        val denegada = client.get("/api/referencias/$id") { bearerAuth(tokenHospital) }
        assertEquals(HttpStatusCode.Forbidden, denegada.status)

        val lista = auditoria(tokenHospital, "?resultado=DENEGADO")

        assertEquals(1, lista.size)
        assertEquals("CONSULTA_RESUMEN", campo(lista[0], "accion"))
        assertEquals("PAC-0401", campo(lista[0], "codigoPaciente"))
        val todo = auditoria(tokenHospital)
        assertTrue(todo.any { campo(it, "accion") == "REVOCACION_AUTORIZACION" })
    }

    @Test
    fun unEnvioSinAutorizacionVigenteQuedaDenegado() = probarApi {
        val respuesta = enviar(tokenDe("admin.cmi"), solicitudJson(codigo = "PAC-0402", diasFin = -1))
        assertEquals(HttpStatusCode.Forbidden, respuesta.status)

        val lista = auditoria(tokenDe("admin.hospital"), "?resultado=DENEGADO")

        assertEquals(1, lista.size)
        assertEquals("ENVIO_REFERENCIA", campo(lista[0], "accion"))
        assertEquals("PAC-0402", campo(lista[0], "codigoPaciente"))
    }

    @Test
    fun elCmiNoPuedeLeerLaAuditoriaYElIntentoQuedaRegistrado() = probarApi {
        val tokenCmi = tokenDe("admin.cmi")
        val respuesta = client.get("/api/auditoria") { bearerAuth(tokenCmi) }
        assertEquals(HttpStatusCode.Forbidden, respuesta.status)

        val lista = auditoria(tokenDe("admin.hospital"), "?resultado=DENEGADO&usuario=admin.cmi")

        assertEquals(1, lista.size)
        assertEquals("ACCESO_NO_PERMITIDO", campo(lista[0], "accion"))
        assertEquals("GET /api/auditoria", campo(lista[0], "detalle"))
    }

    @Test
    fun elFiltroPorFechaDejaFueraOtrosDias() = probarApi {
        val token = tokenDe("admin.hospital")

        assertTrue(auditoria(token).isNotEmpty())
        assertTrue(
            auditoria(token, "?desde=2000-01-01T00:00:00&hasta=2000-01-01T23:59:59").isEmpty()
        )
    }
}
