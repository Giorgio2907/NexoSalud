package pe.edu.unmsm.nexosalud.servidor

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FlujoCompletoTest {

    @BeforeTest
    fun preparar() = Pruebas.prepararBase()

    @Test
    fun elFlujoCompletoDeUnaReferenciaDeExtremoAExtremo() = probarApi {
        // 1. El CMI inicia sesión y envía una referencia con una autorización vigente
        val tokenCmi = tokenDe("admin.cmi")
        val envio = client.post("/api/referencias") {
            contentType(ContentType.Application.Json)
            bearerAuth(tokenCmi)
            setBody(solicitudJson(codigo = "PAC-0300"))
        }
        assertEquals(HttpStatusCode.Created, envio.status)
        val id = Json.parseToJsonElement(envio.bodyAsText())
            .jsonObject["idServidor"]!!.jsonPrimitive.int

        // 2. El hospital inicia sesión, ve la referencia vigente y abre el resumen
        val tokenHospital = tokenDe("admin.hospital")
        val lista = Json.parseToJsonElement(
            client.get("/api/referencias") { bearerAuth(tokenHospital) }.bodyAsText()
        ).jsonArray
        assertEquals(1, lista.size)
        assertEquals("VIGENTE", lista[0].jsonObject["autorizacionEstado"]!!.jsonPrimitive.content)
        val abierta = client.get("/api/referencias/$id") { bearerAuth(tokenHospital) }
        assertEquals(HttpStatusCode.OK, abierta.status)
        assertTrue(abierta.bodyAsText().contains("Bundle"))

        // 3. El CMI revoca la autorización: el hospital pierde el acceso al instante
        val revocacion = client.post("/api/autorizaciones/revocar") {
            contentType(ContentType.Application.Json)
            bearerAuth(tokenCmi)
            setBody("""{"origen":"CMI El Progreso","idAutorizacionOrigen":1}""")
        }
        assertEquals(HttpStatusCode.OK, revocacion.status)
        val denegada = client.get("/api/referencias/$id") { bearerAuth(tokenHospital) }
        assertEquals(HttpStatusCode.Forbidden, denegada.status)
        assertFalse(denegada.bodyAsText().contains("resourceType"))
        val listaFinal = Json.parseToJsonElement(
            client.get("/api/referencias") { bearerAuth(tokenHospital) }.bodyAsText()
        ).jsonArray
        assertEquals("REVOCADA", listaFinal[0].jsonObject["autorizacionEstado"]!!.jsonPrimitive.content)

        // 4. El hospital cierra sesión: su token deja de servir
        val cierre = client.post("/api/auth/logout") { bearerAuth(tokenHospital) }
        assertEquals(HttpStatusCode.OK, cierre.status)
        val trasElCierre = client.get("/api/referencias") { bearerAuth(tokenHospital) }
        assertEquals(HttpStatusCode.Unauthorized, trasElCierre.status)
    }
}