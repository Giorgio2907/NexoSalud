package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity

class FakePacienteDao : PacienteDao {

    private val datos = MutableStateFlow<List<PacienteEntity>>(emptyList())
    private var siguienteId = 1

    override suspend fun insertar(paciente: PacienteEntity): Long {
        val conId = paciente.copy(id = siguienteId++)
        datos.value = listOf(conId) + datos.value
        return conId.id.toLong()
    }

    override fun listar(): Flow<List<PacienteEntity>> = datos

    override suspend fun buscarPorCodigo(codigo: String): PacienteEntity? =
        datos.value.firstOrNull { it.codigoAnonimo == codigo }

    override fun listarPorId(id: Int): Flow<List<PacienteEntity>> =
        datos.map { lista -> lista.filter { it.id == id } }

    override suspend fun buscarPorId(id: Int): PacienteEntity? =
        datos.value.firstOrNull { it.id == id }
}