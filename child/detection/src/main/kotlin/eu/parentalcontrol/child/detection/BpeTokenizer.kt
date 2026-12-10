package eu.parentalcontrol.child.detection

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Tokeniseur BPE du modèle IA (famille Gemma, utilisée par mmBERT), réimplémenté en Kotlin pur
 * pour ne dépendre d'aucune bibliothèque native.
 *
 * Il lit le format binaire produit par `ml/tokenizer_export.py` et reproduit exactement
 * le tokeniseur Hugging Face d'origine (vérifié par `BpeTokenizerGoldenTest`) :
 * 1. découpe sur les jetons ajoutés (`<bos>`, `<mask>`…), reconnus dans le texte brut ;
 * 2. espaces remplacés par `▁`, `▁` ajouté en tête de chaque segment, découpe avant chaque `▁` ;
 * 3. BPE par rang de fusion, avec repli sur les octets UTF-8 pour les caractères inconnus ;
 * 4. `<bos>` + jetons + `<eos>`, tronqué à [maxLength].
 *
 * Ne journalise jamais le texte reçu.
 */
class BpeTokenizer private constructor(
    val bosId: Int,
    val eosId: Int,
    val padId: Int,
    val unkId: Int,
    private val addedTokens: List<Pair<String, Int>>,
    private val charIds: Map<Int, Int>,
    private val byteIds: IntArray,
    private val merges: MergeTable,
) {

    fun encode(text: String, maxLength: Int = DEFAULT_MAX_LENGTH): IntArray {
        require(maxLength >= 2) { "maxLength doit laisser la place à <bos> et <eos>" }
        val ids = ArrayList<Int>(text.length / 3 + 2)
        ids += bosId
        for (segment in splitOnAddedTokens(text)) {
            if (segment.addedId != null) {
                ids += segment.addedId
            } else {
                encodeSegment(segment.text, ids)
            }
            if (ids.size >= maxLength) break
        }
        val body = if (ids.size > maxLength - 1) ids.subList(0, maxLength - 1) else ids
        return IntArray(body.size + 1) { if (it < body.size) body[it] else eosId }
    }

    private class Segment(val text: String, val addedId: Int?)

    /** Jetons ajoutés, cherchés du plus long au plus court à chaque position (comme Hugging Face). */
    private fun splitOnAddedTokens(text: String): List<Segment> {
        val segments = ArrayList<Segment>()
        var start = 0
        var i = 0
        while (i < text.length) {
            val match = addedTokens.firstOrNull { (content, _) -> text.startsWith(content, i) }
            if (match == null) {
                i++
                continue
            }
            if (i > start) segments += Segment(text.substring(start, i), null)
            segments += Segment(match.first, match.second)
            i += match.first.length
            start = i
        }
        if (start < text.length) segments += Segment(text.substring(start), null)
        return segments
    }

    private fun encodeSegment(segment: String, out: MutableList<Int>) {
        var normalized = segment.replace(' ', META)
        if (!normalized.startsWith(META)) normalized = META + normalized
        // Découpe avant chaque ▁ (le ▁ reste en tête du mot).
        var wordStart = 0
        for (i in 1..normalized.length) {
            if (i == normalized.length || normalized[i] == META) {
                encodeWord(normalized, wordStart, i, out)
                wordStart = i
            }
        }
    }

    private fun encodeWord(text: String, from: Int, to: Int, out: MutableList<Int>) {
        val symbols = ArrayList<Int>(to - from)
        var i = from
        while (i < to) {
            val cp = text.codePointAt(i)
            val id = charIds[cp]
            if (id != null) {
                symbols += id
            } else {
                for (b in String(Character.toChars(cp)).toByteArray(Charsets.UTF_8)) {
                    val byteId = byteIds[b.toInt() and 0xFF]
                    symbols += if (byteId >= 0) byteId else unkId
                }
            }
            i += Character.charCount(cp)
        }
        // Fusionne à chaque tour la paire de plus petit rang (la plus à gauche en cas d'égalité).
        while (symbols.size > 1) {
            var bestRank = Int.MAX_VALUE
            var bestPos = -1
            for (p in 0 until symbols.size - 1) {
                val rank = merges.rank(symbols[p], symbols[p + 1])
                if (rank in 0 until bestRank) {
                    bestRank = rank
                    bestPos = p
                }
            }
            if (bestPos < 0) break
            symbols[bestPos] = merges.result(bestRank)
            symbols.removeAt(bestPos + 1)
        }
        out += symbols
    }

    /** Table de fusions à adressage ouvert sur des tableaux primitifs (≈ 14 Mo pour 500 000 fusions). */
    internal class MergeTable(count: Int) {
        private val capacity = Integer.highestOneBit(maxOf(count, 1) * 2 - 1) shl 1
        private val keys = LongArray(capacity) { EMPTY }
        private val ranks = IntArray(capacity)
        private val results = IntArray(count)

        fun put(left: Int, right: Int, rank: Int, result: Int) {
            val key = key(left, right)
            var slot = slot(key)
            while (keys[slot] != EMPTY && keys[slot] != key) slot = (slot + 1) and (capacity - 1)
            if (keys[slot] == EMPTY) {
                keys[slot] = key
                ranks[slot] = rank
            } // Fusion déjà connue : on garde le premier rang, comme Hugging Face.
            results[rank] = result
        }

        fun rank(left: Int, right: Int): Int {
            val key = key(left, right)
            var slot = slot(key)
            while (true) {
                val k = keys[slot]
                if (k == EMPTY) return -1
                if (k == key) return ranks[slot]
                slot = (slot + 1) and (capacity - 1)
            }
        }

        fun result(rank: Int): Int = results[rank]

        private fun key(left: Int, right: Int) = (left.toLong() shl 32) or (right.toLong() and 0xFFFFFFFFL)

        private fun slot(key: Long): Int {
            var h = key * -0x61c8864680b583ebL
            h = h xor (h ushr 29)
            return (h.toInt()) and (capacity - 1)
        }

        private companion object {
            const val EMPTY = Long.MIN_VALUE
        }
    }

    companion object {
        const val DEFAULT_MAX_LENGTH = 128
        private const val META = '▁'
        private const val MAGIC = 0x5043544B // "PCTK"

        /** Charge le fichier `tokenizer.bin` produit par `ml/tokenizer_export.py`. */
        fun load(input: InputStream): BpeTokenizer {
            val data = DataInputStream(BufferedInputStream(input, 1 shl 16))
            if (data.readInt() != MAGIC) throw IOException("tokenizer.bin invalide (signature)")
            val version = data.readInt()
            if (version != 1) throw IOException("tokenizer.bin : version $version non prise en charge")
            val bos = data.readInt()
            val eos = data.readInt()
            val pad = data.readInt()
            val unk = data.readInt()
            val added = List(data.readInt()) { data.readUTF() to data.readInt() }
                .sortedByDescending { it.first.length }
            val nChars = data.readInt()
            val chars = HashMap<Int, Int>(nChars * 2)
            repeat(nChars) { chars[data.readInt()] = data.readInt() }
            val bytes = IntArray(256) { data.readInt() }
            val nMerges = data.readInt()
            val merges = MergeTable(nMerges)
            for (rank in 0 until nMerges) merges.put(data.readInt(), data.readInt(), rank, data.readInt())
            return BpeTokenizer(bos, eos, pad, unk, added, chars, bytes, merges)
        }
    }
}
