package pe.edu.unmsm.nexosalud

import pe.edu.unmsm.nexosalud.data.remote.ConfirmacionContrarreferenciaRequest
import pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaPendienteDto
import pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaRequest
import pe.edu.unmsm.nexosalud.data.remote.ContrarreferenciaResponse
import pe.edu.unmsm.nexosalud.data.remote.AuditoriaDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Dao
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoDao
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoDao
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenConItems
import pe.edu.unmsm.nexosalud.data.local.TipoDelUltimoResumen
import pe.edu.unmsm.nexosalud.data.local.UsuarioDao
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.local.ReferenciaDao
import pe.edu.unmsm.nexosalud.data.local.ReferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.AutorizacionDao
import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.remote.ConfirmacionResponse
import pe.edu.unmsm.nexosalud.data.remote.LoginResponse
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaDetalleResponse
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaResponse
import pe.edu.unmsm.nexosalud.data.remote.ReferenciaRequest
import pe.edu.unmsm.nexosalud.data.remote.Resultado
import pe.edu.unmsm.nexosalud.data.remote.RevocacionRequest
import pe.edu.unmsm.nexosalud.data.remote.RevocacionResponse
import pe.edu.unmsm.nexosalud.data.remote.ServidorApi
class FakeUsuarioDao : UsuarioDao {
    private val usuarios = mutableListOf<UsuarioEntity>()

    override suspend fun insertar(usuario: UsuarioEntity): Long {
        usuarios.add(usuario.copy(id = usuarios.size + 1))
        return usuarios.size.toLong()
    }

    override suspend fun buscarPorNombre(nombre: String): UsuarioEntity? =
        usuarios.firstOrNull { it.nombreUsuario == nombre }

    override suspend fun contar(): Int = usuarios.size
}

class FakeEstablecimientoDao : EstablecimientoDao {
    private val datos = MutableStateFlow<List<EstablecimientoEntity>>(emptyList())

    override suspend fun insertar(establecimiento: EstablecimientoEntity): Long {
        val conId = establecimiento.copy(id = datos.value.size + 1)
        datos.value = datos.value + conId
        return conId.id.toLong()
    }

    override fun listar(): Flow<List<EstablecimientoEntity>> = datos

    override suspend fun contar(): Int = datos.value.size

    override suspend fun buscarPorId(id: Int): EstablecimientoEntity? =
        datos.value.firstOrNull { it.id == id }

    override suspend fun buscarPorTipo(tipo: String): EstablecimientoEntity? =
        datos.value.firstOrNull { it.tipo == tipo }

    override suspend fun actualizarUrlApi(id: Int, url: String): Int {
        var cambiados = 0
        datos.value = datos.value.map {
            if (it.id == id) { cambiados++; it.copy(urlApi = url) } else it
        }
        return cambiados
    }
}

class FakeDiagnosticoCie10Dao(
    inicial: List<DiagnosticoCie10Entity> = emptyList()
) : DiagnosticoCie10Dao {
    private val datos = MutableStateFlow(inicial)

    override suspend fun insertarTodos(diagnosticos: List<DiagnosticoCie10Entity>) {
        val nuevos = diagnosticos.filter { n -> datos.value.none { it.codigo == n.codigo } }
        datos.value = datos.value + nuevos
    }

    override fun listar(): Flow<List<DiagnosticoCie10Entity>> = datos

    override suspend fun buscarPorCodigo(codigo: String): DiagnosticoCie10Entity? =
        datos.value.firstOrNull { it.codigo == codigo }

    override suspend fun contar(): Int = datos.value.size
}

class FakeResumenClinicoDao : ResumenClinicoDao() {
    private val resumenes = MutableStateFlow<List<ResumenConItems>>(emptyList())

    override suspend fun insertarResumen(resumen: ResumenClinicoEntity): Long {
        val id = resumenes.value.size + 1
        resumenes.value = listOf(ResumenConItems(resumen.copy(id = id), emptyList())) + resumenes.value
        return id.toLong()
    }

    override suspend fun insertarItems(items: List<ItemClinicoEntity>) {
        resumenes.value = resumenes.value.map { r ->
            val propios = items.filter { it.idResumen == r.resumen.id }
            if (propios.isEmpty()) r else r.copy(items = r.items + propios)
        }
    }

