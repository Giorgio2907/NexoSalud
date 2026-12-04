package pe.edu.unmsm.nexosalud.servidor

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.transactions.transaction
import pe.edu.unmsm.nexosalud.servidor.database.UsuarioServidorTabla
import pe.edu.unmsm.nexosalud.servidor.modelo.Roles
import pe.edu.unmsm.nexosalud.servidor.seguridad.ServicioToken
import java.time.Instant
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AutenticacionApiTest {

    @BeforeTest
    fun preparar() = Pruebas.prepararBase()

    private suspend fun ApplicationTestBuilder.postConToken(ruta: String, token: String, cuerpo: String) =
        client.post(ruta) {
            contentType(ContentType.Application.Json)
            bearerAuth(token)
            setBody(cuerpo)
        }

    @Test
    fun elLoginCorrectoDevuelveTokenRolYEstablecimiento() = probarApi {
        val respuesta = iniciarSesion("admin.cmi")

        assertEquals(HttpStatusCode.OK, respuesta.status)
        val json = Json.parseToJsonElement(respuesta.bodyAsText()).jsonObject
        assertTrue(json["token"]!!.jsonPrimitive.content.isNotBlank())
        assertEquals(Roles.CMI, json["rol"]!!.jsonPrimitive.content)
        assertEquals("CMI El Progreso", json["establecimiento"]!!.jsonPrimitive.content)
        assertTrue(json["expiraEnEpoch"]!!.jsonPrimitive.long > Instant.now().epochSecond)
    }

    @Test
    fun elLoginNoRevelaSiElUsuarioExiste() = probarApi {
        val claveMala = iniciarSesion("admin.cmi", "mala")
        val inexistente = iniciarSesion("nadie", "mala")

        assertEquals(HttpStatusCode.Unauthorized, claveMala.status)
        assertEquals(HttpStatusCode.Unauthorized, inexistente.status)
        assertEquals(claveMala.bodyAsText(), inexistente.bodyAsText())
    }

    @Test
    fun cincoFallosBloqueanElLoginConUn429() = probarApi {
        repeat(5) { iniciarSesion("admin.cmi", "mala") }

        // Ni la clave correcta entra mientras dura el bloqueo
        val bloqueado = iniciarSesion("admin.cmi")

        assertEquals(HttpStatusCode.TooManyRequests, bloqueado.status)
        assertNotNull(bloqueado.headers[HttpHeaders.RetryAfter])
    }

    @Test
    fun laRaizYLaSaludSonPublicas() = probarApi {
        assertEquals(HttpStatusCode.OK, client.get("/").status)
        assertEquals(HttpStatusCode.OK, client.get("/salud").status)
    }

    @Test
    fun sinTokenLasRutasProtegidasResponden401() = probarApi {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/referencias").status)
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/referencias/1").status)
        assertEquals(HttpStatusCode.Unauthorized, client.post("/api/referencias").status)
        assertEquals(HttpStatusCode.Unauthorized, client.post("/api/autorizaciones/revocar").status)
        assertEquals(HttpStatusCode.Unauthorized, client.post("/api/auth/logout").status)
    }

    @Test
    fun unTokenFalsoOFirmadoConOtroSecretoResponde401() = probarApi {
        val ajeno = ServicioToken("otro-secreto-distinto-de-al-menos-32-caracteres")
            .emitir("admin.hospital", Roles.HOSPITAL, "Hospital").valor

        val basura = client.get("/api/referencias") { bearerAuth("esto.no.es.un.token") }
        val firmaAjena = client.get("/api/referencias") { bearerAuth(ajeno) }

        assertEquals(HttpStatusCode.Unauthorized, basura.status)
        assertEquals(HttpStatusCode.Unauthorized, firmaAjena.status)
    }

    @Test
    fun unTokenVencidoResponde401() = probarApi {
        val vencido = ServicioToken(Pruebas.SECRETO).emitir(
            "admin.hospital", Roles.HOSPITAL, "Hospital", Instant.now().minusSeconds(7_200)
        ).valor

        val respuesta = client.get("/api/referencias") { bearerAuth(vencido) }

        assertEquals(HttpStatusCode.Unauthorized, respuesta.status)
    }

    @Test
    fun rechazaUnTokenSinVencimiento() = probarApi {
        val sinVencimiento = JWT.create()
            .withIssuer(ServicioToken.EMISOR)
            .withAudience(ServicioToken.AUDIENCIA)
            .withJWTId("sin-vencimiento")
            .withClaim("usuario", "admin.hospital")
            .withClaim("rol", Roles.HOSPITAL)
            .withClaim("establecimiento", "Hospital")
            .sign(Algorithm.HMAC256(Pruebas.SECRETO))

        val respuesta = client.get("/api/referencias") { bearerAuth(sinVencimiento) }

        assertEquals(HttpStatusCode.Unauthorized, respuesta.status)
    }

    @Test
    fun elHospitalNoPuedeEnviarReferencias() = probarApi {
        val respuesta = postConToken("/api/referencias", tokenDe("admin.hospital"), "{}")

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
    }

    @Test
    fun elCmiNoPuedeConsultarLasReferenciasRecibidas() = probarApi {
        val token = tokenDe("admin.cmi")

        val lista = client.get("/api/referencias") { bearerAuth(token) }
        val detalle = client.get("/api/referencias/1") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Forbidden, lista.status)
        assertEquals(HttpStatusCode.Forbidden, detalle.status)
    }

    @Test
    fun unCmiNoPuedeEnviarEnNombreDeOtroEstablecimiento() = probarApi {
        val respuesta = postConToken(
            "/api/referencias", tokenDe("admin.cmi"), """{"origen":"Otro CMI"}"""
        )

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
    }

    @Test
    fun unCmiNoPuedeRevocarLaAutorizacionDeOtroOrigen() = probarApi {
        val respuesta = postConToken(
            "/api/autorizaciones/revocar", tokenDe("admin.cmi"),
            """{"origen":"Otro CMI","idAutorizacionOrigen":1}"""
        )

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
    }

    @Test
    fun unRolInventadoEnElCuerpoNoDaPermisos() = probarApi {
        // El rol sale del token firmado, nunca de lo que diga el móvil
        val respuesta = postConToken(
            "/api/referencias", tokenDe("admin.hospital"), """{"rol":"CMI"}"""
        )

        assertEquals(HttpStatusCode.Forbidden, respuesta.status)
    }

    @Test
    fun elCierreDeSesionRevocaElTokenAlInstante() = probarApi {
        val token = tokenDe("admin.hospital")
        assertEquals(
            HttpStatusCode.OK, client.get("/api/referencias") { bearerAuth(token) }.status
        )

        val cierre = client.post("/api/auth/logout") { bearerAuth(token) }

        assertEquals(HttpStatusCode.OK, cierre.status)
        assertEquals(
            HttpStatusCode.Unauthorized, client.get("/api/referencias") { bearerAuth(token) }.status
        )
    }

    @Test
    fun unUsuarioEliminadoPierdeElAccesoConSuTokenVigente() = probarApi {
        val token = tokenDe("admin.hospital")
        transaction {
            UsuarioServidorTabla.deleteWhere { UsuarioServidorTabla.nombreUsuario eq "admin.hospital" }
        }

        val respuesta = client.get("/api/referencias") { bearerAuth(token) }

        assertEquals(HttpStatusCode.Unauthorized, respuesta.status)
    }
}
