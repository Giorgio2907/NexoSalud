package pe.edu.unmsm.nexosalud.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pe.edu.unmsm.nexosalud.ui.theme.nexo
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.TextStyle
import pe.edu.unmsm.nexosalud.data.local.TipoItem
import pe.edu.unmsm.nexosalud.data.local.nombreTipoItem
import pe.edu.unmsm.nexosalud.data.local.EstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.nombreEstadoReferencia
import pe.edu.unmsm.nexosalud.data.local.EstadoAutorizacion
import pe.edu.unmsm.nexosalud.data.local.nombreEstadoAutorizacion
enum class TipoAviso { EXITO, ERROR, ALERTA, INFO }

// Aviso de color según su tipo (éxito, error, información)
@Composable
fun AvisoUi(texto: String, tipo: TipoAviso, modifier: Modifier = Modifier) {
    val esquema = MaterialTheme.colorScheme
    val (fondo, contenido, icono) = when (tipo) {
        TipoAviso.EXITO -> Triple(
            MaterialTheme.nexo.exitoContenedor,
            MaterialTheme.nexo.sobreExitoContenedor,
            Icons.Default.CheckCircle
        )
        TipoAviso.ERROR -> Triple(esquema.errorContainer, esquema.onErrorContainer, Icons.Default.Error)
        TipoAviso.ALERTA -> Triple(esquema.tertiaryContainer, esquema.onTertiaryContainer, Icons.Default.Warning)
        TipoAviso.INFO -> Triple(esquema.primaryContainer, esquema.onPrimaryContainer, Icons.Default.Info)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .background(fondo, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(imageVector = icono, contentDescription = null, tint = contenido)
        Text(text = texto, color = contenido, style = MaterialTheme.typography.bodyMedium)
    }
}

// Etiqueta pequeña con texto y colores
@Composable
fun Etiqueta(
    texto: String,
    fondo: Color,
    contenido: Color,
    modifier: Modifier = Modifier,
    estilo: TextStyle = MaterialTheme.typography.labelMedium,
    relleno: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
) {
    Text(
        text = texto,
        color = contenido,
        style = estilo,
        modifier = modifier
            .background(fondo, CircleShape)
            .padding(relleno)
    )
}

// Mensaje con ícono que se muestra cuando una lista está vacía
@Composable
fun EstadoVacio(icono: ImageVector, texto: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline
        )
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

// Etiqueta con el tipo de un ítem clínico
@Composable
fun EtiquetaTipoItem(tipo: String, modifier: Modifier = Modifier) {
    val esquema = MaterialTheme.colorScheme
    val (fondo, contenido) = when (tipo) {
        TipoItem.ALERGIA -> esquema.errorContainer to esquema.onErrorContainer
        TipoItem.RESULTADO -> esquema.primaryContainer to esquema.onPrimaryContainer
        else -> esquema.secondaryContainer to esquema.onSecondaryContainer
    }
    Etiqueta(texto = nombreTipoItem(tipo), fondo = fondo, contenido = contenido, modifier = modifier)
}

// Etiqueta con el estado de una referencia
@Composable
fun EtiquetaEstadoReferencia(estado: String, modifier: Modifier = Modifier) {
    val esquema = MaterialTheme.colorScheme
    val (fondo, contenido) = when (estado) {
        EstadoReferencia.REGISTRADA -> esquema.secondaryContainer to esquema.onSecondaryContainer
        EstadoReferencia.ENVIADA -> esquema.primaryContainer to esquema.onPrimaryContainer
        EstadoReferencia.RECIBIDA, EstadoReferencia.CONTRARREFERIDA ->
            MaterialTheme.nexo.exitoContenedor to MaterialTheme.nexo.sobreExitoContenedor
        else -> esquema.surfaceVariant to esquema.onSurfaceVariant
    }
    Etiqueta(
        texto = nombreEstadoReferencia(estado),
        fondo = fondo,
        contenido = contenido,
        modifier = modifier
    )
}

// Etiqueta con el estado de una autorización
@Composable
fun EtiquetaEstadoAutorizacion(estado: String, modifier: Modifier = Modifier) {
    val esquema = MaterialTheme.colorScheme
    val (fondo, contenido) = when (estado) {
        EstadoAutorizacion.VIGENTE ->
            MaterialTheme.nexo.exitoContenedor to MaterialTheme.nexo.sobreExitoContenedor
        EstadoAutorizacion.REVOCADA -> esquema.errorContainer to esquema.onErrorContainer
        else -> esquema.surfaceVariant to esquema.onSurfaceVariant
    }
    Etiqueta(
        texto = nombreEstadoAutorizacion(estado),
        fondo = fondo,
        contenido = contenido,
        modifier = modifier
    )
}
