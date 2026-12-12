package pe.edu.unmsm.nexosalud.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EsquemaClaro = lightColorScheme(
    primary = PrimarioClaro,
    onPrimary = Color.White,
    primaryContainer = PrimarioContClaro,
    onPrimaryContainer = SobrePrimarioContClaro,
    secondary = SecundarioClaro,
    onSecondary = Color.White,
    secondaryContainer = SecundarioContClaro,
    onSecondaryContainer = SobreSecundarioContClaro,
    tertiary = TerciarioClaro,
    onTertiary = Color.White,
    tertiaryContainer = TerciarioContClaro,
    onTertiaryContainer = SobreTerciarioContClaro,
    error = ErrorClaro,
    onError = Color.White,
    errorContainer = ErrorContClaro,
    onErrorContainer = SobreErrorContClaro,
    background = FondoClaro,
    onBackground = TextoClaro,
    surface = Color.White,
    onSurface = TextoClaro,
    surfaceVariant = SuperficieVarianteClaro,
    onSurfaceVariant = TextoVarianteClaro,
    outline = BordeClaro,
    outlineVariant = BordeSuaveClaro,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F7F8),
    surfaceContainer = Color(0xFFEAF3F5),
    surfaceContainerHigh = Color(0xFFE3EEF0),
    surfaceContainerHighest = Color(0xFFDCE8EA)
)

private val EsquemaOscuro = darkColorScheme(
    primary = PrimarioOscuro,
    onPrimary = SobrePrimarioOscuro,
    primaryContainer = PrimarioContOscuro,
    onPrimaryContainer = SobrePrimarioContOscuro,
    secondary = SecundarioOscuro,
    onSecondary = SobreSecundarioOscuro,
    secondaryContainer = SecundarioContOscuro,
    onSecondaryContainer = SobreSecundarioContOscuro,
    tertiary = TerciarioOscuro,
    onTertiary = SobreTerciarioOscuro,
    tertiaryContainer = TerciarioContOscuro,
    onTertiaryContainer = SobreTerciarioContOscuro,
    error = ErrorOscuro,
    onError = SobreErrorOscuro,
    errorContainer = ErrorContOscuro,
    onErrorContainer = SobreErrorContOscuro,
    background = FondoOscuro,
    onBackground = TextoOscuro,
    surface = FondoOscuro,
    onSurface = TextoOscuro,
    surfaceVariant = SuperficieVarianteOscuro,
    onSurfaceVariant = TextoVarianteOscuro,
    outline = BordeOscuro,
    outlineVariant = BordeSuaveOscuro,
    surfaceContainerLowest = Color(0xFF0A1415),
    surfaceContainerLow = Color(0xFF142124),
    surfaceContainer = Color(0xFF18282B),
    surfaceContainerHigh = Color(0xFF223235),
    surfaceContainerHighest = Color(0xFF2C3D40)
)

private val FormasNexo = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

// Aplica los colores y la tipografía de la app (claro u oscuro)
@Composable
fun NexoSaludTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colores = if (darkTheme) EsquemaOscuro else EsquemaClaro
    val propios = if (darkTheme) ColoresNexoOscuro else ColoresNexoClaro

    CompositionLocalProvider(LocalColoresNexo provides propios) {
        MaterialTheme(
            colorScheme = colores,
            typography = Typography,
            shapes = FormasNexo,
            content = content
        )
    }
}