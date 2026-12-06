package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo

// RF15/RNF15: una fila por ítem del último resumen de cada paciente, para el panel
data class TipoDelUltimoResumen(
    @ColumnInfo(name = "id_paciente") val idPaciente: Int,
    @ColumnInfo(name = "tipo") val tipo: String
)
