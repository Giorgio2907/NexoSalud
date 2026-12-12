package pe.edu.unmsm.nexosalud.data.repository

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Dao
import pe.edu.unmsm.nexosalud.data.local.ItemClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.PacienteDao
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoDao
import pe.edu.unmsm.nexosalud.data.local.ResumenClinicoEntity
import pe.edu.unmsm.nexosalud.data.local.ResumenConItems
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.combine
import pe.edu.unmsm.nexosalud.data.local.DiagnosticoCie10Entity

data class ItemNuevo(val tipo: String, val descripcion: String)
data class ResumenConAlerta(
    val datos: ResumenConItems,
    val diagnosticoNoPertinente: DiagnosticoCie10Entity?
) {
    val tieneAlerta: Boolean get() = diagnosticoNoPertinente != null
}
class ResumenRepository @Inject constructor(
    private val resumenDao: ResumenClinicoDao,
    private val diagnosticoDao: DiagnosticoCie10Dao,
    private val pacienteDao: PacienteDao,
    private val auth: AuthRepository
) {
    // Lista los resúmenes del paciente y marca los diagnósticos no pertinentes
    fun listarPorPaciente(idPaciente: Int): Flow<List<ResumenConAlerta>> =
        combine(
            resumenDao.listarConItems(idPaciente),
            diagnosticoDao.listar()
        ) { resumenes, catalogo ->
            resumenes.map { resumen ->
                ResumenConAlerta(
                    datos = resumen,
                    diagnosticoNoPertinente =
                        Pertinencia.diagnosticoNoPertinente(resumen.items, catalogo)
                )
            }
        }.catch { e ->
            Log.e("ROOM", "Error al listar resúmenes", e)
            emit(emptyList())
        }

    // Valida y registra un resumen clínico con sus ítems
    suspend fun registrar(
        idPaciente: Int,
        codigoCie10: String?,
        otrosDatos: List<ItemNuevo>
    ): Long {
        val sesion = auth.sesion.value
            ?: throw IllegalArgumentException("Inicie sesión para continuar")
        require(sesion.esCmi) { "Solo el personal del CMI registra resúmenes clínicos" }

        require(pacienteDao.buscarPorId(idPaciente) != null) { "El paciente no existe" }

        val codigo = codigoCie10?.trim()?.uppercase().orEmpty()
        require(codigo.isNotEmpty()) { "El diagnóstico CIE-10 es obligatorio" }
        val diagnostico = diagnosticoDao.buscarPorCodigo(codigo)
            ?: throw IllegalArgumentException("El código CIE-10 no está en el catálogo")

        require(otrosDatos.size <= MAX_OTROS) {
            "Un resumen admite hasta $MAX_OTROS datos adicionales"
        }

        val ahora = ahoraIso()
        val adicionales = otrosDatos.map { dato ->
            require(dato.tipo in TIPOS_ADICIONALES) { "Tipo de dato clínico no válido" }
            val texto = dato.descripcion.trim()
            require(texto.length in 2..200 && '\n' !in texto) {
                "Cada dato clínico debe tener de 2 a 200 caracteres"
            }
            ItemClinicoEntity(
                idResumen = 0,
                tipo = dato.tipo,
                descripcion = texto,
                fechaRegistro = ahora
            )
        }

        val principal = ItemClinicoEntity(
            idResumen = 0,
            codigoCie10 = diagnostico.codigo,
            tipo = TipoItem.DIAGNOSTICO,
            descripcion = diagnostico.descripcion,
            fechaRegistro = ahora
        )

        return resumenDao.guardarCompleto(
            ResumenClinicoEntity(
                idPaciente = idPaciente,
                idEstablecimientoOrigen = sesion.idEstablecimiento,
                fechaGeneracion = ahora
            ),
            listOf(principal) + adicionales
        )
    }

    // Fecha y hora actual en formato ISO
    private fun ahoraIso(): String =
        LocalDateTime.now().withNano(0).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)

    companion object {
        const val MAX_OTROS = 20
        private val TIPOS_ADICIONALES =
            setOf(TipoItem.MEDICAMENTO, TipoItem.ALERGIA, TipoItem.RESULTADO)
    }
}