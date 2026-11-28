package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "establecimiento")
data class EstablecimientoEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_establecimiento") val id: Int = 0,
    val nombre: String = "",
    val tipo: String = TipoEstablecimiento.CMI,
    @ColumnInfo(name = "url_api") val urlApi: String = ""
)