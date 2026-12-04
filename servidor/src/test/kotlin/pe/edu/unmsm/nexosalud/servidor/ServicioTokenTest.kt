package pe.edu.unmsm.nexosalud.servidor

import com.auth0.jwt.exceptions.JWTVerificationException
import pe.edu.unmsm.nexosalud.servidor.modelo.Roles
import pe.edu.unmsm.nexosalud.servidor.seguridad.ServicioToken
import java.time.Instant
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ServicioTokenTest {

    private val servicio = ServicioToken(Pruebas.SECRETO)

    @Test
    fun emiteUnTokenVerificableConSusDatos() {
        val token = servicio.emitir("admin.cmi", Roles.CMI, "CMI El Progreso")

        val datos = servicio.verificador.verify(token.valor)

        assertEquals("admin.cmi", datos.getClaim("usuario").asString())
        assertEquals(Roles.CMI, datos.getClaim("rol").asString())
        assertEquals("CMI El Progreso", datos.getClaim("establecimiento").asString())
        assertNotNull(datos.id)
        // Vida de 30 minutos
        val vida = token.expiraEnEpoch - Instant.now().epochSecond
        assertTrue(vida in 1700..1800)
    }

    @Test
    fun unTokenVencidoNoVerifica() {
        val vencido = servicio.emitir(
            "admin.cmi", Roles.CMI, "CMI", Instant.now().minusSeconds(7_200)
        )

        assertFailsWith<JWTVerificationException> { servicio.verificador.verify(vencido.valor) }
    }

    @Test
    fun unTokenFirmadoConOtroSecretoNoVerifica() {
        val ajeno = ServicioToken("otro-secreto-distinto-de-al-menos-32-caracteres")
            .emitir("admin.cmi", Roles.CMI, "CMI")

        assertFailsWith<JWTVerificationException> { servicio.verificador.verify(ajeno.valor) }
    }

    @Test
    fun unTokenConLosDatosAlteradosNoVerifica() {
        val original = servicio.emitir("admin.cmi", Roles.CMI, "CMI").valor
        val partes = original.split(".")
        val datosFalsos = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"rol":"HOSPITAL"}""".toByteArray())
        val manipulado = "${partes[0]}.$datosFalsos.${partes[2]}"

        assertFailsWith<JWTVerificationException> { servicio.verificador.verify(manipulado) }
    }

    @Test
    fun cadaServicioAleatorioTieneSuPropioSecreto() {
        val a = ServicioToken.aleatorio()
        val b = ServicioToken.aleatorio()
        val tokenDeA = a.emitir("admin.cmi", Roles.CMI, "CMI")

        assertFailsWith<JWTVerificationException> { b.verificador.verify(tokenDeA.valor) }
    }
}
