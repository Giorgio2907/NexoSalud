package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.repository.PacienteRepository
import java.time.LocalDateTime

class PacienteRepositoryTest {

    private lateinit var dao: FakePacienteDao
    private lateinit var repository: PacienteRepository

    @Before
    fun preparar() {
        dao = FakePacienteDao()
        repository = PacienteRepository(dao)
    }

    private suspend fun errorDe(bloque: suspend () -> Unit): String? =
        try {
            bloque()
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }

    @Test
    fun registraCodigoValido() = runBlocking {
        repository.registrar("PAC-0100")

        val guardados = repository.listar().first()
        assertEquals(1, guardados.size)
        assertEquals("PAC-0100", guardados[0].codigoAnonimo)
    }

    @Test
    fun normalizaMinusculasYEspaciosExternos() = runBlocking {
        repository.registrar("  pac-0200  ")

        assertEquals("PAC-0200", repository.listar().first()[0].codigoAnonimo)
    }

    @Test
    fun rechazaCodigoMuyCorto() = runBlocking {
        val error = errorDe { repository.registrar("AB") }

        assertNotNull(error)
        assertTrue(error!!.contains("4 a 20"))
        assertTrue(repository.listar().first().isEmpty())
    }

    @Test
    fun rechazaNombresConEspacio() = runBlocking {
        val error = errorDe { repository.registrar("JUAN PEREZ") }

        assertNotNull(error)
        assertTrue(repository.listar().first().isEmpty())
    }

    @Test
    fun rechazaCaracteresEspeciales() = runBlocking {
        assertNotNull(errorDe { repository.registrar("PAC@0001") })
        assertNotNull(errorDe { repository.registrar("PÁC-0001") })
    }

    @Test
    fun rechazaCodigoDuplicadoSinImportarMayusculas() = runBlocking {
        repository.registrar("PAC-0300")

        val error = errorDe { repository.registrar("pac-0300") }

        assertEquals("Ya existe un paciente con ese código", error)
        assertEquals(1, repository.listar().first().size)
    }

    @Test
    fun guardaFechaEnFormatoIso() = runBlocking {
        repository.registrar("PAC-0400")

        val fecha = repository.listar().first()[0].fechaRegistro
        assertNotNull(LocalDateTime.parse(fecha))
        assertNull(fecha.find { it == ' ' })
    }

    @Test
    fun listarPorIdEncuentraAlPacienteRegistrado() = runBlocking {
        val id = repository.registrar("PAC-0500").toInt()

        val resultado = repository.listarPorId(id).first()

        assertEquals(1, resultado.size)
        assertEquals("PAC-0500", resultado[0].codigoAnonimo)
    }

    @Test
    fun listarPorIdDevuelveListaVaciaSiElPacienteNoExiste() = runBlocking {
        repository.registrar("PAC-0600")

        assertTrue(repository.listarPorId(9999).first().isEmpty())
    }

    @Test
    fun siElFlowFallaSeDevuelveListaVaciaEnVezDeCerrarLaApp() = runBlocking {
        val daoQueFalla = object : PacienteDao by FakePacienteDao() {
            override fun listarPorId(id: Int): Flow<List<PacienteEntity>> =
                flow { throw IllegalStateException("fallo simulado") }
        }

        val resultado = PacienteRepository(daoQueFalla).listarPorId(1).first()

        assertTrue(resultado.isEmpty())
    }

    @Test
    fun rechazaIntentosDeInyeccionSqlEnElCodigoYNoGuardaNada() = runBlocking {
        val intentos = listOf("1 OR 1=1", "'; DROP TABLE paciente; --", "PAC-1' OR '1'='1")

        intentos.forEach { assertNotNull(errorDe { repository.registrar(it) }) }

        assertTrue(repository.listar().first().isEmpty())
    }
}