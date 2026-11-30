package pe.edu.unmsm.nexosalud.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class ResumenConItems(
    @Embedded val resumen: ResumenClinicoEntity,
    @Relation(parentColumn = "id_resumen", entityColumn = "id_resumen")
    val items: List<ItemClinicoEntity>
)