package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReferenciaDao {

    @Insert
    suspend fun insertar(referencia: ReferenciaEntity): Long

    @Query("SELECT * FROM referencia WHERE id_paciente = :idPaciente ORDER BY id_referencia DESC")
    fun listarPorPaciente(idPaciente: Int): Flow<List<ReferenciaEntity>>

    @Query("SELECT * FROM referencia WHERE id_referencia = :id")
    suspend fun buscarPorId(id: Int): ReferenciaEntity?

    @Query(
        "SELECT COUNT(*) FROM referencia WHERE id_paciente = :idPaciente " +
                "AND id_establecimiento_destino = :idDestino " +
                "AND especialidad_solicitada = :especialidad " +
                "AND estado != :estadoCerrada"
    )
    suspend fun contarActivas(
        idPaciente: Int,
        idDestino: Int,
        especialidad: String,
        estadoCerrada: String
    ): Int
}