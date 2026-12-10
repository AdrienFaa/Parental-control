package eu.parentalcontrol.child.detection

import java.net.URI
import java.net.URLDecoder

/**
 * Ce que l'enfant a cherché ou ouvert dans un navigateur : la recherche validée et/ou le site.
 * Jamais le contenu des pages.
 *
 * RÈGLE DE VIE PRIVÉE : comme CapturedText, cet objet vit en mémoire le temps de l'analyse ;
 * toString() ne montre pas la recherche.
 */
class WebSearch(
    /** Termes de la recherche, décodés (« videos de chats »), ou null si l'adresse n'en contient pas. */
    val query: String?,
    /** Site sans « www. » (« fr.wikipedia.org »), ou null pour une recherche affichée telle quelle. */
    val host: String?,
) {
    init {
        require(query != null || host != null)
    }

    /** Texte gardé comme message déclencheur, si une alerte part (« Voir le message » côté parent). */
    fun evidence(): String = when {
        query != null && host != null -> "Recherche : $query ($host)"
        query != null -> "Recherche : $query"
        else -> "Site : $host"
    }

    override fun toString(): String = "WebSearch(hasQuery=${query != null}, hasHost=${host != null})"
}

/**
 * Transforme le texte de la barre d'adresse d'un navigateur, une fois la saisie validée, en [WebSearch].
 *
 * La barre affiche selon le navigateur l'adresse complète (« https://www.google.com/search?q=… »),
 * une adresse raccourcie (« google.com/search?q=… », « lemonde.fr ») ou directement les termes cherchés
 * (Chrome affiche la recherche Google à la place de l'adresse).
 */
object WebSearchExtractor {

    /** Paramètres d'adresse qui portent une recherche chez les moteurs et sites courants. */
    private val QUERY_PARAMS = listOf("q", "query", "search_query", "search", "p", "text", "wd", "k", "keywords", "term")

    /** Pages internes des navigateurs : rien à analyser. */
    private val INTERNAL_SCHEMES = setOf("about", "chrome", "chrome-native", "edge", "brave", "opera", "file", "content", "data", "javascript", "intent", "view-source", "internet")

    private val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")
    private val HOST_LIKE = Regex("^[a-z0-9.-]+\\.[a-z]{2,}(:\\d+)?([/?#].*)?$", RegexOption.IGNORE_CASE)

    fun extract(urlBarText: String): WebSearch? {
        val text = urlBarText.trim()
        if (text.isEmpty()) return null
        val scheme = SCHEME.find(text)?.groupValues?.get(1)?.lowercase()
        if (scheme != null && scheme in INTERNAL_SCHEMES) return null
        val looksLikeUrl = scheme == "http" || scheme == "https" || (!text.contains(' ') && HOST_LIKE.matches(text))
        if (!looksLikeUrl) return WebSearch(query = text, host = null)
        return parseUrl(if (scheme == null) "https://$text" else text)
    }

    private fun parseUrl(url: String): WebSearch? {
        val uri = runCatching { URI(url.replace(" ", "%20")) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.")?.takeIf { it.isNotEmpty() } ?: return null
        val params = parseQuery(uri.rawQuery) + parseQuery(uri.rawFragment)
        val query = QUERY_PARAMS.firstNotNullOfOrNull { key -> params[key]?.trim()?.takeIf { it.isNotEmpty() } }
        return WebSearch(query = query, host = host)
    }

    private fun parseQuery(raw: String?): Map<String, String> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        for (pair in raw.split('&')) {
            val i = pair.indexOf('=')
            if (i <= 0) continue
            val key = decode(pair.substring(0, i))?.lowercase() ?: continue
            val value = decode(pair.substring(i + 1)) ?: continue
            result.putIfAbsent(key, value)
        }
        return result
    }

    private fun decode(s: String): String? = runCatching { URLDecoder.decode(s, Charsets.UTF_8) }.getOrNull()
}
