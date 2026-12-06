package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository

class AuthRepositoryTest {

    private lateinit var repository: AuthRepository

    @Before
    fun preparar() {
        runBlocking {
            val establecimientos = FakeEstablecimientoDao()
            establecimientos.insertar(
                EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI)
            )
            establecimientos.insertar(
                EstablecimientoEntity(nombre = "Hospital Bernales", tipo = TipoEstablecimiento.HOSPITAL)
            )

            val usuarios = FakeUsuarioDao()
            usuarios.insertar(
                UsuarioEntity(
                    idEstablecimiento = 1,
                    nombreUsuario = "admin.cmi",
                    claveHash = HashClave.crear("Clave123!")
                )
            )
            usuarios.insertar(
                UsuarioEntity(
                    idEstablecimiento = 2,
                    nombreUsuario = "admin.hospital",
                    claveHash = HashClave.crear("Clave123!")
                )
            )
            repository = AuthRepository(usuarios, establecimientos, AuditoriaRepository(FakeRegistroAuditoriaDao()))
        }
    }

    private suspend fun errorDe(bloque: suspend () -> Unit): String? =
        try {
            bloque()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    @Test
    fun inicioCorrectoDevuelveLaSesionDelEstablecimiento() = runBlocking {
        val sesion = repository.iniciarSesion("admin.cmi", "Clave123!")

        assertEquals("CMI El Progreso", sesion.nombreEstablecimiento)
        assertTrue(sesion.esCmi)
        assertEquals(sesion, repository.sesion.value)
    }

    @Test
    fun elPerfilHospitalNoEsCmi() = runBlocking {
        val sesion = repository.iniciarSesion("admin.hospital", "Clave123!")

        assertTrue(sesion.esHospital)
        assertFalse(sesion.esCmi)
    }

    @Test
    fun normalizaElNombreDeUsuario() = runBlocking {
        val sesion = repository.iniciarSesion("  ADMIN.CMI  ", "Clave123!")

        assertEquals("admin.cmi", sesion.nombreUsuario)
    }

    @Test
    fun claveIncorrectaNoAbreSesion() = runBlocking {
        val error = errorDe { repository.iniciarSesion("admin.cmi", "otra") }

        assertEquals(AuthRepository.MENSAJE_INVALIDO, error)
        assertNull(repository.sesion.value)
    }

    @Test
    fun usuarioInexistenteDaElMismoMensajeQueClaveIncorrecta() = runBlocking {
        val error = errorDe { repository.iniciarSesion("nadie", "Clave123!") }

        assertEquals(AuthRepository.MENSAJE_INVALIDO, error)
        assertNull(repository.sesion.value)
    }

    @Test
    fun cerrarSesionLimpiaLaSesion() = runBlocking {
        repository.iniciarSesion("admin.cmi", "Clave123!")

        repository.cerrarSesion()

        assertNull(repository.sesion.value)
    }
}