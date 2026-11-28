package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "referencia",
    foreignKeys = [
        ForeignKey(
            entity = PacienteEntity::class,
            parentColumns = ["id_paciente"],
            childColumns = ["id_paciente"]
        ),
        ForeignKey(
            entity = EstablecimientoEntity::class,
            parentColumns = ["id_establecimiento"],
            childColumns = ["id_establecimiento_origen"]
        ),
        ForeignKey(
            entity = EstablecimientoEntity::class,
            parentColumns = ["id_establecimiento"],
            childColumns = ["id_establecimiento_destino"]
        )
    ],
    indices = [
        Index("id_paciente"),
        Index("id_establecimiento_origen"),
        Index("id_establecimiento_destino")
    ]
)
data class ReferenciaEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_referencia") val id: Int = 0,
    @ColumnInfo(name = "id_paciente") val idPaciente: Int,
    @ColumnInfo(name = "id_establecimiento_origen") val idEstablecimientoOrigen: Int,
    @ColumnInfo(name = "id_establecimiento_destino") val idEstablecimientoDestino: Int,
    @ColumnInfo(name = "especialidad_solicitada") val especialidadSolicitada: String,
    val fecha: String,
    val estado: String = EstadoReferencia.REGISTRADA
)