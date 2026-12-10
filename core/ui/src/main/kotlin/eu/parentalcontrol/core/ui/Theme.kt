package eu.parentalcontrol.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Charte validée par Adrien le 10/12/2026 (planche d'identité) :
 * très épuré et aéré, pas d'aplats de couleur, lignes fines.
 * Base = gris + accent turquoise ; l'orange est RÉSERVÉ à ce qui est un problème (alerte « Grave »).
 */
object AppColors {
    /** Accent de la marque . Jamais pour du texte : lignes, points, interrupteurs. */
    val Accent = Color(0xFF11E5D5)
    val AccentPale = Color(0xFFE6FBF9)

    /** Encre : textes et bouton principal. */
    val Ink = Color(0xFF0B2A2A)
    val InkMuted = Color(0xFF4A5F5E)
    val Background = Color(0xFFFBFEFD)
    val Surface = Color(0xFFFFFFFF)

    /** Lignes fines entre les éléments. */
    val Line = Color(0xFFE3ECEA)
    val SectionLine = Color(0xFFC9D6D3)

    /** Gris de base : pastille « À surveiller ». */
    val Grey = Color(0xFFE8ECEB)
    val GreyDot = Color(0xFFB8C0BE)
    val Track = Color(0xFFEEF1F0)

    /** Orange : uniquement ce qui est un problème (« Grave », protection coupée). Texte encre dessus. */
    val Problem = Color(0xFFFEC000)
}

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Titres et boutons. */
val JakartaFamily = FontFamily(
    variable(R.font.plus_jakarta_sans, 300),
    variable(R.font.plus_jakarta_sans, 400),
    variable(R.font.plus_jakarta_sans, 500),
    variable(R.font.plus_jakarta_sans, 600),
)

/** Textes courants. */
val InterFamily = FontFamily(
    variable(R.font.inter, 400),
    variable(R.font.inter, 500),
)

object AppType {
    /** Grand titre des écrans d'accueil. */
    val Display = TextStyle(fontFamily = JakartaFamily, fontWeight = FontWeight.Light, fontSize = 38.sp, lineHeight = 43.sp, color = AppColors.Ink)
    val Title = TextStyle(fontFamily = JakartaFamily, fontWeight = FontWeight.Light, fontSize = 32.sp, lineHeight = 37.sp, color = AppColors.Ink)
    val Headline = TextStyle(fontFamily = JakartaFamily, fontWeight = FontWeight.Light, fontSize = 28.sp, lineHeight = 33.sp, color = AppColors.Ink)
    val Eyebrow = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.14.em, color = AppColors.Ink)
    val BodyLarge = TextStyle(fontFamily = InterFamily, fontSize = 17.sp, lineHeight = 24.sp, color = AppColors.Ink)
    val Body = TextStyle(fontFamily = InterFamily, fontSize = 16.sp, lineHeight = 23.sp, color = AppColors.InkMuted)
    val Row = TextStyle(fontFamily = InterFamily, fontSize = 17.sp, lineHeight = 23.sp, color = AppColors.Ink)
    val RowStrong = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 23.sp, color = AppColors.Ink)
    val Small = TextStyle(fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, color = AppColors.InkMuted)
    val Button = TextStyle(fontFamily = JakartaFamily, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp)
    val Section = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.12.em, color = AppColors.InkMuted)
    val BigNumber = TextStyle(fontFamily = JakartaFamily, fontWeight = FontWeight.Light, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = 0.08.em, color = AppColors.Ink)
}

private val LightColors = lightColorScheme(
    primary = AppColors.Ink,
    onPrimary = Color.White,
    secondary = AppColors.Accent,
    onSecondary = AppColors.Ink,
    background = AppColors.Background,
    onBackground = AppColors.Ink,
    surface = AppColors.Background,
    onSurface = AppColors.Ink,
    surfaceVariant = AppColors.Track,
    onSurfaceVariant = AppColors.InkMuted,
    outline = AppColors.Line,
    error = AppColors.Problem,
    onError = AppColors.Ink,
)

private val AppTypography = Typography(
    displaySmall = AppType.Display,
    headlineMedium = AppType.Title,
    headlineSmall = AppType.Headline,
    titleMedium = AppType.RowStrong,
    bodyLarge = AppType.BodyLarge,
    bodyMedium = AppType.Body,
    bodySmall = AppType.Small,
    labelLarge = AppType.Button,
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, typography = AppTypography, content = content)
}
