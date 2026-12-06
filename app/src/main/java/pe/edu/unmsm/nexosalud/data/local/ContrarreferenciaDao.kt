package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ContrarreferenciaDao {

    @Insert
    suspend fun insertar(contrarreferencia: ContrarreferenciaEntity): Long

    @Query("SELECT * FROM contrarreferencia WHERE id_referencia = :idReferencia")
    suspend fun buscarPorReferencia(idReferencia: Int): ContrarreferenciaEntity?
}
