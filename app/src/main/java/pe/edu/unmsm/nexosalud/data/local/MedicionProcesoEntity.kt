package pe.edu.unmsm.nexosalud.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// RF15: una fila por escenario. Un valor nulo es "sin dato", nunca cero.
@Entity(
    tableName = "medicion_proceso",
    foreignKeys = [
        ForeignKey(
            entity = EstablecimientoEntity::class,
            parentColumns = ["id_establecimiento"],
            childColumns = ["id_establecimiento"]
        )
    ],
    indices = [Index("id_establecimiento"), Index("escenario")]
)
data class MedicionProcesoEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_medicion") val id: Int = 0,
    @ColumnInfo(name = "id_establecimiento") val idEstablecimiento: Int,
    val escenario: String,
    @ColumnInfo(name = "pct_referencias_incompletas") val pctReferenciasIncompletas: Double?,
    @ColumnInfo(name = "pct_no_pertinentes") val pctNoPertinentes: Double?,
    @ColumnInfo(name = "contrarreferencias_por_100") val contrarreferenciasPor100: Double?,
    @ColumnInfo(name = "pct_accesos_autorizados") val pctAccesosAutorizados: Double?,
    @ColumnInfo(name = "pct_examenes_repetidos") val pctExamenesRepetidos: Double?,
    @ColumnInfo(name = "pasos_registro") val pasosRegistro: Int?,
    @ColumnInfo(name = "tiempo_registro_min") val tiempoRegistroMin: Double?,
    // Ajuste al ERD: de cuándo es el corte y de dónde salen los datos
    @ColumnInfo(name = "fecha_registro") val fechaRegistro: String,
    val fuente: String
)
