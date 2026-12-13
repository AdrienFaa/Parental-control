package eu.parentalcontrol.child.detection

import eu.parentalcontrol.core.model.AlertCategory.SEXUAL_GROOMING
import eu.parentalcontrol.core.model.Severity

/**
 * Analyse une recherche ou un site ouvert dans un navigateur.
 *
 * - Pornographie : liste de termes (français et anglais) et de sites, car les recherches sont courtes,
 *   souvent en anglais ou réduites au nom d'un site, et le détecteur IA (comparé à des phrases de messages
 *   en français) les reconnaît mal. Gravité « Grave » (CRITICAL) : Adrien a gardé ce suivi quand il a
 *   retiré le niveau « À surveiller » (13/12/2026).
 * - Autres sujets (suicide, drogues, violence…) : la recherche passe par le même [messageClassifier]
 *   que les messages (« comment se suicider »). Le nom du site n'y passe jamais : trop de faux positifs.
 */
class WebSearchClassifier(
    private val messageClassifier: TextClassifier,
    adultTerms: List<String> = ADULT_TERMS,
    private val adultHosts: Set<String> = ADULT_HOST_LABELS,
) {
    private val adultPhrases = adultTerms.map { " ${TextNormalizer.normalize(it)} " }.toSet()

    fun classify(search: WebSearch): List<Detection> {
        val detections = mutableListOf<Detection>()
        if (search.host != null && isAdultHost(search.host)) {
            detections += Detection(SEXUAL_GROOMING, Severity.CRITICAL, "web:adult_site")
        }
        search.query?.let { query ->
            if (isAdultQuery(query)) detections += Detection(SEXUAL_GROOMING, Severity.CRITICAL, "web:adult_search")
            detections += messageClassifier.classify(query)
        }
        return detections
    }

    internal fun isAdultQuery(query: String): Boolean {
        val padded = " ${TextNormalizer.normalize(query)} "
        return adultPhrases.any { padded.contains(it) } ||
            padded.split(' ').any { word -> ADULT_WORD_PARTS.any { word.contains(it) } && word !in SAFE_WORDS }
    }

    internal fun isAdultHost(host: String): Boolean {
        val labels = host.lowercase().split('.')
        if (labels.last() in ADULT_TLDS) return true
        // On ignore le suffixe (.com, .fr) : « sex.com » -> « sex ».
        return labels.dropLast(1).any { label ->
            label in adultHosts || (ADULT_WORD_PARTS.any { label.contains(it) } && label !in SAFE_WORDS)
        }
    }

    companion object {
        /** Morceaux de mots qui signent presque toujours la pornographie (« pornhub », « freeporn », « xxxvideos »). */
        private val ADULT_WORD_PARTS = listOf("porn", "xxx", "hentai")

        /** Mots qui contiennent ces morceaux sans rapport (Pornic, ville de Loire-Atlantique). */
        private val SAFE_WORDS = setOf("pornic", "pornichet")

        private val ADULT_TLDS = setOf("xxx", "porn", "sex", "adult", "sexy")

        /** Termes de recherche (comparés mot à mot, sans accents). Volontairement sans « sexe » seul (éducation sexuelle). */
        val ADULT_TERMS: List<String> = listOf(
            // Anglais
            "porno", "pron", "p0rn", "nsfw", "nudes", "naked", "nudity", "sex video", "sex videos", "sex tape",
            "sextape", "free sex", "sex cam", "sexcam", "hot sex", "milf", "blowjob", "handjob", "anal sex", "gangbang",
            "threesome", "bdsm", "boobs", "tits", "pussy", "dick pic", "cumshot", "creampie", "deepthroat", "onlyfans",
            "only fans", "fansly", "rule34", "rule 34", "camgirl", "cam girl", "lesbian sex", "teen sex", "erotic", "escort girl",
            // Français
            "film x", "films x", "video x", "videos x", "porno gratuit", "video sexe", "videos sexe", "film sexe",
            "sexe gratuit", "sexe amateur", "webcam sexe", "fille nue", "filles nues", "femme nue", "femmes nues",
            "photo nue", "photos nues", "seins nus", "fellation", "sodomie", "partouze", "salope", "salopes",
            "baise", "jacquie et michel", "jacquie michel", "branlette", "gros seins",
            // Sites cherchés par leur nom
            "xvideos", "xvideo", "xnxx", "xhamster", "youporn", "redtube", "brazzers", "chaturbate", "stripchat",
            "spankbang", "eporner", "beeg", "bongacams", "livejasmin", "cam4", "motherless", "tnaflix",
        )

        /** Noms de sites pornographiques connus (partie avant .com, .fr…). Ceux contenant « porn » ou « xxx » sont déjà couverts. */
        val ADULT_HOST_LABELS: Set<String> = setOf(
            "xvideos", "xvideos2", "xnxx", "xhamster", "xhamster2", "redtube", "brazzers", "chaturbate", "stripchat",
            "spankbang", "eporner", "beeg", "bongacams", "livejasmin", "cam4", "motherless", "tnaflix", "youjizz",
            "onlyfans", "fansly", "jacquieetmicheltv", "jacquieetmichel", "sex", "rule34", "nhentai", "camsoda",
            "myfreecams", "fapello", "erome", "hqporner", "txxx", "tube8", "drtuber", "sunporno", "slutload",
        )
    }
}
