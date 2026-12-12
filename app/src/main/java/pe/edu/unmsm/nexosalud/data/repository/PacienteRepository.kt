package pe.edu.unmsm.nexosalud.data.repository

import kotlinx.coroutines.flow.Flow
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import android.util.Log
import kotlinx.coroutines.flow.catch

class PacienteRepository @Inject constructor(private val dao: PacienteDao) {

    // Devuelve el paciente con ese id; si falla, una lista vacía
    fun listarPorId(id: Int): Flow<List<PacienteEntity>> =
        dao.listarPorId(id).catch { e ->
            Log.e("ROOM", "Error al listar paciente", e)
            emit(emptyList())
        }
    // Lista todos los pacientes
    fun listar(): Flow<List<PacienteEntity>> = dao.listar()

    // Valida el código y registra un paciente nuevo
    suspend fun registrar(codigo: String): Long {
        val limpio = codigo.trim().uppercase()

        require(limpio.matches(Regex("^[A-Z0-9-]{4,20}$"))) {
            "El código debe tener de 4 a 20 caracteres: letras, números o guion"
        }
        require(dao.buscarPorCodigo(limpio) == null) {
            "Ya existe un paciente con ese código"
        }

        return dao.insertar(
            PacienteEntity(codigoAnonimo = limpio, fechaRegistro = ahoraIso())
        )
    }

    // Fecha y hora actual en formato ISO
    private fun ahoraIso(): String =
        LocalDateTime.now().withNano(0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
}