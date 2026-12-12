package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AutorizacionDao {

    // Inserta una autorización
    @Insert
    suspend fun insertar(autorizacion: AutorizacionEntity): Long

    // Lista las autorizaciones de un paciente, la más reciente primero
    @Query("SELECT * FROM autorizacion WHERE id_paciente = :idPaciente ORDER BY id_autorizacion DESC")
    fun listarPorPaciente(idPaciente: Int): Flow<List<AutorizacionEntity>>

    // Busca una autorización por su id
    @Query("SELECT * FROM autorizacion WHERE id_autorizacion = :id")
    suspend fun buscarPorId(id: Int): AutorizacionEntity?

    // La autorización que hoy permite el acceso: vigente y sin haber pasado su fecha de fin
    @Query(
        "SELECT * FROM autorizacion " +
            "WHERE id_paciente = :idPaciente " +
            "AND id_establecimiento_autorizado = :idEstablecimiento " +
            "AND estado = :estadoVigente " +
            "AND fecha_fin >= :ahora " +
            "ORDER BY fecha_fin DESC LIMIT 1"
    )
    suspend fun buscarVigente(
        idPaciente: Int,
        idEstablecimiento: Int,
        estadoVigente: String,
        ahora: String
    ): AutorizacionEntity?

    // Cambia el estado solo si todavía es el esperado: no se puede revocar dos veces
    @Query("UPDATE autorizacion SET estado = :nuevo WHERE id_autorizacion = :id AND estado = :actual")
    suspend fun cambiarEstado(id: Int, actual: String, nuevo: String): Int

    // Vencimiento automático: las vigentes que ya pasaron su fecha de fin
    @Query("UPDATE autorizacion SET estado = :vencida WHERE estado = :vigente AND fecha_fin < :ahora")
    suspend fun vencerCaducadas(ahora: String, vigente: String, vencida: String): Int

    // Revocadas cuyo acceso podría seguir abierto en el hospital: las que aún no pasan su fecha de fin
    @Query(
        "SELECT * FROM autorizacion WHERE estado = :revocada AND fecha_fin >= :ahora " +
            "ORDER BY id_autorizacion"
    )
    suspend fun listarRevocadasVigentes(revocada: String, ahora: String): List<AutorizacionEntity>
}
