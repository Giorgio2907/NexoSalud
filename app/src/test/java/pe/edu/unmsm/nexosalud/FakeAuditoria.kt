package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaDao
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaDetalle
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaEntity

class FakeRegistroAuditoriaDao : RegistroAuditoriaDao {
    val registros = mutableListOf<RegistroAuditoriaEntity>()
    var detalles: List<RegistroAuditoriaDetalle> = emptyList()
    val filtrosPedidos = mutableListOf<List<Any?>>()

    override suspend fun insertar(registro: RegistroAuditoriaEntity): Long {
        registros += registro.copy(id = registros.size + 1)
        return registros.size.toLong()
    }

    override fun filtrar(
        desde: String?,
        hasta: String?,
        idUsuario: Int?,
        idPaciente: Int?,
        resultado: String?
    ): Flow<List<RegistroAuditoriaEntity>> = flowOf(
        registros.filter {
            (desde == null || it.fechaHora >= desde) &&
                (hasta == null || it.fechaHora <= hasta) &&
                (idUsuario == null || it.idUsuario == idUsuario) &&
                (idPaciente == null || it.idPaciente == idPaciente) &&
                (resultado == null || it.resultado == resultado)
        }.reversed()
    )

    override fun filtrarDetalle(
        desde: String?,
        hasta: String?,
        usuario: String?,
        paciente: String?,
        resultado: String?
    ): Flow<List<RegistroAuditoriaDetalle>> {
        filtrosPedidos += listOf(desde, hasta, usuario, paciente, resultado)
        return flowOf(detalles)
    }
}
