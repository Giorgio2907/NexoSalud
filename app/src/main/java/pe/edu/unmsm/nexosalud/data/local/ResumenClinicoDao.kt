package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ResumenClinicoDao {

    // Inserta la cabecera de un resumen clínico
    @Insert
    abstract suspend fun insertarResumen(resumen: ResumenClinicoEntity): Long

    // Inserta los ítems de un resumen clínico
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

    // Lista los resúmenes del paciente con sus ítems
    @Transaction
    @Query("SELECT * FROM resumen_clinico WHERE id_paciente = :idPaciente ORDER BY id_resumen DESC")
    abstract fun listarConItems(idPaciente: Int): Flow<List<ResumenConItems>>
    // Devuelve el último resumen del paciente con sus ítems
    @Transaction
    @Query("SELECT * FROM resumen_clinico WHERE id_paciente = :idPaciente ORDER BY id_resumen DESC LIMIT 1")
    abstract suspend fun ultimoConItems(idPaciente: Int): ResumenConItems?

    // RNF15: en una sola consulta, los tipos de ítem del último resumen de cada paciente
    // referido desde el establecimiento (antes era una consulta por paciente)
    @Query(
        "SELECT r.id_paciente, i.tipo FROM resumen_clinico r " +
            "JOIN item_clinico i ON i.id_resumen = r.id_resumen " +
            "WHERE r.id_resumen IN (SELECT MAX(id_resumen) FROM resumen_clinico GROUP BY id_paciente) " +
            "AND r.id_paciente IN " +
            "(SELECT id_paciente FROM referencia WHERE id_establecimiento_origen = :idOrigen)"
    )
    abstract suspend fun tiposDelUltimoResumen(idOrigen: Int): List<TipoDelUltimoResumen>
}