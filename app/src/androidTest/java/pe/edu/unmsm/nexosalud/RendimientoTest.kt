package pe.edu.unmsm.nexosalud

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.AppDatabase
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.ReferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaEntity
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.repository.AuditoriaRepository
import pe.edu.unmsm.nexosalud.data.repository.AuthRepository
import pe.edu.unmsm.nexosalud.data.repository.PanelRepository

// RNF15: las consultas responden en menos de 2 segundos con hasta 10 000 registros
@RunWith(AndroidJUnit4::class)
class RendimientoTest {

    private lateinit var db: AppDatabase
    private var cmi = 0
    private var usuario = 0

    @Before
    fun crearBaseConVolumen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

        cmi = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI El Progreso", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val hospital = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "Hospital Bernales", tipo = TipoEstablecimiento.HOSPITAL)
        ).toInt()
        usuario = db.usuarioDao().insertar(
            UsuarioEntity(idEstablecimiento = cmi, nombreUsuario = "admin.cmi", claveHash = HashClave.crear(CLAVE))
        ).toInt()

        db.withTransaction {
            // 500 pacientes con su resumen: medicamentos y resultados, y alergia solo en los pares
            val pacientes = (1..PACIENTES).map { n ->
                val id = db.pacienteDao().insertar(
                    PacienteEntity(codigoAnonimo = "PAC-%05d".format(n), fechaRegistro = "2026-12-21T08:00:00")
                ).toInt()
                val tipos = buildList {
                    add(TipoItem.DIAGNOSTICO); add(TipoItem.MEDICAMENTO); add(TipoItem.RESULTADO)
                    if (n % 2 == 0) add(TipoItem.ALERGIA)
                }
                db.resumenClinicoDao().guardarCompleto(
                    ResumenClinicoEntity(idPaciente = id, idEstablecimientoOrigen = cmi, fechaGeneracion = "2026-12-21T09:00:00"),
                    tipos.map { ItemClinicoEntity(idResumen = 0, tipo = it, descripcion = "Dato", fechaRegistro = "2026-12-21T09:00:00") }
                )
                id
            }

            // 2 000 referencias: 3 de cada 4 enviadas y 1 de cada 4 con contrarreferencia
            repeat(REFERENCIAS) { i ->
                val estado = if (i % 4 == 0) EstadoReferencia.REGISTRADA else EstadoReferencia.ENVIADA
                val id = db.referenciaDao().insertar(
                    ReferenciaEntity(
                        idPaciente = pacientes[i % PACIENTES], idEstablecimientoOrigen = cmi,
                        idEstablecimientoDestino = hospital, especialidadSolicitada = "Cardiología",
                        fecha = "2026-12-21T10:00:00", estado = estado
                    )
                ).toInt()
                if (i % 4 == 1) {
                    db.contrarreferenciaDao().insertar(
                        ContrarreferenciaEntity(idReferencia = id, indicaciones = "Control", fechaEnvio = "2026-12-22T10:00:00")
                    )
                }
            }

            // 10 000 registros de auditoría, repartidos en 10 días
            repeat(REGISTROS) { i ->
                db.registroAuditoriaDao().insertar(
                    RegistroAuditoriaEntity(
                        idUsuario = usuario,
                        idPaciente = pacientes[i % PACIENTES],
                        fechaHora = "2026-12-%02dT%02d:%02d:00".format(10 + i % 10, (i / 60) % 24, i % 60),
                        accion = AccionAuditoria.ENVIO_REFERENCIA,
                        resultado = if (i % 5 == 0) ResultadoAuditoria.DENEGADO else ResultadoAuditoria.PERMITIDO,
                        detalle = "Referencia ${i % REFERENCIAS + 1} a Hospital Bernales"
                    )
                )
            }
        }
    }

    @After
    fun cerrarBase() {
        db.close()
    }

    private inline fun <T> medir(nombre: String, bloque: () -> T): Pair<T, Long> {
        val inicio = System.nanoTime()
        val resultado = bloque()
        val ms = (System.nanoTime() - inicio) / 1_000_000
        Log.i("RENDIMIENTO", "$nombre: $ms ms")
        return resultado to ms
    }

    @Test
    fun filtrarLaAuditoriaCon10000RegistrosTardaMenosDe2Segundos() = runBlocking {
        val dao = db.registroAuditoriaDao()

        val (todo, msTodo) = medir("Auditoría sin filtros") {
            dao.filtrarDetalle(null, null, null, null, null).first()
        }
        val (filtrado, msFiltrado) = medir("Auditoría con filtros") {
            dao.filtrarDetalle(
                "2026-12-15T00:00:00", "2026-12-15T23:59:59", "admin.cmi", null, ResultadoAuditoria.DENEGADO
            ).first()
        }

        // La pantalla muestra como máximo 500 filas
        assertEquals(500, todo.size)
        assertTrue(filtrado.isNotEmpty())
        assertTrue("Sin filtros tardó $msTodo ms", msTodo < LIMITE_MS)
        assertTrue("Con filtros tardó $msFiltrado ms", msFiltrado < LIMITE_MS)
    }

    @Test
    fun calcularElPanelCon2000ReferenciasTardaMenosDe2Segundos() = runBlocking {
        val auth = AuthRepository(db.usuarioDao(), db.establecimientoDao(), AuditoriaRepository(db.registroAuditoriaDao()))
        auth.iniciarSesion("admin.cmi", CLAVE)
        val panel = PanelRepository(
            db.referenciaDao(), db.resumenClinicoDao(), db.contrarreferenciaDao(),
            db.registroAuditoriaDao(), db.medicionProcesoDao(), auth
        )

        val (r, ms) = medir("Panel con 2 000 referencias") { panel.calcular() }

        assertEquals(1_500, r.enviadas)
        // Las enviadas con i % 4 == 2 caen en pacientes sin alergia: 500 de 1 500 incompletas
        assertEquals(33.33, r.pctIncompletas!!, 0.0)
        assertEquals(33.33, r.contrarreferenciasPor100!!, 0.0)
        assertTrue("El panel tardó $ms ms", ms < LIMITE_MS)
    }

    private companion object {
        const val CLAVE = "Clave123!"
        const val PACIENTES = 500
        const val REFERENCIAS = 2_000
        const val REGISTROS = 10_000
        const val LIMITE_MS = 2_000L
    }
}
