package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "usuario",
    foreignKeys = [
        ForeignKey(
            entity = EstablecimientoEntity::class,
            parentColumns = ["id_establecimiento"],
            childColumns = ["id_establecimiento"]
        )
    ],
    indices = [
        Index("id_establecimiento"),
        Index(value = ["nombre_usuario"], unique = true)
    ]
)
data class UsuarioEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_usuario") val id: Int = 0,
    @ColumnInfo(name = "id_establecimiento") val idEstablecimiento: Int,
    @ColumnInfo(name = "nombre_usuario") val nombreUsuario: String,
    @ColumnInfo(name = "clave_hash") val claveHash: String
)