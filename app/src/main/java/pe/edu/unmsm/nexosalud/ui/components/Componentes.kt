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

enum class TipoAviso { EXITO, ERROR, ALERTA, INFO }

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