package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EstablecimientoDao {

    @Insert
    suspend fun insertar(establecimiento: EstablecimientoEntity): Long

    @Query("SELECT * FROM establecimiento ORDER BY nombre")
    fun listar(): Flow<List<EstablecimientoEntity>>

    @Query("SELECT COUNT(*) FROM establecimiento")
    suspend fun contar(): Int

    @Query("SELECT * FROM establecimiento WHERE id_establecimiento = :id")
    suspend fun buscarPorId(id: Int): EstablecimientoEntity?

    @Query("SELECT * FROM establecimiento WHERE tipo = :tipo LIMIT 1")
    suspend fun buscarPorTipo(tipo: String): EstablecimientoEntity?

    @Query("UPDATE establecimiento SET url_api = :url WHERE id_establecimiento = :id")
    suspend fun actualizarUrlApi(id: Int, url: String): Int
}