package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PacienteDao {

    @Insert
    suspend fun insertar(paciente: PacienteEntity): Long

    @Query("SELECT * FROM paciente ORDER BY id_paciente DESC")
    fun listar(): Flow<List<PacienteEntity>>

    @Query("SELECT * FROM paciente WHERE codigo_anonimizado = :codigo")
    suspend fun buscarPorCodigo(codigo: String): PacienteEntity?

    @Query("SELECT * FROM paciente WHERE id_paciente = :id")
    fun listarPorId(id: Int): Flow<List<PacienteEntity>>

    @Query("SELECT * FROM paciente WHERE id_paciente = :id")
    suspend fun buscarPorId(id: Int): PacienteEntity?
}