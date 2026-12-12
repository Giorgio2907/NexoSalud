package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicionProcesoDao {

    // Inserta una medición del panel
    @Insert
    suspend fun insertar(medicion: MedicionProcesoEntity): Long

    // El corte más reciente de un escenario (LINEA_BASE o PILOTO)
    @Query(
        "SELECT * FROM medicion_proceso WHERE escenario = :escenario " +
            "AND id_establecimiento = :idEstablecimiento " +
            "ORDER BY fecha_registro DESC, id_medicion DESC LIMIT 1"
    )
    fun ultima(escenario: String, idEstablecimiento: Int): Flow<MedicionProcesoEntity?>

    // Cuenta las mediciones de un escenario
    @Query("SELECT COUNT(*) FROM medicion_proceso WHERE escenario = :escenario")
    suspend fun contar(escenario: String): Int
}
