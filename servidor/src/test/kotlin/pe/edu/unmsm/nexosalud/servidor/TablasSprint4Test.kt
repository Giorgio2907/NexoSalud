package pe.edu.unmsm.nexosalud.servidor

import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import pe.edu.unmsm.nexosalud.servidor.database.AuditoriaServidorTabla
import pe.edu.unmsm.nexosalud.servidor.database.ContrarreferenciaTabla
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TablasSprint4Test {

    @BeforeTest
    fun preparar() = Pruebas.prepararBase()

    @Test
    fun laBaseCreaLasTablasDeAuditoriaYContrarreferenciaVacias() {
        transaction {
            assertEquals(0L, AuditoriaServidorTabla.selectAll().count())
            assertEquals(0L, ContrarreferenciaTabla.selectAll().count())
        }
    }

    @Test
    fun laAuditoriaGuardaUnAccesoDenegadoSinPaciente() {
        transaction {
            AuditoriaServidorTabla.insert {
                it[usuario] = "usuario.prueba"
                it[fechaHora] = "2026-12-05T09:00:00"
                it[accion] = "INICIO_SESION"
                it[resultado] = "DENEGADO"
            }
            assertEquals(1L, AuditoriaServidorTabla.selectAll().count())
        }
    }
}
