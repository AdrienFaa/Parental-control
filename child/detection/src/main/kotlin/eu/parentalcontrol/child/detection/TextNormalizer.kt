package eu.parentalcontrol.child.detection

import java.text.Normalizer

/** Met un texte sous une forme comparable : minuscules, sans accents ni ponctuation. */
object TextNormalizer {
    private val diacritics = Regex("\\p{Mn}+")
    private val nonAlphanumeric = Regex("[^a-z0-9]+")

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return decomposed
            .replace(diacritics, "")
            .replace(nonAlphanumeric, " ")
            .trim()
    }
}
