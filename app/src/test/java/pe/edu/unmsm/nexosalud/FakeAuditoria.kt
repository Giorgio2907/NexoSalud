package pe.edu.unmsm.nexosalud

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaDao
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaEntity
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

class FakeContrarreferenciaDao : ContrarreferenciaDao {
    val datos = MutableStateFlow<List<ContrarreferenciaEntity>>(emptyList())

    override suspend fun insertar(contrarreferencia: ContrarreferenciaEntity): Long {
        require(datos.value.none { it.idReferencia == contrarreferencia.idReferencia }) {
            "UNIQUE: una sola contrarreferencia por referencia"
        }
        val conId = contrarreferencia.copy(id = datos.value.size + 1)
        datos.value = datos.value + conId
        return conId.id.toLong()
    }

    override suspend fun buscarPorReferencia(idReferencia: Int): ContrarreferenciaEntity? =
        datos.value.firstOrNull { it.idReferencia == idReferencia }

    override fun listar(): Flow<List<ContrarreferenciaEntity>> = datos

    override suspend fun actualizar(contrarreferencia: ContrarreferenciaEntity): Int {
        var cambiados = 0
        datos.value = datos.value.map {
            if (it.id == contrarreferencia.id) { cambiados++; contrarreferencia } else it
        }
        return cambiados
    }
}
