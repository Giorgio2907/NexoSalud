package pe.edu.unmsm.nexosalud

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pe.edu.unmsm.nexosalud.data.local.AppDatabase

@RunWith(AndroidJUnit4::class)
class MigracionTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun laMigracionDeLaVersion2ALa3ConservaLosDatosYCreaLaTablaAutorizacion() {
        // 1. Se crea una base en la versión 2, con datos reales
        helper.createDatabase(NOMBRE, 2).apply {
            execSQL(
                "INSERT INTO establecimiento (id_establecimiento, nombre, tipo, url_api) " +
                    "VALUES (1, 'CMI El Progreso', 'CMI', '')"
            )
            execSQL(
                "INSERT INTO paciente (id_paciente, codigo_anonimizado, fecha_registro) " +
                    "VALUES (1, 'PAC-0001', '2026-11-27T08:00:00')"
            )
            execSQL(
                "INSERT INTO usuario (id_usuario, id_establecimiento, nombre_usuario, clave_hash) " +
                    "VALUES (1, 1, 'admin.cmi', 'hash')"
            )
            close()
        }

        // 2. Se migra a la versión 3 y Room valida que el esquema coincide con 3.json
        val db = helper.runMigrationsAndValidate(NOMBRE, 3, true)

        // 3. Los datos siguen ahí
        db.query("SELECT COUNT(*) FROM paciente").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }

        // 4. La tabla nueva existe, está vacía y acepta filas
        db.query("SELECT COUNT(*) FROM autorizacion").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
        db.execSQL(
            "INSERT INTO autorizacion (id_autorizacion, id_paciente, id_establecimiento_autorizado, " +
                "id_usuario_registro, fecha_inicio, fecha_fin, estado) " +
                "VALUES (1, 1, 1, 1, '2026-11-27T10:00:00', '2026-12-27T10:00:00', 'VIGENTE')"
        )
        db.query("SELECT COUNT(*) FROM autorizacion").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
    }

    private companion object {
        const val NOMBRE = "migracion-test"
        const val NOMBRE_4 = "migracion-test-4"
        const val NOMBRE_5 = "migracion-test-5"
    }

    @Test
    fun laMigracionDeLaVersion3ALa4ConservaLosDatosYCreaAuditoriaYContrarreferencia() {
        helper.createDatabase(NOMBRE_4, 3).apply {
            execSQL(
                "INSERT INTO establecimiento (id_establecimiento, nombre, tipo, url_api) " +
                    "VALUES (1, 'CMI El Progreso', 'CMI', '')"
            )
            execSQL(
                "INSERT INTO paciente (id_paciente, codigo_anonimizado, fecha_registro) " +
                    "VALUES (1, 'PAC-0001', '2026-12-05T08:00:00')"
            )
            execSQL(
                "INSERT INTO usuario (id_usuario, id_establecimiento, nombre_usuario, clave_hash) " +
                    "VALUES (1, 1, 'admin.cmi', 'hash')"
            )
            execSQL(
                "INSERT INTO autorizacion (id_autorizacion, id_paciente, id_establecimiento_autorizado, " +
                    "id_usuario_registro, fecha_inicio, fecha_fin, estado) " +
                    "VALUES (1, 1, 1, 1, '2026-12-05T08:00:00', '2027-01-05T08:00:00', 'VIGENTE')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(NOMBRE_4, 4, true)

        db.query("SELECT COUNT(*) FROM autorizacion").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.execSQL(
            "INSERT INTO registro_auditoria (id_usuario, id_paciente, fecha_hora, accion, resultado) " +
                "VALUES (1, 1, '2026-12-05T09:00:00', 'ENVIO_REFERENCIA', 'DENEGADO')"
        )
        db.query("SELECT COUNT(*) FROM registro_auditoria").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM contrarreferencia").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun laMigracionDeLaVersion4ALa5ConservaLosDatosYCreaMedicionProceso() {
        helper.createDatabase(NOMBRE_5, 4).apply {
            execSQL(
                "INSERT INTO establecimiento (id_establecimiento, nombre, tipo, url_api) " +
                    "VALUES (1, 'CMI El Progreso', 'CMI', '')"
            )
            execSQL(
                "INSERT INTO paciente (id_paciente, codigo_anonimizado, fecha_registro) " +
                    "VALUES (1, 'PAC-0001', '2026-12-21T08:00:00')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(NOMBRE_5, 5, true)

        db.query("SELECT COUNT(*) FROM paciente").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        // Una fila con "sin dato" en los indicadores que no se conocen
        db.execSQL(
            "INSERT INTO medicion_proceso (id_establecimiento, escenario, " +
                "pct_referencias_incompletas, pct_no_pertinentes, contrarreferencias_por_100, " +
                "pct_accesos_autorizados, pct_examenes_repetidos, pasos_registro, " +
                "tiempo_registro_min, fecha_registro, fuente) " +
                "VALUES (1, 'LINEA_BASE', 16.9, 8.4, 0.06, NULL, NULL, NULL, NULL, " +
                "'2019-10-31T00:00:00', 'Informe')"
        )
        db.query("SELECT COUNT(*) FROM medicion_proceso WHERE pct_examenes_repetidos IS NULL").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
    }
}
