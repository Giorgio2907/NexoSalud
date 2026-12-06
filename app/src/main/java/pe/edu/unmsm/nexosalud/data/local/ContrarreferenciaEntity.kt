package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// RF13 y RF14: el retorno de una referencia. Es 1 a 1: el índice único impide
// que una referencia tenga dos contrarreferencias.
@Entity(
    tableName = "contrarreferencia",
    foreignKeys = [
        ForeignKey(
            entity = ReferenciaEntity::class,
            parentColumns = ["id_referencia"],
            childColumns = ["id_referencia"]
        )
    ],
    indices = [Index(value = ["id_referencia"], unique = true)]
)
data class ContrarreferenciaEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_contrarreferencia") val id: Int = 0,
    @ColumnInfo(name = "id_referencia") val idReferencia: Int,
    // Ajuste al ERD: lo que el hospital devuelve al CMI
    val indicaciones: String,
    @ColumnInfo(name = "fecha_envio") val fechaEnvio: String,
    // Nula hasta que el CMI confirma la recepción (RF14)
    @ColumnInfo(name = "fecha_confirmacion") val fechaConfirmacion: String? = null
)
