package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RegistroAuditoriaDao {

    @Insert
    suspend fun insertar(registro: RegistroAuditoriaEntity): Long

    // RF12: cada filtro es opcional. Si llega nulo, esa condición no se aplica.
    @Query(
        "SELECT * FROM registro_auditoria " +
            "WHERE (:desde IS NULL OR fecha_hora >= :desde) " +
            "AND (:hasta IS NULL OR fecha_hora <= :hasta) " +
            "AND (:idUsuario IS NULL OR id_usuario = :idUsuario) " +
            "AND (:idPaciente IS NULL OR id_paciente = :idPaciente) " +
            "AND (:resultado IS NULL OR resultado = :resultado) " +
            "ORDER BY fecha_hora DESC, id_registro DESC"
    )
    fun filtrar(
        desde: String? = null,
        hasta: String? = null,
        idUsuario: Int? = null,
        idPaciente: Int? = null,
        resultado: String? = null
    ): Flow<List<RegistroAuditoriaEntity>>
}
