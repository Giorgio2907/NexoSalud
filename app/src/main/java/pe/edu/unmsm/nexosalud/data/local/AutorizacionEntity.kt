package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "autorizacion",
    foreignKeys = [
        ForeignKey(
            entity = PacienteEntity::class,
            parentColumns = ["id_paciente"],
            childColumns = ["id_paciente"]
        ),
        ForeignKey(
            entity = EstablecimientoEntity::class,
            parentColumns = ["id_establecimiento"],
            childColumns = ["id_establecimiento_autorizado"]
        ),
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["id_usuario"],
            childColumns = ["id_usuario_registro"]
        )
    ],
    indices = [
        Index("id_paciente"),
        Index("id_establecimiento_autorizado"),
        Index("id_usuario_registro")
    ]
)
data class AutorizacionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_autorizacion") val id: Int = 0,
    @ColumnInfo(name = "id_paciente") val idPaciente: Int,
    @ColumnInfo(name = "id_establecimiento_autorizado") val idEstablecimientoAutorizado: Int,
    @ColumnInfo(name = "id_usuario_registro") val idUsuarioRegistro: Int,
    @ColumnInfo(name = "fecha_inicio") val fechaInicio: String,
    @ColumnInfo(name = "fecha_fin") val fechaFin: String,
    val estado: String = EstadoAutorizacion.VIGENTE
)
