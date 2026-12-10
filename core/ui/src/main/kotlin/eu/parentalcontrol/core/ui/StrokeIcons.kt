package eu.parentalcontrol.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Icônes au trait (charte : pas d'icônes pleines). Dessinées ici pour éviter une dépendance. */
object StrokeIcons {
    private fun icon(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    /** Cloche : onglet Alertes. */
    val Bell: ImageVector = icon("bell") {
        moveTo(6f, 16f); lineTo(6f, 11f)
        curveTo(6f, 7.7f, 8.7f, 5f, 12f, 5f)
        curveTo(15.3f, 5f, 18f, 7.7f, 18f, 11f)
        lineTo(18f, 16f); lineTo(19.5f, 17.5f); lineTo(4.5f, 17.5f); close()
        moveTo(10f, 20f); curveTo(10.5f, 21f, 13.5f, 21f, 14f, 20f)
        moveTo(12f, 3f); lineTo(12f, 5f)
    }

    /** Curseurs : onglet Réglages. */
    val Sliders: ImageVector = icon("sliders") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(20f, 12f)
        moveTo(4f, 17f); lineTo(20f, 17f)
        moveTo(9f, 5f); lineTo(9f, 9f)
        moveTo(15f, 10f); lineTo(15f, 14f)
        moveTo(7f, 15f); lineTo(7f, 19f)
    }

    /** Coche (case d'accord de l'enfant). */
    val Check: ImageVector = icon("check") {
        moveTo(6f, 12.5f); lineTo(10f, 16.5f); lineTo(18f, 8f)
    }
}
