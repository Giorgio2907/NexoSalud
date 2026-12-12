package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContrarreferenciaDao {

    // Inserta una contrarreferencia
    @Insert
    suspend fun insertar(contrarreferencia: ContrarreferenciaEntity): Long

    // Busca la contrarreferencia de una referencia
    @Query("SELECT * FROM contrarreferencia WHERE id_referencia = :idReferencia")
    suspend fun buscarPorReferencia(idReferencia: Int): ContrarreferenciaEntity?

    // Lista las contrarreferencias, la más reciente primero
    @Query("SELECT * FROM contrarreferencia ORDER BY id_contrarreferencia DESC")
    fun listar(): Flow<List<ContrarreferenciaEntity>>

    // RF14: confirmar la recepción actualiza la fila completa (como "Actualizar" del Funcional3)
    @Update
    suspend fun actualizar(contrarreferencia: ContrarreferenciaEntity): Int
}
