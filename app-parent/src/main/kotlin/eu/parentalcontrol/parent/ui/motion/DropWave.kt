package eu.parentalcontrol.parent.ui.motion

/**
 * Calcul pur des « gouttes » (effet signature de la V2, validé par Adrien le 11/12/2026) :
 * un disque plein naît au centre en turquoise, grandit et pâlit en 8 nuances jusqu'au presque blanc, puis s'efface.
 * Sans Android ni Compose, pour être testé simplement.
 */
object DropWave {
    /** Nuances successives (position dans la vie de la goutte, couleur RGB). Turquoise #11E5D5 au départ. */
    val Shades: List<Pair<Float, Int>> = listOf(
        0.00f to 0x11E5D5,
        0.14f to 0x2FE8DA,
        0.28f to 0x55ECE1,
        0.42f to 0x7FF0E7,
        0.56f to 0xA6F4EE,
        0.70f to 0xC9F8F4,
        0.82f to 0xE6FBF9,
        1.00f to 0xF6FEFD,
    )

    /** La goutte reste opaque jusqu'ici, puis s'efface. */
    const val FADE_START = 0.82f

    /** Une goutte à un instant donné. [scale] de 0 à 1 (fraction du diamètre maximal), [argb] couleur avec opacité. */
    data class Frame(val scale: Float, val argb: Int)

    /** Rythmes validés : accueil, écran « Rien à lire », point « non lu ». */
    data class Rhythm(val durationMs: Long, val delaysMs: List<Long>, val repeat: Int = Int.MAX_VALUE) {
        /** Fin de la dernière goutte (Long.MAX_VALUE si l'effet tourne en continu). */
        val endMs: Long get() = if (repeat == Int.MAX_VALUE) Long.MAX_VALUE else delaysMs.max() + repeat * durationMs
    }

    val Welcome = Rhythm(10_800, listOf(0, 3_600, 7_200))
    val Empty = Rhythm(8_400, listOf(0, 2_800, 5_600))
    val UnreadDot = Rhythm(4_800, listOf(500, 2_900), repeat = 3)

    /**
     * Gouttes visibles à [timeMs] depuis l'ouverture de l'écran (null pour une goutte pas encore née ou terminée).
     * [ease] transforme l'avancement linéaire en extension (courbe Motion.Drop côté Compose).
     */
    fun frames(rhythm: Rhythm, timeMs: Long, ease: (Float) -> Float = { it }): List<Frame?> =
        rhythm.delaysMs.map { delay ->
            val elapsed = timeMs - delay
            if (elapsed < 0) return@map null
            val cycle = elapsed / rhythm.durationMs
            if (cycle >= rhythm.repeat) return@map null
            val p = (elapsed % rhythm.durationMs).toFloat() / rhythm.durationMs
            Frame(ease(p).coerceIn(0f, 1f), argbAt(p))
        }

    /** Couleur de la goutte à l'avancement [p] (0..1) : interpolation entre les nuances, puis effacement. */
    fun argbAt(p: Float): Int {
        val x = p.coerceIn(0f, 1f)
        val i = Shades.indexOfLast { it.first <= x }.coerceAtMost(Shades.lastIndex - 1)
        val (p0, c0) = Shades[i]
        val (p1, c1) = Shades[i + 1]
        val t = ((x - p0) / (p1 - p0)).coerceIn(0f, 1f)
        val rgb = lerpRgb(c0, c1, t)
        val alpha = if (x <= FADE_START) 1f else 1f - (x - FADE_START) / (1f - FADE_START)
        return ((alpha * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or rgb
    }

    private fun lerpRgb(a: Int, b: Int, t: Float): Int {
        fun ch(c: Int, shift: Int) = (c shr shift) and 0xFF
        fun mix(shift: Int) = (ch(a, shift) + (ch(b, shift) - ch(a, shift)) * t + 0.5f).toInt().coerceIn(0, 255)
        return (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }
}
