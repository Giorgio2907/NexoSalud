package pe.edu.unmsm.nexosalud.ui.screens.pacientes

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.PacienteEntity
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.repository.AutorizacionVista
import pe.edu.unmsm.nexosalud.data.repository.Pertinencia
import pe.edu.unmsm.nexosalud.data.repository.ReferenciaVista
import pe.edu.unmsm.nexosalud.data.repository.ResumenConAlerta
import pe.edu.unmsm.nexosalud.model.AutorizacionViewModel
import pe.edu.unmsm.nexosalud.model.ContrarreferenciaViewModel
import pe.edu.unmsm.nexosalud.data.local.ContrarreferenciaEntity
import pe.edu.unmsm.nexosalud.model.PacienteViewModel
import pe.edu.unmsm.nexosalud.model.ReferenciaViewModel
import pe.edu.unmsm.nexosalud.model.ResumenViewModel
import pe.edu.unmsm.nexosalud.ui.components.AvisoUi
import pe.edu.unmsm.nexosalud.ui.components.EstadoVacio
import pe.edu.unmsm.nexosalud.ui.components.Etiqueta
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaEstadoAutorizacion
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaEstadoReferencia
import pe.edu.unmsm.nexosalud.ui.components.EtiquetaTipoItem
import pe.edu.unmsm.nexosalud.ui.components.TipoAviso
import pe.edu.unmsm.nexosalud.ui.theme.nexo

