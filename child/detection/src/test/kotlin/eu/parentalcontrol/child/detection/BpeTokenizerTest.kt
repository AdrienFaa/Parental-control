package eu.parentalcontrol.child.detection

import eu.parentalcontrol.child.detection.TestTokenizers.A
import eu.parentalcontrol.child.detection.TestTokenizers.AB
import eu.parentalcontrol.child.detection.TestTokenizers.B
import eu.parentalcontrol.child.detection.TestTokenizers.BOS
import eu.parentalcontrol.child.detection.TestTokenizers.BYTE_F0
import eu.parentalcontrol.child.detection.TestTokenizers.C
import eu.parentalcontrol.child.detection.TestTokenizers.EOS
import eu.parentalcontrol.child.detection.TestTokenizers.E_ACUTE
import eu.parentalcontrol.child.detection.TestTokenizers.MASK
import eu.parentalcontrol.child.detection.TestTokenizers.META
import eu.parentalcontrol.child.detection.TestTokenizers.META_AB
import eu.parentalcontrol.child.detection.TestTokenizers.META_ABC
import eu.parentalcontrol.child.detection.TestTokenizers.UNK
import java.io.ByteArrayInputStream
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BpeTokenizerTest {

    private val tokenizer = TestTokenizers.tiny()

    private fun encode(text: String, maxLength: Int = 128) = tokenizer.encode(text, maxLength).toList()

    @Test
    fun `texte vide donne seulement bos et eos`() {
        assertEquals(listOf(BOS, EOS), encode(""))
    }

    @Test
    fun `ajoute un marqueur de debut de mot et applique les fusions par rang`() {
        // "abc" -> ▁ a b c -> ▁ ab c -> ▁ab c (rang 1 avant rang 2) -> pas de fusion (▁ab, c)
        assertEquals(listOf(BOS, META_AB, C, EOS), encode("abc"))
    }

    @Test
    fun `les espaces coupent les mots et chaque mot garde son marqueur`() {
        assertEquals(listOf(BOS, META_AB, META_AB, EOS), encode("ab ab"))
    }

    @Test
    fun `espace initial sert de marqueur et espaces consecutifs donnent des marqueurs isoles`() {
        // Comme Hugging Face : pas de ▁ ajouté si le texte commence déjà par un espace.
        assertEquals(listOf(BOS, META_AB, EOS), encode(" ab"))
        assertEquals(listOf(BOS, META, META_AB, EOS), encode("  ab"))
    }

    @Test
    fun `caractere connu non fusionnable reste seul`() {
        assertEquals(listOf(BOS, META, E_ACUTE, A, EOS), encode("éa"))
        assertEquals(listOf(BOS, META, B, A, EOS), encode("ba"))
    }

    @Test
    fun `caractere inconnu passe par les octets puis unk`() {
        // 😀 = F0 9F 98 80 : seul F0 est connu dans ce petit vocabulaire.
        assertEquals(listOf(BOS, META, BYTE_F0, UNK, UNK, UNK, EOS), encode("😀"))
    }

    @Test
    fun `jetons ajoutes reconnus dans le texte brut`() {
        assertEquals(listOf(BOS, META_AB, MASK, META_AB, EOS), encode("ab<mask>ab"))
        assertEquals(listOf(BOS, MASK, EOS), encode("<mask>"))
    }

    @Test
    fun `troncature garde le debut et termine par eos`() {
        val ids = encode("ab ab ab ab ab", maxLength = 4)
        assertEquals(listOf(BOS, META_AB, META_AB, EOS), ids)
    }

    @Test
    fun `refuse un fichier qui n'est pas un tokeniseur`() {
        assertFailsWith<IOException> { BpeTokenizer.load(ByteArrayInputStream(ByteArray(16))) }
    }

    @Test
    fun `table de fusion supporte beaucoup d'entrees`() {
        val table = BpeTokenizer.MergeTable(100_000)
        for (i in 0 until 100_000) table.put(i, i + 1, i, i + 7)
        for (i in 0 until 100_000 step 997) {
            assertEquals(i, table.rank(i, i + 1))
            assertEquals(i + 7, table.result(i))
        }
        assertEquals(-1, table.rank(5, 5))
    }
}
