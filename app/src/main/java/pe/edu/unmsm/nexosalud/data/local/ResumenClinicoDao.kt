package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ResumenClinicoDao {

    @Insert
    abstract suspend fun insertarResumen(resumen: ResumenClinicoEntity): Long

    @Insert
    abstract suspend fun insertarItems(items: List<ItemClinicoEntity>)

    // Todo o nada: si falla un ítem, tampoco queda el resumen
    @Transaction
    open suspend fun guardarCompleto(
        resumen: ResumenClinicoEntity,
        items: List<ItemClinicoEntity>
    ): Long {
        val id = insertarResumen(resumen)
        insertarItems(items.map { it.copy(idResumen = id.toInt()) })
        return id
    }

    @Transaction
    @Query("SELECT * FROM resumen_clinico WHERE id_paciente = :idPaciente ORDER BY id_resumen DESC")
    abstract fun listarConItems(idPaciente: Int): Flow<List<ResumenConItems>>
    @Transaction
    @Query("SELECT * FROM resumen_clinico WHERE id_paciente = :idPaciente ORDER BY id_resumen DESC LIMIT 1")
    abstract suspend fun ultimoConItems(idPaciente: Int): ResumenConItems?
}