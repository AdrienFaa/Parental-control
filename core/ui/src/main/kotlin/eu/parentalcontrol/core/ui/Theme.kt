package eu.parentalcontrol.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Thème provisoire tiré de la maquette : accent turquoise, beaucoup de blanc.
 * La palette définitive viendra de l'identité de marque (nom de l'app pas encore choisi).
 */
object AppColors {
    val Turquoise = Color(0xFF1FB5AD)
    val TurquoiseDark = Color(0xFF138A84)
    val Ink = Color(0xFF1E2A32)
    val Background = Color(0xFFFFFFFF)
    val Surface = Color(0xFFF5F8F9)
    val Critical = Color(0xFFD64545)
}

private val LightColors = lightColorScheme(
    primary = AppColors.Turquoise,
    onPrimary = Color.White,
    secondary = AppColors.TurquoiseDark,
    background = AppColors.Background,
    onBackground = AppColors.Ink,
    surface = AppColors.Surface,
    onSurface = AppColors.Ink,
    error = AppColors.Critical,
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}
