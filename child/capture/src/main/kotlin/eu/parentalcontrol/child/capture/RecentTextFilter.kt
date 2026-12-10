package eu.parentalcontrol.child.capture

import eu.parentalcontrol.core.model.SourceApp

/**
 * L'accessibilité renvoie le même écran plusieurs fois par seconde, et une conversation qu'on fait défiler
 * réaffiche les mêmes messages. Ce filtre écarte les textes déjà vus récemment, pour ne jamais réanalyser
 * un message (économie de batterie). Il ne garde que des empreintes (nombres), jamais le texte lui-même.
 *
 * L'empreinte combine l'appli, la longueur et deux hachages du texte : deux messages différents ne se
 * confondent quasiment jamais (un message écarté à tort ne serait pas analysé).
 */
internal class RecentTextFilter(private val capacity: Int = DEFAULT_CAPACITY) {
    private val seen = object : LinkedHashMap<Long, Unit>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Unit>?) = size > capacity
    }

    /** Vrai la première fois qu'un texte est vu pour cette appli (parmi les [capacity] derniers). */
    @Synchronized
    fun isNew(source: SourceApp, text: String): Boolean = seen.put(fingerprint(source, text), Unit) == null

    private fun fingerprint(source: SourceApp, text: String): Long {
        // Second hachage (FNV-1a 32 bits) pour compléter String.hashCode sur 64 bits.
        var fnv = -0x7ee3623b // 2166136261
        for (c in text) {
            fnv = (fnv xor c.code) * 16777619
        }
        val salt = source.ordinal * 31 + text.length
        return (text.hashCode().toLong() shl 32) or ((fnv xor salt).toLong() and 0xFFFFFFFFL)
    }

    companion object {
        const val DEFAULT_CAPACITY = 2_000
    }
}
