package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReferenciaDao {

    // Inserta una referencia
    @Insert
    suspend fun insertar(referencia: ReferenciaEntity): Long

    // Lista las referencias de un paciente, la más reciente primero
    @Query("SELECT * FROM referencia WHERE id_paciente = :idPaciente ORDER BY id_referencia DESC")
    fun listarPorPaciente(idPaciente: Int): Flow<List<ReferenciaEntity>>

    // RF15: todas las referencias que salieron de un establecimiento, para el panel
    @Query("SELECT * FROM referencia WHERE id_establecimiento_origen = :idOrigen")
    suspend fun listarDeOrigen(idOrigen: Int): List<ReferenciaEntity>

    // Busca una referencia por su id
    @Query("SELECT * FROM referencia WHERE id_referencia = :id")
    suspend fun buscarPorId(id: Int): ReferenciaEntity?

    // Cambia el estado solo si todavía es el esperado: evita saltos de estado
    @Query("UPDATE referencia SET estado = :nuevo WHERE id_referencia = :id AND estado = :actual")
    suspend fun cambiarEstado(id: Int, actual: String, nuevo: String): Int

    // Cuenta las referencias activas iguales (para no duplicarlas)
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