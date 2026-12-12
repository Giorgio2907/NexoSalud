package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EstablecimientoDao {

    // Inserta un establecimiento
    @Insert
    suspend fun insertar(establecimiento: EstablecimientoEntity): Long

    // Lista los establecimientos ordenados por nombre
    @Query("SELECT * FROM establecimiento ORDER BY nombre")
    fun listar(): Flow<List<EstablecimientoEntity>>

    // Cuenta los establecimientos
    @Query("SELECT COUNT(*) FROM establecimiento")
    suspend fun contar(): Int

    // Busca un establecimiento por su id
    @Query("SELECT * FROM establecimiento WHERE id_establecimiento = :id")
    suspend fun buscarPorId(id: Int): EstablecimientoEntity?

    // Busca el primer establecimiento de un tipo (CMI u hospital)
    @Query("SELECT * FROM establecimiento WHERE tipo = :tipo LIMIT 1")
    suspend fun buscarPorTipo(tipo: String): EstablecimientoEntity?

    // Cambia la dirección del servidor de un establecimiento
    @Query("UPDATE establecimiento SET url_api = :url WHERE id_establecimiento = :id")
    suspend fun actualizarUrlApi(id: Int, url: String): Int
}