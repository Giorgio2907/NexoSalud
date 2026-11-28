package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostico_cie10")
data class DiagnosticoCie10Entity(
    @PrimaryKey val codigo: String = "",
    val descripcion: String = "",
    @ColumnInfo(name = "no_pertinente") val noPertinente: Boolean = false
)