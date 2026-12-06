package pe.edu.unmsm.nexosalud

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import pe.edu.unmsm.nexosalud.data.local.AppDatabase
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.seed.Sembrador
import pe.edu.unmsm.nexosalud.data.local.EstablecimientoEntity
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.TipoEstablecimiento
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.ReferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.AutorizacionEntity
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.UsuarioEntity
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaEntity
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaEntity
import pe.edu.unmsm.nexosalud.data.local.EscenarioMedicion
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoEntity

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {

    private lateinit var db: AppDatabase

    @Before
    fun crearBase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun cerrarBase() {
        db.close()
    }

    @Test
    fun insertaYBuscaUnPaciente() = runBlocking {
        val dao = db.pacienteDao()
        dao.insertar(PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00"))

        assertNotNull(dao.buscarPorCodigo("PAC-0001"))
        assertNull(dao.buscarPorCodigo("PAC-9999"))
    }

    @Test
    fun laBaseRechazaCodigoDePacienteDuplicado() = runBlocking {
        val dao = db.pacienteDao()
        val paciente = PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
        dao.insertar(paciente)

        try {
            dao.insertar(paciente)
            fail("La base debió rechazar el código duplicado")
        } catch (e: SQLiteConstraintException) {
            // Esperado: el índice único de codigoAnonimo hace su trabajo
        }
    }

    @Test
    fun listaPacientesDelMasNuevoAlMasAntiguo() = runBlocking {
        val dao = db.pacienteDao()
        dao.insertar(PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00"))
        dao.insertar(PacienteEntity(codigoAnonimo = "PAC-0002", fechaRegistro = "2026-11-27T08:01:00"))

        val lista = dao.listar().first()

        assertEquals("PAC-0002", lista[0].codigoAnonimo)
        assertEquals("PAC-0001", lista[1].codigoAnonimo)
    }

    @Test
    fun listarPorIdDevuelveUnoSiExisteYVaciaSiNo() = runBlocking {
        val dao = db.pacienteDao()
        val id = dao.insertar(
            PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
        ).toInt()

        assertEquals(1, dao.listarPorId(id).first().size)
        assertTrue(dao.listarPorId(9999).first().isEmpty())
    }

    @Test
    fun insertarTodosIgnoraCodigosCie10Repetidos() = runBlocking {
        val dao = db.diagnosticoCie10Dao()
        dao.insertarTodos(
            listOf(
                DiagnosticoCie10Entity(codigo = "J00", descripcion = "Rinofaringitis aguda"),
                DiagnosticoCie10Entity(codigo = "J00", descripcion = "Repetido")
            )
        )

        assertEquals(1, dao.contar())
        assertEquals("Rinofaringitis aguda", dao.buscarPorCodigo("J00")?.descripcion)
    }

    @Test
    fun guardaLaMarcaNoPertinente() = runBlocking {
        val dao = db.diagnosticoCie10Dao()
        dao.insertarTodos(
            listOf(
                DiagnosticoCie10Entity(codigo = "J00", descripcion = "A", noPertinente = true),
                DiagnosticoCie10Entity(codigo = "I10", descripcion = "B", noPertinente = false)
            )
        )

        assertTrue(dao.buscarPorCodigo("J00")!!.noPertinente)
        assertFalse(dao.buscarPorCodigo("I10")!!.noPertinente)
    }

    @Test
    fun elSembradorEsIdempotente() = runBlocking {
        val sembrador = Sembrador(db)

        sembrador.sembrarSiHaceFalta()
        sembrador.sembrarSiHaceFalta()
        sembrador.sembrarSiHaceFalta()

        assertEquals(2, db.establecimientoDao().contar())
        assertEquals(5, db.pacienteDao().listar().first().size)
        assertEquals(30, db.diagnosticoCie10Dao().contar())
        assertEquals(2, db.usuarioDao().contar())
    }
    private suspend fun prepararBaseClinica(): Pair<Int, Int> {
        val idEstablecimiento = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val idPaciente = db.pacienteDao().insertar(
            PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
        ).toInt()
        db.diagnosticoCie10Dao().insertarTodos(
            listOf(DiagnosticoCie10Entity(codigo = "I10", descripcion = "Hipertensión esencial"))
        )
        return idPaciente to idEstablecimiento
    }

    @Test
    fun guardaUnResumenCompletoYLoLeeConSusItems() = runBlocking {
        val (idPaciente, idEstablecimiento) = prepararBaseClinica()
        val dao = db.resumenClinicoDao()

        dao.guardarCompleto(
            ResumenClinicoEntity(
                idPaciente = idPaciente,
                idEstablecimientoOrigen = idEstablecimiento,
                fechaGeneracion = "2026-11-27T09:00:00"
            ),
            listOf(
                ItemClinicoEntity(
                    idResumen = 0, codigoCie10 = "I10", tipo = TipoItem.DIAGNOSTICO,
                    descripcion = "Hipertensión esencial", fechaRegistro = "2026-11-27T09:00:00"
                ),
                ItemClinicoEntity(
                    idResumen = 0, tipo = TipoItem.ALERGIA,
                    descripcion = "Penicilina", fechaRegistro = "2026-11-27T09:00:00"
                )
            )
        )

        val lista = dao.listarConItems(idPaciente).first()
        assertEquals(1, lista.size)
        assertEquals(2, lista[0].items.size)
    }

    @Test
    fun siUnItemFallaLaTransaccionNoDejaNingunResumen() = runBlocking {
        val (idPaciente, idEstablecimiento) = prepararBaseClinica()
        val dao = db.resumenClinicoDao()

        try {
            dao.guardarCompleto(
                ResumenClinicoEntity(
                    idPaciente = idPaciente,
                    idEstablecimientoOrigen = idEstablecimiento,
                    fechaGeneracion = "2026-11-27T09:00:00"
                ),
                listOf(
                    ItemClinicoEntity(
                        idResumen = 0, codigoCie10 = "ZZZ", tipo = TipoItem.DIAGNOSTICO,
                        descripcion = "No existe en el catálogo", fechaRegistro = "2026-11-27T09:00:00"
                    )
                )
            )
            fail("La base debió rechazar un código CIE-10 inexistente")
        } catch (e: SQLiteConstraintException) {
            // Esperado: la clave foránea a diagnostico_cie10 hace su trabajo
        }

        assertTrue(dao.listarConItems(idPaciente).first().isEmpty())
    }
    private suspend fun prepararReferencias(): Triple<Int, Int, Int> {
        val cmi = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val hospital = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "Hospital", tipo = TipoEstablecimiento.HOSPITAL)
        ).toInt()
        val paciente = db.pacienteDao().insertar(
            PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
        ).toInt()
        return Triple(paciente, cmi, hospital)
    }

    @Test
    fun listaLasReferenciasDelMasNuevoAlMasAntiguo() = runBlocking {
        val (paciente, cmi, hospital) = prepararReferencias()
        val dao = db.referenciaDao()
        dao.insertar(
            ReferenciaEntity(
                idPaciente = paciente, idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología", fecha = "2026-11-27T10:00:00"
            )
        )
        dao.insertar(
            ReferenciaEntity(
                idPaciente = paciente, idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Neurología", fecha = "2026-11-27T10:05:00"
            )
        )

        val lista = dao.listarPorPaciente(paciente).first()

        assertEquals("Neurología", lista[0].especialidadSolicitada)
        assertEquals("Cardiología", lista[1].especialidadSolicitada)
        assertEquals(EstadoReferencia.REGISTRADA, lista[0].estado)
    }

    @Test
    fun contarActivasIgnoraLasReferenciasCerradas() = runBlocking {
        val (paciente, cmi, hospital) = prepararReferencias()
        val dao = db.referenciaDao()
        dao.insertar(
            ReferenciaEntity(
                idPaciente = paciente, idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología", fecha = "2026-11-27T10:00:00",
                estado = EstadoReferencia.CERRADA
            )
        )
        dao.insertar(
            ReferenciaEntity(
                idPaciente = paciente, idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología", fecha = "2026-11-27T11:00:00"
            )
        )

        val activas = dao.contarActivas(paciente, hospital, "Cardiología", EstadoReferencia.CERRADA)

        assertEquals(1, activas)
    }

    @Test
    fun laBaseRechazaUnaReferenciaConDestinoInexistente() = runBlocking {
        val (paciente, cmi, _) = prepararReferencias()

        try {
            db.referenciaDao().insertar(
                ReferenciaEntity(
                    idPaciente = paciente, idEstablecimientoOrigen = cmi,
                    idEstablecimientoDestino = 999,
                    especialidadSolicitada = "Cardiología", fecha = "2026-11-27T10:00:00"
                )
            )
            fail("La base debió rechazar un destino que no existe")
        } catch (e: SQLiteConstraintException) {
            // Esperado: la clave foránea a establecimiento hace su trabajo
        }
    }

    @Test
    fun buscarPorIdDevuelveLaReferenciaOnuloSiNoExiste() = runBlocking {
        val (paciente, cmi, hospital) = prepararReferencias()
        val dao = db.referenciaDao()
        val id = dao.insertar(
            ReferenciaEntity(
                idPaciente = paciente,
                idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología",
                fecha = "2026-11-27T10:00:00"
            )
        ).toInt()
        assertEquals("Cardiología", dao.buscarPorId(id)?.especialidadSolicitada)
        assertNull(dao.buscarPorId(999))
    }

    @Test
    fun cambiarEstadoSoloFuncionaSiElEstadoActualCoincide() = runBlocking {
        val (paciente, cmi, hospital) = prepararReferencias()
        val dao = db.referenciaDao()
        val id = dao.insertar(
            ReferenciaEntity(
                idPaciente = paciente,
                idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología",
                fecha = "2026-11-27T10:00:00"
            )
        ).toInt()
        val primera = dao.cambiarEstado(id, EstadoReferencia.REGISTRADA, EstadoReferencia.ENVIADA)
        val segunda = dao.cambiarEstado(id, EstadoReferencia.REGISTRADA, EstadoReferencia.ENVIADA)
        assertEquals(1, primera)
        assertEquals(0, segunda)
        assertEquals(EstadoReferencia.ENVIADA, dao.buscarPorId(id)?.estado)
    }

    @Test
    fun actualizarUrlApiCambiaLaDireccionDelEstablecimiento() = runBlocking {
        val (_, _, hospital) = prepararReferencias()
        val dao = db.establecimientoDao()
        dao.actualizarUrlApi(hospital, "http://192.168.1.10:8080")
        assertEquals("http://192.168.1.10:8080", dao.buscarPorId(hospital)?.urlApi)
    }

    // Devuelve: paciente, hospital y usuario del CMI
    private suspend fun prepararAutorizaciones(): Triple<Int, Int, Int> {
        val cmi = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val hospital = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "Hospital", tipo = TipoEstablecimiento.HOSPITAL)
        ).toInt()
        val paciente = db.pacienteDao().insertar(
            PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00")
        ).toInt()
        val usuario = db.usuarioDao().insertar(
            UsuarioEntity(idEstablecimiento = cmi, nombreUsuario = "admin.cmi", claveHash = "x")
        ).toInt()
        return Triple(paciente, hospital, usuario)
    }

    private fun autorizacion(
        paciente: Int,
        hospital: Int,
        usuario: Int,
        fin: String,
        estado: String = EstadoAutorizacion.VIGENTE
    ) = AutorizacionEntity(
        idPaciente = paciente,
        idEstablecimientoAutorizado = hospital,
        idUsuarioRegistro = usuario,
        fechaInicio = "2026-11-27T10:00:00",
        fechaFin = fin,
        estado = estado
    )

    @Test
    fun guardaYListaLasAutorizacionesDelPacienteDeLaMasNuevaALaMasAntigua() = runBlocking {
        val (paciente, hospital, usuario) = prepararAutorizaciones()
        val dao = db.autorizacionDao()
        dao.insertar(autorizacion(paciente, hospital, usuario, "2026-12-27T10:00:00"))
        dao.insertar(autorizacion(paciente, hospital, usuario, "2027-02-25T10:00:00"))

        val lista = dao.listarPorPaciente(paciente).first()

        assertEquals(2, lista.size)
        assertEquals("2027-02-25T10:00:00", lista[0].fechaFin)
    }

    @Test
    fun buscarVigenteIgnoraLasVencidasLasRevocadasYLasQueYaPasaron() = runBlocking {
        val (paciente, hospital, usuario) = prepararAutorizaciones()
        val dao = db.autorizacionDao()
        val buena = dao.insertar(
            autorizacion(paciente, hospital, usuario, "2026-12-27T10:00:00")
        ).toInt()
        dao.insertar(
            autorizacion(paciente, hospital, usuario, "2027-12-27T10:00:00", EstadoAutorizacion.REVOCADA)
        )
        dao.insertar(autorizacion(paciente, hospital, usuario, "2026-11-01T10:00:00"))

        val hoy = dao.buscarVigente(paciente, hospital, EstadoAutorizacion.VIGENTE, "2026-11-28T00:00:00")
        val despues = dao.buscarVigente(paciente, hospital, EstadoAutorizacion.VIGENTE, "2027-01-01T00:00:00")

        assertEquals(buena, hoy?.id)
        assertNull(despues)
    }

    @Test
    fun vencerCaducadasCambiaSoloLasQueYaPasaronSuFechaFin() = runBlocking {
        val (paciente, hospital, usuario) = prepararAutorizaciones()
        val dao = db.autorizacionDao()
        val pasada = dao.insertar(
            autorizacion(paciente, hospital, usuario, "2026-11-01T10:00:00")
        ).toInt()
        val futura = dao.insertar(
            autorizacion(paciente, hospital, usuario, "2026-12-27T10:00:00")
        ).toInt()

        val cambiadas = dao.vencerCaducadas(
            "2026-11-28T00:00:00", EstadoAutorizacion.VIGENTE, EstadoAutorizacion.VENCIDA
        )

        assertEquals(1, cambiadas)
        assertEquals(EstadoAutorizacion.VENCIDA, dao.buscarPorId(pasada)?.estado)
        assertEquals(EstadoAutorizacion.VIGENTE, dao.buscarPorId(futura)?.estado)
    }

    @Test
    fun unaAutorizacionSoloSePuedeRevocarUnaVez() = runBlocking {
        val (paciente, hospital, usuario) = prepararAutorizaciones()
        val dao = db.autorizacionDao()
        val id = dao.insertar(
            autorizacion(paciente, hospital, usuario, "2026-12-27T10:00:00")
        ).toInt()

        val primera = dao.cambiarEstado(id, EstadoAutorizacion.VIGENTE, EstadoAutorizacion.REVOCADA)
        val segunda = dao.cambiarEstado(id, EstadoAutorizacion.VIGENTE, EstadoAutorizacion.REVOCADA)

        assertEquals(1, primera)
        assertEquals(0, segunda)
        assertEquals(EstadoAutorizacion.REVOCADA, dao.buscarPorId(id)?.estado)
    }

    @Test
    fun laBaseRechazaUnaAutorizacionConPacienteInexistente() = runBlocking {
        val (_, hospital, usuario) = prepararAutorizaciones()
        try {
            db.autorizacionDao().insertar(
                autorizacion(999, hospital, usuario, "2026-12-27T10:00:00")
            )
            fail("La base debió rechazar un paciente que no existe")
        } catch (e: SQLiteConstraintException) {
            // Esperado: la clave foránea a paciente hace su trabajo
        }
    }

    @Test
    fun listarRevocadasVigentesDevuelveSoloLasRevocadasQueTodaviaRigen() = runBlocking {
        val (paciente, hospital, usuario) = prepararAutorizaciones()
        val dao = db.autorizacionDao()
        val futura = dao.insertar(
            autorizacion(paciente, hospital, usuario, "2026-12-27T10:00:00", EstadoAutorizacion.REVOCADA)
        ).toInt()
        dao.insertar(
            autorizacion(paciente, hospital, usuario, "2026-11-01T10:00:00", EstadoAutorizacion.REVOCADA)
        )
        dao.insertar(autorizacion(paciente, hospital, usuario, "2026-12-27T10:00:00"))

        val pendientes = dao.listarRevocadasVigentes(
            EstadoAutorizacion.REVOCADA, "2026-11-28T00:00:00"
        )

        assertEquals(listOf(futura), pendientes.map { it.id })
    }

    @Test
    fun unTextoConSqlComoCodigoNoDevuelveFilasPorqueLosParametrosVanEnlazados() = runBlocking {
        val dao = db.pacienteDao()
        dao.insertar(PacienteEntity(codigoAnonimo = "PAC-0001", fechaRegistro = "2026-11-27T08:00:00"))

        val intento = dao.buscarPorCodigo("' OR '1'='1")

        assertNull(intento)
        // La tabla sigue intacta
        assertEquals(1, dao.listar().first().size)
    }

    private fun registro(usuario: Int?, paciente: Int?, hora: String, resultado: String) =
        RegistroAuditoriaEntity(
            idUsuario = usuario, idPaciente = paciente, fechaHora = hora,
            accion = AccionAuditoria.ENVIO_REFERENCIA, resultado = resultado
        )

    @Test
    fun laAuditoriaSeFiltraPorResultadoPacienteYFecha() = runBlocking {
        val (paciente, _, usuario) = prepararAutorizaciones()
        val dao = db.registroAuditoriaDao()
        dao.insertar(registro(usuario, paciente, "2026-12-05T09:00:00", ResultadoAuditoria.PERMITIDO))
        dao.insertar(registro(usuario, paciente, "2026-12-05T10:00:00", ResultadoAuditoria.DENEGADO))
        dao.insertar(registro(usuario, null, "2026-12-06T08:00:00", ResultadoAuditoria.PERMITIDO))

        // Sin filtros: todo, del más reciente al más antiguo
        val todo = dao.filtrar().first()
        assertEquals(3, todo.size)
        assertEquals("2026-12-06T08:00:00", todo.first().fechaHora)

        assertEquals(1, dao.filtrar(resultado = ResultadoAuditoria.DENEGADO).first().size)
        assertEquals(2, dao.filtrar(idPaciente = paciente).first().size)
        assertEquals(
            2,
            dao.filtrar(desde = "2026-12-05T00:00:00", hasta = "2026-12-05T23:59:59").first().size
        )
    }

    @Test
    fun laAuditoriaAceptaUnRegistroSinUsuarioNiPaciente() = runBlocking {
        // Un inicio de sesión fallido no tiene usuario conocido ni paciente
        db.registroAuditoriaDao().insertar(
            RegistroAuditoriaEntity(
                idUsuario = null, idPaciente = null, fechaHora = "2026-12-05T09:00:00",
                accion = AccionAuditoria.INICIO_SESION, resultado = ResultadoAuditoria.DENEGADO,
                detalle = "usuario.desconocido"
            )
        )

        assertEquals(1, db.registroAuditoriaDao().filtrar().first().size)
    }

    @Test
    fun unaReferenciaSoloPuedeTenerUnaContrarreferencia() = runBlocking {
        val (paciente, hospital, _) = prepararAutorizaciones()
        val cmi = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI 2", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val referencia = db.referenciaDao().insertar(
            ReferenciaEntity(
                idPaciente = paciente, idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología", fecha = "2026-12-05T10:00:00"
            )
        ).toInt()
        val dao = db.contrarreferenciaDao()
        val contra = ContrarreferenciaEntity(
            idReferencia = referencia, indicaciones = "Control en 30 días",
            fechaEnvio = "2026-12-05T12:00:00"
        )
        dao.insertar(contra)

        assertNull(dao.buscarPorReferencia(referencia)?.fechaConfirmacion)
        try {
            dao.insertar(contra.copy(indicaciones = "Otra"))
            fail("La base debió rechazar una segunda contrarreferencia")
        } catch (e: SQLiteConstraintException) {
            // Esperado: id_referencia es único
        }
    }

    @Test
    fun confirmarLaRecepcionActualizaLaContrarreferenciaConUpdate() = runBlocking {
        val (paciente, hospital, _) = prepararAutorizaciones()
        val cmi = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI 3", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val referencia = db.referenciaDao().insertar(
            ReferenciaEntity(
                idPaciente = paciente, idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología", fecha = "2026-12-05T10:00:00"
            )
        ).toInt()
        val dao = db.contrarreferenciaDao()
        dao.insertar(
            ContrarreferenciaEntity(
                idReferencia = referencia, indicaciones = "Control en 30 días",
                fechaEnvio = "2026-12-05T12:00:00"
            )
        )
        val guardada = dao.buscarPorReferencia(referencia)!!

        val cambiadas = dao.actualizar(guardada.copy(fechaConfirmacion = "2026-12-05T21:00:00"))

        assertEquals(1, cambiadas)
        assertEquals("2026-12-05T21:00:00", dao.buscarPorReferencia(referencia)!!.fechaConfirmacion)
        assertEquals(1, dao.listar().first().size)
    }

    private fun medicion(cmi: Int, escenario: String, fecha: String, incompletas: Double?) =
        MedicionProcesoEntity(
            idEstablecimiento = cmi, escenario = escenario,
            pctReferenciasIncompletas = incompletas, pctNoPertinentes = null,
            contrarreferenciasPor100 = null, pctAccesosAutorizados = null,
            pctExamenesRepetidos = null, pasosRegistro = null, tiempoRegistroMin = null,
            fechaRegistro = fecha, fuente = "Prueba"
        )

    @Test
    fun ultimaDevuelveElCorteMasRecienteDelEscenario() = runBlocking {
        val cmi = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val dao = db.medicionProcesoDao()
        dao.insertar(medicion(cmi, EscenarioMedicion.LINEA_BASE, "2030-01-01T00:00:00", 99.0))
        dao.insertar(medicion(cmi, EscenarioMedicion.PILOTO, "2026-12-21T10:00:00", 20.0))
        dao.insertar(medicion(cmi, EscenarioMedicion.PILOTO, "2026-12-28T10:00:00", 10.0))

        val ultimo = dao.ultima(EscenarioMedicion.PILOTO, cmi).first()

        // El más reciente del PILOTO, aunque la LINEA_BASE tenga una fecha posterior
        assertEquals(10.0, ultimo!!.pctReferenciasIncompletas!!, 0.0)
        assertEquals(EscenarioMedicion.PILOTO, ultimo.escenario)
        assertEquals(2, dao.contar(EscenarioMedicion.PILOTO))
        assertNull(dao.ultima(EscenarioMedicion.PILOTO, cmi + 1).first())
    }

    @Test
    fun unValorSinDatoSeGuardaComoNulo() = runBlocking {
        val cmi = db.establecimientoDao().insertar(
            EstablecimientoEntity(nombre = "CMI", tipo = TipoEstablecimiento.CMI)
        ).toInt()
        val dao = db.medicionProcesoDao()
        dao.insertar(medicion(cmi, EscenarioMedicion.LINEA_BASE, "2019-10-31T00:00:00", null))

        val guardada = dao.ultima(EscenarioMedicion.LINEA_BASE, cmi).first()!!

        // Nulo, no cero: "sin dato" no es "medimos y no hubo ninguno"
        assertNull(guardada.pctReferenciasIncompletas)
        assertNull(guardada.pasosRegistro)
    }

    private fun item(tipo: String) = ItemClinicoEntity(
        idResumen = 0, tipo = tipo, descripcion = "Prueba", fechaRegistro = "2026-12-06T09:00:00"
    )

    @Test
    fun tiposDelUltimoResumenTomaSoloElUltimoDeLosPacientesReferidosDesdeElOrigen() = runBlocking {
        val (referido, cmi, hospital) = prepararReferencias()
        val otro = db.pacienteDao().insertar(
            PacienteEntity(codigoAnonimo = "PAC-0002", fechaRegistro = "2026-11-27T08:00:00")
        ).toInt()
        db.referenciaDao().insertar(
            ReferenciaEntity(
                idPaciente = referido, idEstablecimientoOrigen = cmi,
                idEstablecimientoDestino = hospital,
                especialidadSolicitada = "Cardiología", fecha = "2026-12-06T10:00:00"
            )
        )
        val dao = db.resumenClinicoDao()
        fun resumen(paciente: Int) = ResumenClinicoEntity(
            idPaciente = paciente, idEstablecimientoOrigen = cmi,
            fechaGeneracion = "2026-12-06T09:00:00"
        )
        dao.guardarCompleto(resumen(referido), listOf(item(TipoItem.ALERGIA)))
        dao.guardarCompleto(
            resumen(referido),
            listOf(item(TipoItem.MEDICAMENTO), item(TipoItem.RESULTADO))
        )
        // El otro paciente no tiene referencias del CMI: no entra
        dao.guardarCompleto(resumen(otro), listOf(item(TipoItem.ALERGIA)))

        val filas = dao.tiposDelUltimoResumen(cmi)

        assertEquals(
            setOf(TipoItem.MEDICAMENTO, TipoItem.RESULTADO),
            filas.map { it.tipo }.toSet()
        )
        assertTrue(filas.all { it.idPaciente == referido })
        assertTrue(dao.tiposDelUltimoResumen(hospital).isEmpty())
    }
}
