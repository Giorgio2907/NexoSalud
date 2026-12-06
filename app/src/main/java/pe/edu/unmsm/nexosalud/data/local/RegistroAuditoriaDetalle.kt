package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo

// Una fila de auditoría con el nombre del usuario y el código del paciente, para mostrarla
data class RegistroAuditoriaDetalle(
    @ColumnInfo(name = "id_registro") val id: Int,
    @ColumnInfo(name = "fecha_hora") val fechaHora: String,
    val accion: String,
    val resultado: String,
    val detalle: String?,
    @ColumnInfo(name = "nombre_usuario") val nombreUsuario: String?,
    @ColumnInfo(name = "codigo_anonimizado") val codigoPaciente: String?
)
