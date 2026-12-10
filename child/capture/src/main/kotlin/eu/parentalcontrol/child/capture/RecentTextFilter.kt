package eu.parentalcontrol.child.capture

/**
 * L'accessibilité renvoie le même écran plusieurs fois par seconde.
 * Ce filtre écarte les textes déjà vus récemment ; il ne garde que des empreintes (hashCode),
 * jamais le texte lui-même.
 */
internal class RecentTextFilter(private val capacity: Int = 500) {
    private val seen = object : LinkedHashMap<Int, Unit>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Unit>?) = size > capacity
    }

    @Synchronized
    fun isNew(text: String): Boolean = seen.put(text.hashCode(), Unit) == null
}
