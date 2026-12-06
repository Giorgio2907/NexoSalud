package pe.edu.unmsm.nexosalud.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import pe.edu.unmsm.nexosalud.data.auth.Sesion
import pe.edu.unmsm.nexosalud.data.local.AccionAuditoria
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaDao
import pe.edu.unmsm.nexosalud.data.local.EscenarioMedicion
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoDao
import pe.edu.unmsm.nexosalud.data.local.MedicionProcesoEntity
import pe.edu.unmsm.nexosalud.data.local.ReferenciaDao
import pe.edu.unmsm.nexosalud.data.local.RegistroAuditoriaDao
import pe.edu.unmsm.nexosalud.data.local.ResultadoAuditoria
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoDao
import java.time.LocalDateTime
import javax.inject.Inject

// D2: lo que la app no puede medir sola y se ingresa con los datos de la validación
data class MedicionManual(
    val pctExamenesRepetidos: Double?,
    val pasosRegistro: Int?,
    val tiempoRegistroMin: Double?
) {
    companion object {
        // Lo que se escribe en el diálogo del panel. Vacío es "sin dato"; acepta coma decimal.
        fun leer(examenes: String, pasos: String, tiempo: String): MedicionManual {
            fun decimal(texto: String, nombre: String): Double? {
                val limpio = texto.trim().replace(',', '.')
                if (limpio.isEmpty()) return null
                return limpio.toDoubleOrNull()
                    ?: throw IllegalArgumentException("$nombre: escriba un número")
            }
            val pasosLimpio = pasos.trim()
            val numeroPasos = if (pasosLimpio.isEmpty()) null else pasosLimpio.toIntOrNull()
                ?: throw IllegalArgumentException("Pasos: escriba un número entero")
            return MedicionManual(
                pctExamenesRepetidos = decimal(examenes, "Exámenes repetidos"),
                pasosRegistro = numeroPasos,
                tiempoRegistroMin = decimal(tiempo, "Tiempo")
            )
        }
    }
}

// RF15: junta los datos del CMI, calcula los indicadores y guarda los cortes del piloto
class PanelRepository @Inject constructor(
    private val referenciaDao: ReferenciaDao,
    private val resumenDao: ResumenClinicoDao,
    private val contrarreferenciaDao: ContrarreferenciaDao,
    private val auditoriaDao: RegistroAuditoriaDao,
    private val medicionDao: MedicionProcesoDao,
    private val auth: AuthRepository
) {
    fun lineaBase(idCmi: Int): Flow<MedicionProcesoEntity?> =
        medicionDao.ultima(EscenarioMedicion.LINEA_BASE, idCmi)

    fun ultimoCorte(idCmi: Int): Flow<MedicionProcesoEntity?> =
        medicionDao.ultima(EscenarioMedicion.PILOTO, idCmi)

    // Calcula sin guardar: es lo que el panel muestra "en vivo"
    suspend fun calcular(): IndicadoresCalculados {
        val sesion = sesionCmi()
        val referencias = referenciaDao.listarDeOrigen(sesion.idEstablecimiento)
        val contras = contrarreferenciaDao.listar().first().map { it.idReferencia }.toSet()
        val auditoria = auditoriaDao.filtrar().first()

        // Se marca por referencia: el 4.2 escribe "Referencia N" en el detalle del envío permitido
        val referenciasConEnvioPermitido = auditoria
            .filter {
                it.accion == AccionAuditoria.ENVIO_REFERENCIA &&
                    it.resultado == ResultadoAuditoria.PERMITIDO
            }
            .mapNotNull { Indicadores.idReferenciaDelDetalle(it.detalle) }
            .toSet()

        // Un paciente con varias referencias tiene un solo último resumen: se lee una vez
        val tiposPorPaciente = mutableMapOf<Int, Set<String>>()
        val medidas = referencias.map { r ->
            val tipos = tiposPorPaciente.getOrPut(r.idPaciente) {
                resumenDao.ultimoConItems(r.idPaciente)?.items?.map { it.tipo }?.toSet().orEmpty()
            }
            ReferenciaMedida(
                id = r.id,
                enviada = r.estado != EstadoReferencia.REGISTRADA,
                tiposEnResumen = tipos,
                tieneContrarreferencia = r.id in contras,
                envioAuditado = r.id in referenciasConEnvioPermitido
            )
        }
        val decisiones = auditoria.count { it.accion == AccionAuditoria.DECISION_PERTINENCIA }
        return Indicadores.calcular(medidas, referencias.size, decisiones)
    }

    // Guarda el corte del piloto: lo calculado más lo medido a mano en la validación (D2)
    suspend fun guardarCorte(
        manual: MedicionManual,
        ahora: LocalDateTime = LocalDateTime.now()
    ): Long {
        val sesion = sesionCmi()
        manual.pctExamenesRepetidos?.let {
            require(it in 0.0..100.0) { "El porcentaje debe estar entre 0 y 100" }
        }
        manual.pasosRegistro?.let {
            require(it in 1..100) { "Los pasos deben estar entre 1 y 100" }
        }
        manual.tiempoRegistroMin?.let {
            require(it > 0 && it <= 240) { "El tiempo debe estar entre 0 y 240 minutos" }
        }

        val c = calcular()
        return medicionDao.insertar(
            MedicionProcesoEntity(
                idEstablecimiento = sesion.idEstablecimiento,
                escenario = EscenarioMedicion.PILOTO,
                pctReferenciasIncompletas = c.pctIncompletas,
                pctNoPertinentes = c.pctNoPertinentes,
                contrarreferenciasPor100 = c.contrarreferenciasPor100,
                pctAccesosAutorizados = c.pctAccesosAutorizados,
                pctExamenesRepetidos = manual.pctExamenesRepetidos,
                pasosRegistro = manual.pasosRegistro,
                tiempoRegistroMin = manual.tiempoRegistroMin,
                fechaRegistro = ReglasAutorizacion.aIso(ahora),
                fuente = "Piloto NEXO SALUD: ${c.enviadas} referencias enviadas"
            )
        )
    }

    private fun sesionCmi(): Sesion {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { "El panel del piloto se calcula con los datos del CMI" }
        return sesion
    }
}
