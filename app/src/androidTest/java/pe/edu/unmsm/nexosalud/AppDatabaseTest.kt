package pe.edu.unmsm.nexosalud

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import pe.edu.unmsm.nexosalud.data.local.AppDatabase
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.seed.Sembrador

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {

    private lateinit var db: AppDatabase

    @Before
    fun crearBase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun cerrarBase() {
        db.close()
    }

    @Test
    fun insertaYBuscaUnPaciente() = runBlocking {
        val dao = db.pacienteDao()
        dao.insertar(PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00"))

        assertNotNull(dao.buscarPorCodigo("PAC-0001"))
        assertNull(dao.buscarPorCodigo("PAC-9999"))
    }

    @Test
    fun laBaseRechazaCodigoDePacienteDuplicado() = runBlocking {
        val dao = db.pacienteDao()
        val paciente = PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
        dao.insertar(paciente)

        try {
            dao.insertar(paciente)
            fail("La base debió rechazar el código duplicado")
        } catch (e: SQLiteConstraintException) {
            // Esperado: el índice único de codigoAnonimo hace su trabajo
        }
    }

    @Test
    fun listaPacientesDelMasNuevoAlMasAntiguo() = runBlocking {
        val dao = db.pacienteDao()
        dao.insertar(PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00"))
        dao.insertar(PacienteEntity(codigoAnonimo = "PAC-0002", fechaRegistro = "2026-11-27T08:01:00"))

        val lista = dao.listar().first()

        assertEquals("PAC-0002", lista[0].codigoAnonimo)
        assertEquals("PAC-0001", lista[1].codigoAnonimo)
    }

    @Test
    fun listarPorIdDevuelveUnoSiExisteYVaciaSiNo() = runBlocking {
        val dao = db.pacienteDao()
        val id = dao.insertar(
            PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
        ).toInt()

        assertEquals(1, dao.listarPorId(id).first().size)
        assertTrue(dao.listarPorId(9999).first().isEmpty())
    }

    @Test
    fun insertarTodosIgnoraCodigosCie10Repetidos() = runBlocking {
        val dao = db.diagnosticoCie10Dao()
        dao.insertarTodos(
            listOf(
                DiagnosticoCie10Entity(codigo = "J00", descripcion = "Rinofaringitis aguda"),
                DiagnosticoCie10Entity(codigo = "J00", descripcion = "Repetido")
            )
        )

        assertEquals(1, dao.contar())
        assertEquals("Rinofaringitis aguda", dao.buscarPorCodigo("J00")?.descripcion)
    }

    @Test
    fun guardaLaMarcaNoPertinente() = runBlocking {
        val dao = db.diagnosticoCie10Dao()
        dao.insertarTodos(
            listOf(
                DiagnosticoCie10Entity(codigo = "J00", descripcion = "A", noPertinente = true),
                DiagnosticoCie10Entity(codigo = "I10", descripcion = "B", noPertinente = false)
            )
        )

        assertTrue(dao.buscarPorCodigo("J00")!!.noPertinente)
        assertFalse(dao.buscarPorCodigo("I10")!!.noPertinente)
    }

    @Test
    fun elSembradorEsIdempotente() = runBlocking {
        val sembrador = Sembrador(db)

        sembrador.sembrarSiHaceFalta()
        sembrador.sembrarSiHaceFalta()
        sembrador.sembrarSiHaceFalta()

        assertEquals(2, db.establecimientoDao().contar())
        assertEquals(5, db.pacienteDao().listar().first().size)
        assertEquals(30, db.diagnosticoCie10Dao().contar())
    }
}