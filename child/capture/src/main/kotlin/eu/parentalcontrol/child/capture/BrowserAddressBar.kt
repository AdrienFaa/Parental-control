package eu.parentalcontrol.child.capture

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Lit la barre d'adresse d'un navigateur (ou le champ de recherche de YouTube), une fois la recherche ou l'adresse validée.
 *
 * - Pendant la frappe, la barre a le focus : on ne lit rien (pas d'alerte à chaque lettre).
 * - Après validation, elle perd le focus et affiche l'adresse de la page (ou, dans Chrome, les termes
 *   de la recherche Google). C'est ce texte qui est transmis. Navigation privée comprise : Android ne
 *   cache pas la barre d'adresse aux services d'accessibilité.
 * - Le contenu des pages n'est jamais lu.
 *
 * Identifiants relevés sur les versions de fin 2026 ; à vérifier sur téléphone à chaque mise à jour
 * majeure des navigateurs (Firefox et Opera en particulier). Si aucun ne correspond, un repli cherche
 * un champ dont l'identifiant évoque la barre d'adresse.
 */
internal object BrowserAddressBar {

    private val KNOWN_IDS: Map<String, List<String>> = mapOf(
        "com.android.chrome" to listOf("url_bar"),
        "com.brave.browser" to listOf("url_bar"),
        "com.microsoft.emmx" to listOf("url_bar"),
        "com.sec.android.app.sbrowser" to listOf("location_bar_edit_text"),
        "org.mozilla.firefox" to listOf("mozac_browser_toolbar_url_view", "url_bar_title", "ADDRESSBAR_URL_BOX"),
        "com.opera.browser" to listOf("url_field"),
        // YouTube : champ de recherche (la recherche validée reste affichée en haut des résultats).
        "com.google.android.youtube" to listOf("search_edit_text", "search_query"),
    )

    /** Morceaux d'identifiant qui désignent une barre d'adresse, pour le repli. */
    private val FALLBACK_ID_HINTS = listOf("url", "location_bar", "address", "omnibox", "search_edit", "search_query")

    fun submittedText(root: AccessibilityNodeInfo, packageName: String): String? {
        val node = find(root, packageName) ?: return null
        if (node.isPassword) return null // jamais un mot de passe, même si le repli s'est trompé de champ
        if (node.isFocused) return null // saisie en cours
        if (node.isShowingHintText) return null // barre vide : « Rechercher ou saisir une URL »
        return node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun find(root: AccessibilityNodeInfo, packageName: String): AccessibilityNodeInfo? {
        KNOWN_IDS[packageName].orEmpty().forEach { id ->
            root.findAccessibilityNodeInfosByViewId("$packageName:id/$id").firstOrNull()?.let { return it }
        }
        // Repli : parcours limité aux premiers niveaux (la barre est en haut de l'arbre, les pages plus bas).
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>().apply { add(root to 0) }
        while (stack.isNotEmpty()) {
            val (node, depth) = stack.removeLast()
            val id = node.viewIdResourceName?.substringAfter(":id/")?.lowercase()
            if (id != null && node.text != null && !node.isPassword && FALLBACK_ID_HINTS.any { id.contains(it) }) return node
            if (node.className?.toString() == "android.webkit.WebView") continue // jamais dans la page
            if (depth < MAX_FALLBACK_DEPTH) for (i in 0 until node.childCount) node.getChild(i)?.let { stack.add(it to depth + 1) }
        }
        return null
    }

    private const val MAX_FALLBACK_DEPTH = 12
}