// Pantalla con los datos del paciente, sus resúmenes, referencias y autorizaciones
@Composable
fun DetallePacienteScreen(
    idPaciente: Int,
    viewModel: PacienteViewModel,
    resumenViewModel: ResumenViewModel,
    referenciaViewModel: ReferenciaViewModel,
    autorizacionViewModel: AutorizacionViewModel,
    contrarreferenciaViewModel: ContrarreferenciaViewModel,
    onNuevoResumen: () -> Unit,
    onNuevaAutorizacion: () -> Unit,
    onNuevaReferencia: () -> Unit,
    onVolver: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme

    val flujo = remember(idPaciente) { viewModel.listarPorId(idPaciente) }
    val resultado by flujo.collectAsState(initial = null)

    val flujoResumenes = remember(idPaciente) { resumenViewModel.resumenesDe(idPaciente) }
    val resumenes by flujoResumenes.collectAsState(initial = emptyList())

    val flujoReferencias = remember(idPaciente) { referenciaViewModel.referenciasDe(idPaciente) }
    val referencias by flujoReferencias.collectAsState(initial = emptyList())
    val contrarreferencias by contrarreferenciaViewModel.porReferencia.collectAsState()
    val mensajeContra by contrarreferenciaViewModel.mensaje.collectAsState()
    val ocupadoContra by contrarreferenciaViewModel.ocupado.collectAsState()

    val flujoAutorizaciones =
        remember(idPaciente) { autorizacionViewModel.autorizacionesDe(idPaciente) }
    val autorizaciones by flujoAutorizaciones.collectAsState(initial = emptyList())
    val revocandoId by autorizacionViewModel.revocando.collectAsState()
    var idPorRevocar by rememberSaveable { mutableStateOf<Int?>(null) }

    // Al entrar al detalle: se guardan como vencidas las caducadas
    // y se reintenta avisar al hospital las revocaciones pendientes
    LaunchedEffect(idPaciente) {
        autorizacionViewModel.actualizarVencimientos()
        autorizacionViewModel.sincronizarRevocaciones()
    }
    val resultadoRevocacion by autorizacionViewModel.resultadoRevocacion.collectAsState()
    val mensajeAutorizacion by autorizacionViewModel.mensaje.collectAsState()
    // Arriba solo se ven los avisos de éxito; los errores de revocar salen dentro del diálogo
    val avisoAutorizacion = mensajeAutorizacion?.takeIf { !it.esError }
    LaunchedEffect(avisoAutorizacion) {
        if (avisoAutorizacion != null) {
            delay(4000)
            autorizacionViewModel.mensajeMostrado()
        }
    }

    val mensajeResumen by resumenViewModel.mensaje.collectAsState()
    val mensajeReferencia by referenciaViewModel.mensaje.collectAsState()
    val avisoResumen = mensajeResumen
    val avisoReferencia = mensajeReferencia
    val paquete by referenciaViewModel.paquete.collectAsState()
    val enviandoId by referenciaViewModel.enviando.collectAsState()
    val resultadoEnvio by referenciaViewModel.resultadoEnvio.collectAsState()
    var idPorEnviar by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(avisoResumen) {
        if (avisoResumen != null) {
            delay(4000)
            resumenViewModel.mensajeMostrado()
        }
    }
    LaunchedEffect(avisoReferencia) {
        if (avisoReferencia != null) {
            delay(4000)
            referenciaViewModel.mensajeMostrado()
        }
    }

    val aviso = listOfNotNull(avisoResumen, avisoReferencia, avisoAutorizacion).firstOrNull()
    val lista = resultado

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            lista == null -> item {
                Text("Cargando...", color = esquema.onSurfaceVariant)
            }

            lista.isEmpty() -> item {
                AvisoUi(texto = "Este paciente no existe", tipo = TipoAviso.ERROR)
            }

            else -> {
                item { TarjetaPaciente(lista[0]) }

                aviso?.let { mensaje ->
                    item {
                        AvisoUi(
                            texto = mensaje.texto,
                            tipo = if (mensaje.esError) TipoAviso.ERROR else TipoAviso.EXITO
                        )
                    }
                }

                // ----- Resúmenes clínicos -----
                item {
                    val conAlerta = resumenes.count { it.tieneAlerta }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Resúmenes clínicos", style = MaterialTheme.typography.titleMedium)
                        Etiqueta(
                            texto = "${resumenes.size}",
                            fondo = esquema.primaryContainer,
                            contenido = esquema.onPrimaryContainer
                        )
                        if (conAlerta > 0) {
                            Etiqueta(
                                texto = "$conAlerta con alerta",
                                fondo = esquema.tertiaryContainer,
                                contenido = esquema.onTertiaryContainer
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = onNuevoResumen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) { Text("Registrar resumen clínico") }
                }

                if (resumenes.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = esquema.surface),
                            border = BorderStroke(1.dp, esquema.outlineVariant)
                        ) {
                            EstadoVacio(
                                icono = Icons.Default.Description,
                                texto = "Aún no hay resúmenes registrados"
                            )
                        }
                    }
                } else {
                    items(resumenes, key = { "resumen-${it.datos.resumen.id}" }) { registro ->
                        TarjetaResumen(registro)
                    }
                }

                // ----- Autorizaciones -----
                item {
                    val vigentes = autorizaciones.count { it.estado == EstadoAutorizacion.VIGENTE }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Autorizaciones", style = MaterialTheme.typography.titleMedium)
                        Etiqueta(
                            texto = "${autorizaciones.size}",
                            fondo = esquema.primaryContainer,
                            contenido = esquema.onPrimaryContainer
                        )
                        if (vigentes > 0) {
                            Etiqueta(
                                texto = "$vigentes vigente",
                                fondo = MaterialTheme.nexo.exitoContenedor,
                                contenido = MaterialTheme.nexo.sobreExitoContenedor
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = onNuevaAutorizacion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) { Text("Registrar autorización") }
                }

                if (autorizaciones.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = esquema.surface),
                            border = BorderStroke(1.dp, esquema.outlineVariant)
                        ) {
                            EstadoVacio(
                                icono = Icons.Default.VerifiedUser,
                                texto = "Aún no hay autorizaciones registradas"
                            )
                        }
                    }
                } else {
                    items(autorizaciones, key = { "autorizacion-${it.autorizacion.id}" }) { vista ->
                        TarjetaAutorizacion(
                            vista = vista,
                            bloqueado = revocandoId != null,
                            onRevocar = {
                                autorizacionViewModel.mensajeMostrado()
                                idPorRevocar = vista.autorizacion.id
                            }
                        )
                    }
                }

                // ----- Referencias -----
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Referencias", style = MaterialTheme.typography.titleMedium)
                        Etiqueta(
                            texto = "${referencias.size}",
                            fondo = esquema.primaryContainer,
                            contenido = esquema.onPrimaryContainer
                        )
                        Spacer(Modifier.weight(1f))
                        // RF14: trae las contrarreferencias que el hospital ya registró
                        TextButton(
                            onClick = { contrarreferenciaViewModel.sincronizar() },
                            enabled = !ocupadoContra
                        ) { Text("Buscar retornos") }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = onNuevaReferencia,
                            enabled = resumenes.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) { Text("Registrar referencia") }
                        if (resumenes.isEmpty()) {
                            Text(
                                "Registre primero un resumen clínico para poder referir al paciente",
                                style = MaterialTheme.typography.bodySmall,
                                color = esquema.onSurfaceVariant
                            )
                        }
                    }
                }

                if (referencias.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = esquema.surface),
                            border = BorderStroke(1.dp, esquema.outlineVariant)
                        ) {
                            EstadoVacio(
                                icono = Icons.AutoMirrored.Filled.Send,
                                texto = "Aún no hay referencias registradas"
                            )
                        }
                    }
                } else {
                    items(referencias, key = { "referencia-${it.referencia.id}" }) { vista ->
                        // ¿Hay una autorización vigente para el hospital de esta referencia?
                        val autorizado = autorizaciones.any {
                            it.estado == EstadoAutorizacion.VIGENTE &&
                                it.autorizacion.idEstablecimientoAutorizado ==
                                vista.referencia.idEstablecimientoDestino
                        }
                        TarjetaReferencia(
                            vista = vista,
                            autorizado = autorizado,
                            enviando = enviandoId == vista.referencia.id,
                            bloqueado = enviandoId != null,
                            onEnviar = { idPorEnviar = vista.referencia.id },
                            onVerPaquete = { referenciaViewModel.verPaquete(vista.referencia.id) },
                            contrarreferencia = contrarreferencias[vista.referencia.id],
                            confirmando = ocupadoContra,
                            onConfirmar = { contrarreferenciaViewModel.confirmar(vista.referencia.id) }
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onVolver,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) { Text("Volver a la lista") }
        }
    }

    paquete?.let { texto ->
        AlertDialog(
            onDismissRequest = referenciaViewModel::cerrarPaquete,
            title = { Text("Paquete FHIR (Bundle document)") },
            text = {
                Box(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = texto,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = referenciaViewModel::cerrarPaquete) { Text("Cerrar") }
            }
        )
    }

    val porEnviar = referencias.firstOrNull { it.referencia.id == idPorEnviar }
    if (porEnviar != null) {
        AlertDialog(
            onDismissRequest = { idPorEnviar = null },
            title = { Text("¿Enviar la referencia al hospital?") },
            text = {
                Text(
                    "Se enviará la referencia de ${porEnviar.referencia.especialidadSolicitada} " +
                        "a ${porEnviar.nombreDestino} con el resumen clínico más reciente del " +
                        "paciente. El paquete solo incluye el código anonimizado"
                )
            },
            confirmButton = {
                Button(onClick = {
                    val id = porEnviar.referencia.id
                    idPorEnviar = null
                    referenciaViewModel.enviar(id)
                }) { Text("Enviar") }
            },
            dismissButton = {
                TextButton(onClick = { idPorEnviar = null }) { Text("Cancelar") }
            }
        )
    }

    mensajeContra?.let { mensaje ->
        AlertDialog(
            onDismissRequest = contrarreferenciaViewModel::mensajeMostrado,
            title = { Text("Contrarreferencias") },
            text = {
                AvisoUi(
                    texto = mensaje.texto,
                    tipo = if (mensaje.esError) TipoAviso.ERROR else TipoAviso.EXITO
                )
            },
            confirmButton = {
                TextButton(onClick = contrarreferenciaViewModel::mensajeMostrado) { Text("Aceptar") }
            }
        )
    }

    resultadoEnvio?.let { resultado ->
        AlertDialog(
            onDismissRequest = referenciaViewModel::cerrarResultadoEnvio,
            title = { Text("Envío al hospital") },
            text = {
                AvisoUi(
                    texto = resultado.texto,
                    tipo = if (resultado.esError) TipoAviso.ERROR else TipoAviso.EXITO
                )
            },
            confirmButton = {
                TextButton(onClick = referenciaViewModel::cerrarResultadoEnvio) { Text("Aceptar") }
            }
        )
    }

    val porRevocar = autorizaciones.firstOrNull { it.autorizacion.id == idPorRevocar }
    if (porRevocar != null) {
        val errorRevocacion = mensajeAutorizacion?.takeIf { it.esError }
        AlertDialog(
            onDismissRequest = {
                if (revocandoId == null) {
                    idPorRevocar = null
                    autorizacionViewModel.mensajeMostrado()
                }
            },
            title = { Text("¿Revocar la autorización?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Se revocará la autorización otorgada a ${porRevocar.nombreHospital}. " +
                            "Esta acción no se puede deshacer: para volver a autorizar habrá " +
                            "que registrar una nueva"
                    )
                    errorRevocacion?.let { AvisoUi(texto = it.texto, tipo = TipoAviso.ERROR) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        autorizacionViewModel.revocar(porRevocar.autorizacion.id) {
                            idPorRevocar = null
                        }
                    },
                    enabled = revocandoId == null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = esquema.error,
                        contentColor = esquema.onError
                    )
                ) { Text(if (revocandoId != null) "Revocando..." else "Revocar") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        idPorRevocar = null
                        autorizacionViewModel.mensajeMostrado()
                    },
                    enabled = revocandoId == null
                ) { Text("Cancelar") }
            }
        )
    }

    resultadoRevocacion?.let { resultado ->
        AlertDialog(
            onDismissRequest = autorizacionViewModel::cerrarResultadoRevocacion,
            title = { Text("Revocación pendiente de aviso") },
            text = { AvisoUi(texto = resultado.texto, tipo = TipoAviso.ERROR) },
            confirmButton = {
                TextButton(onClick = autorizacionViewModel::cerrarResultadoRevocacion) {
                    Text("Entendido")
                }
            }
        )
    }
}

