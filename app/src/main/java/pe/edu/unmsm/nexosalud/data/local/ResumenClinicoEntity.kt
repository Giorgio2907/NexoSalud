package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "resumen_clinico",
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
        )
    ],
    indices = [Index("id_paciente"), Index("id_establecimiento_origen")]
)
data class ResumenClinicoEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_resumen") val id: Int = 0,
    @ColumnInfo(name = "id_paciente") val idPaciente: Int,
    @ColumnInfo(name = "id_establecimiento_origen") val idEstablecimientoOrigen: Int,
    @ColumnInfo(name = "fecha_generacion") val fechaGeneracion: String
)