    override fun listarConItems(idPaciente: Int): Flow<List<ResumenConItems>> =
        resumenes.map { lista -> lista.filter { it.resumen.idPaciente == idPaciente } }
    override suspend fun ultimoConItems(idPaciente: Int): ResumenConItems? =
        resumenes.value.firstOrNull { it.resumen.idPaciente == idPaciente }

    // La fake no conoce las referencias: devuelve el último resumen de todos los pacientes
    override suspend fun tiposDelUltimoResumen(idOrigen: Int): List<TipoDelUltimoResumen> =
        resumenes.value.groupBy { it.resumen.idPaciente }
            .flatMap { (idPaciente, lista) ->
                lista.maxBy { it.resumen.id }.items.map { TipoDelUltimoResumen(idPaciente, it.tipo) }
            }

}
class FakeReferenciaDao : ReferenciaDao {
    private val datos = MutableStateFlow<List<ReferenciaEntity>>(emptyList())

    override suspend fun insertar(referencia: ReferenciaEntity): Long {
        val id = datos.value.size + 1
        datos.value = listOf(referencia.copy(id = id)) + datos.value
        return id.toLong()
    }

    override fun listarPorPaciente(idPaciente: Int): Flow<List<ReferenciaEntity>> =
        datos.map { lista -> lista.filter { it.idPaciente == idPaciente } }

    override suspend fun buscarPorId(id: Int): ReferenciaEntity? =
        datos.value.firstOrNull { it.id == id }

    override suspend fun listarDeOrigen(idOrigen: Int): List<ReferenciaEntity> =
        datos.value.filter { it.idEstablecimientoOrigen == idOrigen }

    override suspend fun cambiarEstado(id: Int, actual: String, nuevo: String): Int {
        var cambiados = 0
        datos.value = datos.value.map {
            if (it.id == id && it.estado == actual) { cambiados++; it.copy(estado = nuevo) } else it
        }
        return cambiados
    }

    override suspend fun contarActivas(
        idPaciente: Int,
        idDestino: Int,
        especialidad: String,
        estadoCerrada: String
    ): Int = datos.value.count {
        it.idPaciente == idPaciente &&
                it.idEstablecimientoDestino == idDestino &&
                it.especialidadSolicitada == especialidad &&
                it.estado != estadoCerrada
    }
}

class FakeServidorApi : ServidorApi {
    var respuestaLogin: Resultado<LoginResponse> = Resultado.Exito(
        LoginResponse("token-de-prueba", 4_102_444_800, "admin.cmi", "CMI", "CMI El Progreso")
    )
    val iniciosDeSesion = mutableListOf<Triple<String, String, String>>()
    val cierres = mutableListOf<Pair<String, String>>()

    override suspend fun iniciarSesion(
        direccion: String,
        usuario: String,
        clave: String
    ): Resultado<LoginResponse> {
        iniciosDeSesion += Triple(direccion, usuario, clave)
        return respuestaLogin
    }

    override suspend fun cerrarSesion(direccion: String, token: String): Resultado<Unit> {
        cierres += direccion to token
        return Resultado.Exito(Unit)
    }

    var respuesta: Resultado<ConfirmacionResponse> =
        Resultado.Exito(ConfirmacionResponse(1, 1, "Referencia recibida"))
    var respuestaProbar: Resultado<String> = Resultado.Exito("OK")
    val recibidas = mutableListOf<Pair<String, ReferenciaRequest>>()
    val probadas = mutableListOf<String>()
    var respuestaListar: Resultado<List<ReferenciaResponse>> = Resultado.Exito(emptyList())
    var respuestaObtener: Resultado<ReferenciaDetalleResponse> =
        Resultado.Error("Referencia no encontrada")
    val listadas = mutableListOf<String>()
    val obtenidas = mutableListOf<Pair<String, Int>>()
    var respuestaRevocar: Resultado<RevocacionResponse> =
        Resultado.Exito(RevocacionResponse(1, "Autorización revocada en el hospital"))
    val revocadas = mutableListOf<Pair<String, RevocacionRequest>>()

    override suspend fun revocarAutorizacion(
        direccion: String,
        request: RevocacionRequest
    ): Resultado<RevocacionResponse> {
        revocadas += direccion to request
        return respuestaRevocar
    }

    override suspend fun enviarReferencia(
        direccion: String,
        request: ReferenciaRequest
    ): Resultado<ConfirmacionResponse> {
        recibidas += direccion to request
        return respuesta
    }

    override suspend fun probarConexion(direccion: String): Resultado<String> {
        probadas += direccion
        return respuestaProbar
    }