// Tarjeta con el código y la fecha de registro del paciente
@Composable
private fun TarjetaPaciente(paciente: PacienteEntity) {
    val esquema = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(esquema.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = esquema.onPrimaryContainer
                )
            }
            Column {
                Text(
                    "Código anonimizado",
                    style = MaterialTheme.typography.labelMedium,
                    color = esquema.onSurfaceVariant
                )
                Text(paciente.codigoAnonimo, style = MaterialTheme.typography.titleLarge)
                Text(
                    "Registrado: ${fechaLegible(paciente.fechaRegistro)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = esquema.onSurfaceVariant
                )
            }
        }
    }
}

// Tarjeta de un resumen clínico con su diagnóstico principal
@Composable
private fun TarjetaResumen(registro: ResumenConAlerta) {
    val esquema = MaterialTheme.colorScheme
    val datos = registro.datos
    val principal = datos.items.firstOrNull { it.tipo == TipoItem.DIAGNOSTICO }
    val otros = datos.items.filter { it.tipo != TipoItem.DIAGNOSTICO }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Generado: ${fechaLegible(datos.resumen.fechaGeneracion)}",
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
            if (principal != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        principal.codigoCie10.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = esquema.primary
                    )
                    if (registro.tieneAlerta) {
                        Etiqueta(
                            texto = "No pertinente",
                            fondo = esquema.tertiaryContainer,
                            contenido = esquema.onTertiaryContainer
                        )
                    }
                }
                Text(principal.descripcion, style = MaterialTheme.typography.bodyMedium)
            }
            registro.diagnosticoNoPertinente?.let {
                AvisoUi(texto = Pertinencia.mensaje(it), tipo = TipoAviso.ALERTA)
            }
            if (otros.isNotEmpty()) {
                HorizontalDivider()
                otros.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EtiquetaTipoItem(item.tipo)
                        Text(
                            item.descripcion,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

// Tarjeta de una referencia con sus botones de enviar y ver paquete
@Composable
private fun TarjetaReferencia(
    vista: ReferenciaVista,
    autorizado: Boolean,
    enviando: Boolean,
    bloqueado: Boolean,
    onEnviar: () -> Unit,
    onVerPaquete: () -> Unit,
    contrarreferencia: ContrarreferenciaEntity?,
    confirmando: Boolean,
    onConfirmar: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme
    val pendiente = vista.referencia.estado == EstadoReferencia.REGISTRADA
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    vista.referencia.especialidadSolicitada,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                EtiquetaEstadoReferencia(vista.referencia.estado)
            }
            Text(
                "Destino: ${vista.nombreDestino}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Registrada: ${fechaLegible(vista.referencia.fecha)}",
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
            if (pendiente && !autorizado) {
                AvisoUi(
                    texto = "Falta una autorización vigente para este hospital: " +
                        "regístrela para poder enviar",
                    tipo = TipoAviso.INFO
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (pendiente) {
                    Button(onClick = onEnviar, enabled = !bloqueado && autorizado) {
                        Text(if (enviando) "Enviando..." else "Enviar al hospital")
                    }
                }
                TextButton(onClick = onVerPaquete) { Text("Ver paquete FHIR") }
            }
            contrarreferencia?.let { contra ->
                HorizontalDivider()
                Text("Contrarreferencia del hospital", style = MaterialTheme.typography.titleSmall)
                Text(contra.indicaciones, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Enviada: ${fechaLegible(contra.fechaEnvio)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = esquema.onSurfaceVariant
                )
                val confirmada = contra.fechaConfirmacion
                if (confirmada == null) {
                    Button(onClick = onConfirmar, enabled = !confirmando) {
                        Text(if (confirmando) "Confirmando..." else "Confirmar recepción")
                    }
                } else {
                    Text(
                        "Recepción confirmada: ${fechaLegible(confirmada)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = esquema.primary
                    )
                }
            }
        }
    }
}

// Tarjeta de una autorización con su estado y el botón de revocar
@Composable
private fun TarjetaAutorizacion(
    vista: AutorizacionVista,
    bloqueado: Boolean,
    onRevocar: () -> Unit
) {
    val esquema = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = esquema.surface),
        border = BorderStroke(1.dp, esquema.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    vista.nombreHospital,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                EtiquetaEstadoAutorizacion(vista.estado)
            }
            Text(
                "Desde: ${fechaLegible(vista.autorizacion.fechaInicio)}",
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
            Text(
                "Hasta: ${fechaLegible(vista.autorizacion.fechaFin)}",
                style = MaterialTheme.typography.labelMedium,
                color = esquema.onSurfaceVariant
            )
            vista.diasRestantes?.let { dias ->
                Text(
                    textoVencimiento(dias),
                    style = MaterialTheme.typography.labelLarge,
                    color = esquema.primary
                )
            }
            if (vista.estado == EstadoAutorizacion.VIGENTE) {
                TextButton(
                    onClick = onRevocar,
                    enabled = !bloqueado,
                    colors = ButtonDefaults.textButtonColors(contentColor = esquema.error)
                ) { Text("Revocar") }
            }
        }
    }
}

// Texto de los días que faltan para que venza una autorización
private fun textoVencimiento(dias: Long): String = when (dias) {
    0L -> "Vence hoy"
    1L -> "Vence en 1 día"
    else -> "Vence en $dias días"
}
