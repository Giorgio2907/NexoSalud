package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RegistroAuditoriaDao {

    // Inserta un registro de auditoría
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

    // RF12 en pantalla: los mismos filtros, pero por nombre de usuario y código del paciente
    @Query(
        "SELECT r.id_registro, r.fecha_hora, r.accion, r.resultado, r.detalle, " +
            "u.nombre_usuario, p.codigo_anonimizado " +
            "FROM registro_auditoria r " +
            "LEFT JOIN usuario u ON u.id_usuario = r.id_usuario " +
            "LEFT JOIN paciente p ON p.id_paciente = r.id_paciente " +
            "WHERE (:desde IS NULL OR r.fecha_hora >= :desde) " +
            "AND (:hasta IS NULL OR r.fecha_hora <= :hasta) " +
            "AND (:usuario IS NULL OR u.nombre_usuario = :usuario) " +
            "AND (:paciente IS NULL OR p.codigo_anonimizado = :paciente) " +
            "AND (:resultado IS NULL OR r.resultado = :resultado) " +
            "ORDER BY r.fecha_hora DESC, r.id_registro DESC LIMIT 500"
    )
    fun filtrarDetalle(
        desde: String?,
        hasta: String?,
        usuario: String?,
        paciente: String?,
        resultado: String?
    ): Flow<List<RegistroAuditoriaDetalle>>
}
