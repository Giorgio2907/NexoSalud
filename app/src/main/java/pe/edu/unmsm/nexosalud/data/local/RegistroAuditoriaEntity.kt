package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// RF11: cada acceso deja una fila con quién, cuándo, a qué paciente y con qué resultado.
// Usuario y paciente pueden ser nulos: un inicio de sesión fallido no tiene usuario conocido
// y un inicio de sesión no se refiere a ningún paciente.
@Entity(
    tableName = "registro_auditoria",
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["id_usuario"],
            childColumns = ["id_usuario"]
        ),
        ForeignKey(
            entity = PacienteEntity::class,
            parentColumns = ["id_paciente"],
            childColumns = ["id_paciente"]
        )
    ],
    indices = [Index("id_usuario"), Index("id_paciente"), Index("fecha_hora")]
)
data class RegistroAuditoriaEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_registro") val id: Int = 0,
    @ColumnInfo(name = "id_usuario") val idUsuario: Int?,
    @ColumnInfo(name = "id_paciente") val idPaciente: Int?,
    @ColumnInfo(name = "fecha_hora") val fechaHora: String,
    val accion: String,
    val resultado: String,
    // Fuera del ERD: el motivo de una denegación o el dato que la acción afectó
    val detalle: String? = null
)
