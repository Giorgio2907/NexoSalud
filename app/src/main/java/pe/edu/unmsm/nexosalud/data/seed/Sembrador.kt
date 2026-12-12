package pe.edu.unmsm.nexosalud.data.seed

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.edu.unmsm.nexosalud.data.auth.HashClave
import pe.edu.unmsm.nexosalud.data.local.AppDatabase
import pe.edu.unmsm.nexosalud.data.local.EscenarioMedicion
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Sembrador @Inject constructor(private val db: AppDatabase) {

    // Carga los datos iniciales que falten (usuarios, establecimientos, línea base, CIE-10)
    suspend fun sembrarSiHaceFalta() {
        // El hash cuesta CPU: solo se calcula para los usuarios que faltan,
        // y fuera del hilo principal y de la transacción.
        val usuarioDao = db.usuarioDao()
        val faltantes = DatosIniciales.usuarios.filter {
            usuarioDao.buscarPorNombre(it.nombre) == null
        }
        val hashes = withContext(Dispatchers.Default) {
            faltantes.associate { it.nombre to HashClave.crear(DatosIniciales.CLAVE_DEMO) }
        }

        db.withTransaction {
            val establecimientoDao = db.establecimientoDao()
            if (establecimientoDao.contar() == 0) {
                DatosIniciales.establecimientos.forEach { establecimientoDao.insertar(it) }
            }

            // RF15: la línea base existe antes de calcular nada
            val medicionDao = db.medicionProcesoDao()
            if (medicionDao.contar(EscenarioMedicion.LINEA_BASE) == 0) {
                establecimientoDao.buscarPorTipo(TipoEstablecimiento.CMI)?.let { cmi ->
                    medicionDao.insertar(DatosIniciales.lineaBase(cmi.id))
                }
            }

            val diagnosticoDao = db.diagnosticoCie10Dao()
            if (diagnosticoDao.contar() == 0) {
                diagnosticoDao.insertarTodos(DatosIniciales.diagnosticos)
            }

            val pacienteDao = db.pacienteDao()
            DatosIniciales.pacientes.forEach { paciente ->
                if (pacienteDao.buscarPorCodigo(paciente.codigoAnonimo) == null) {
                    pacienteDao.insertar(paciente)
                }
            }

            faltantes.forEach { demo ->
                val establecimiento = establecimientoDao.buscarPorTipo(demo.tipoEstablecimiento)
                if (establecimiento != null && usuarioDao.buscarPorNombre(demo.nombre) == null) {
                    usuarioDao.insertar(
                        UsuarioEntity(
                            idEstablecimiento = establecimiento.id,
                            nombreUsuario = demo.nombre,
                            claveHash = hashes.getValue(demo.nombre)
                        )
                    )
                }
            }
        }
    }
}