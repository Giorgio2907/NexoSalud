package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "paciente",
    indices = [Index(value = ["codigo_anonimizado"], unique = true)]
)
data class PacienteEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_paciente") val id: Int = 0,
    @ColumnInfo(name = "codigo_anonimizado") val codigoAnonimo: String = "",
    @ColumnInfo(name = "fecha_registro") val fechaRegistro: String = ""
)