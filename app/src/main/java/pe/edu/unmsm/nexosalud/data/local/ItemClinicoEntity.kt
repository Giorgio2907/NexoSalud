package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "item_clinico",
    foreignKeys = [
        ForeignKey(
            entity = ResumenClinicoEntity::class,
            parentColumns = ["id_resumen"],
            childColumns = ["id_resumen"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DiagnosticoCie10Entity::class,
            parentColumns = ["codigo"],
            childColumns = ["codigo_cie10"]
        )
    ],
    indices = [Index("id_resumen"), Index("codigo_cie10")]
)
data class ItemClinicoEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_item") val id: Int = 0,
    @ColumnInfo(name = "id_resumen") val idResumen: Int,
    @ColumnInfo(name = "codigo_cie10") val codigoCie10: String? = null,
    val tipo: String,
    val descripcion: String = "",
    @ColumnInfo(name = "fecha_registro") val fechaRegistro: String
)