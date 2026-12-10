package eu.parentalcontrol.child.detection

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

/** Construit un petit tokenizer.bin en mémoire, au même format que ml/tokenizer_export.py. */
internal object TestTokenizers {
    const val PAD = 0
    const val EOS = 1
    const val BOS = 2
    const val UNK = 3
    const val MASK = 4

    // Symboles initiaux (un caractère chacun).
    const val META = 10 // ▁
    const val A = 11
    const val B = 12
    const val C = 13
    const val E_ACUTE = 14 // é

    // Résultats de fusion.
    const val AB = 20
    const val META_AB = 21
    const val ABC = 22
    const val META_ABC = 23

    /** Octets connus : 0xF0 seulement (début d'un émoji) ; les autres donnent <unk>. */
    const val BYTE_F0 = 30

    fun tiny(): BpeTokenizer {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(0x5043544B)
            out.writeInt(1)
            out.writeInt(BOS); out.writeInt(EOS); out.writeInt(PAD); out.writeInt(UNK)
            val added = listOf("<pad>" to PAD, "<eos>" to EOS, "<bos>" to BOS, "<unk>" to UNK, "<mask>" to MASK)
            out.writeInt(added.size)
            added.forEach { (content, id) -> out.writeUTF(content); out.writeInt(id) }
            val chars = listOf('▁' to META, 'a' to A, 'b' to B, 'c' to C, 'é' to E_ACUTE)
            out.writeInt(chars.size)
            chars.forEach { (ch, id) -> out.writeInt(ch.code); out.writeInt(id) }
            repeat(256) { b -> out.writeInt(if (b == 0xF0) BYTE_F0 else -1) }
            // Rang = ordre : (a,b) d'abord, puis (▁,ab), (ab,c), (▁,abc).
            val merges = listOf(
                Triple(A, B, AB),
                Triple(META, AB, META_AB),
                Triple(AB, C, ABC),
                Triple(META, ABC, META_ABC),
            )
            out.writeInt(merges.size)
            merges.forEach { (l, r, res) -> out.writeInt(l); out.writeInt(r); out.writeInt(res) }
        }
        return BpeTokenizer.load(ByteArrayInputStream(buffer.toByteArray()))
    }
}
