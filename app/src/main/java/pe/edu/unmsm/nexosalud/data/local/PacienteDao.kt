package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PacienteDao {

    // Inserta un paciente
    @Insert
    suspend fun insertar(paciente: PacienteEntity): Long

    // Lista los pacientes, el más reciente primero
    @Query("SELECT * FROM paciente ORDER BY id_paciente DESC")
    fun listar(): Flow<List<PacienteEntity>>

    // Busca un paciente por su código anonimizado
    @Query("SELECT * FROM paciente WHERE codigo_anonimizado = :codigo")
    suspend fun buscarPorCodigo(codigo: String): PacienteEntity?

    // Devuelve el paciente con ese id como flujo observable
    @Query("SELECT * FROM paciente WHERE id_paciente = :id")
    fun listarPorId(id: Int): Flow<List<PacienteEntity>>

    // Busca un paciente por su id
    @Query("SELECT * FROM paciente WHERE id_paciente = :id")
    suspend fun buscarPorId(id: Int): PacienteEntity?
}