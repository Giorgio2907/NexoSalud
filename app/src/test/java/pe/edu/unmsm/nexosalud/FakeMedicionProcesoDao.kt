package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoDao
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoEntity

class FakeMedicionProcesoDao : MedicionProcesoDao {
    val datos = MutableStateFlow<List<MedicionProcesoEntity>>(emptyList())

    override suspend fun insertar(medicion: MedicionProcesoEntity): Long {
        val conId = medicion.copy(id = datos.value.size + 1)
        datos.value = datos.value + conId
        return conId.id.toLong()
    }

    override fun ultima(escenario: String, idEstablecimiento: Int): Flow<MedicionProcesoEntity?> =
        datos.map { lista ->
            lista.filter { it.escenario == escenario && it.idEstablecimiento == idEstablecimiento }
                .sortedWith(compareByDescending<MedicionProcesoEntity> { it.fechaRegistro }.thenByDescending { it.id })
                .firstOrNull()
        }

    override suspend fun contar(escenario: String): Int = datos.value.count { it.escenario == escenario }
}