    override suspend fun listarReferencias(direccion: String): Resultado<List<ReferenciaResponse>> {
        listadas += direccion
        return respuestaListar
    }

    override suspend fun obtenerReferencia(
        direccion: String,
        id: Int
    ): Resultado<ReferenciaDetalleResponse> {
        obtenidas += direccion to id
        return respuestaObtener
    }

    var respuestaContrarreferencia: Resultado<ContrarreferenciaResponse> =
        Resultado.Exito(ContrarreferenciaResponse(1, 3, "2026-12-05T12:00:00", "Contrarreferencia enviada al CMI"))
    val contrarreferencias = mutableListOf<Triple<String, Int, ContrarreferenciaRequest>>()

    override suspend fun enviarContrarreferencia(
        direccion: String,
        idServidor: Int,
        request: ContrarreferenciaRequest
    ): Resultado<ContrarreferenciaResponse> {
        contrarreferencias += Triple(direccion, idServidor, request)
        return respuestaContrarreferencia
    }

    // Por dirección: así una prueba puede hacer fallar a un solo hospital
    var pendientesPorDireccion: (String) -> Resultado<List<ContrarreferenciaPendienteDto>> =
        { Resultado.Exito(emptyList()) }
    var respuestaConfirmar: Resultado<Unit> = Resultado.Exito(Unit)
    val confirmaciones = mutableListOf<Pair<String, ConfirmacionContrarreferenciaRequest>>()

    override suspend fun listarContrarreferencias(
        direccion: String
    ): Resultado<List<ContrarreferenciaPendienteDto>> = pendientesPorDireccion(direccion)

    override suspend fun confirmarContrarreferencia(
        direccion: String,
        request: ConfirmacionContrarreferenciaRequest
    ): Resultado<Unit> {
        confirmaciones += direccion to request
        return respuestaConfirmar
    }

    var respuestaAuditoria: Resultado<List<AuditoriaDto>> = Resultado.Exito(emptyList())
    val consultasAuditoria = mutableListOf<List<String?>>()

    override suspend fun listarAuditoria(
        direccion: String,
        desde: String?,
        hasta: String?,
        usuario: String?,
        paciente: String?,
        resultado: String?
    ): Resultado<List<AuditoriaDto>> {
        consultasAuditoria += listOf(direccion, desde, hasta, usuario, paciente, resultado)
        return respuestaAuditoria
    }
}

class FakeAutorizacionDao : AutorizacionDao {
    private val datos = MutableStateFlow<List<AutorizacionEntity>>(emptyList())

    override suspend fun insertar(autorizacion: AutorizacionEntity): Long {
        val id = datos.value.size + 1
        datos.value = listOf(autorizacion.copy(id = id)) + datos.value
        return id.toLong()
    }

    override fun listarPorPaciente(idPaciente: Int): Flow<List<AutorizacionEntity>> =
        datos.map { lista -> lista.filter { it.idPaciente == idPaciente } }

    override suspend fun buscarPorId(id: Int): AutorizacionEntity? =
        datos.value.firstOrNull { it.id == id }

    override suspend fun buscarVigente(
        idPaciente: Int,
        idEstablecimiento: Int,
        estadoVigente: String,
        ahora: String
    ): AutorizacionEntity? = datos.value
        .filter {
            it.idPaciente == idPaciente &&
                it.idEstablecimientoAutorizado == idEstablecimiento &&
                it.estado == estadoVigente &&
                it.fechaFin >= ahora
        }
        .maxByOrNull { it.fechaFin }

    override suspend fun cambiarEstado(id: Int, actual: String, nuevo: String): Int {
        var cambiados = 0
        datos.value = datos.value.map {
            if (it.id == id && it.estado == actual) { cambiados++; it.copy(estado = nuevo) } else it
        }
        return cambiados
    }

    override suspend fun vencerCaducadas(ahora: String, vigente: String, vencida: String): Int {
        var cambiados = 0
        datos.value = datos.value.map {
            if (it.estado == vigente && it.fechaFin < ahora) { cambiados++; it.copy(estado = vencida) }
            else it
        }
        return cambiados
    }

    override suspend fun listarRevocadasVigentes(
        revocada: String,
        ahora: String
    ): List<AutorizacionEntity> =
        datos.value.filter { it.estado == revocada && it.fechaFin >= ahora }.sortedBy { it.id }
}
