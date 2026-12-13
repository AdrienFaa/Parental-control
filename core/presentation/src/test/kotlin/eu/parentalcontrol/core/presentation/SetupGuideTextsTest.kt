package eu.parentalcontrol.core.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SetupGuideTextsTest {
    private val all: List<String> = ChildPhone.entries.flatMap { c ->
        SetupGuideTexts.installSteps(c, "Matteo") + SetupGuideTexts.childSteps(c, "Matteo") +
            listOf(
                SetupGuideTexts.childStepsTitle(c, "Matteo"), SetupGuideTexts.childStepsIntro(c, "Matteo"),
                SetupGuideTexts.pairBody(c, "Matteo", showQr = false), SetupGuideTexts.followTitle(c, "Matteo"),
                SetupGuideTexts.phoneChoice(c, "Matteo"), SetupGuideTexts.phoneChoiceDescription(c),
            )
    } + listOf(
        SetupGuideTexts.installFallback("Matteo"), SetupGuideTexts.BATTERY_HELP, SetupGuideTexts.VERIFY_SAME_PHONE,
        SetupGuideTexts.followNote("Matteo", false, false), SetupGuideTexts.followNote("Matteo", true, false),
        SetupGuideTexts.followNote("Matteo", true, true),
    )

    @Test fun noScanWithoutQr() {
        ChildPhone.entries.forEach { assertFalse(SetupGuideTexts.pairBody(it, "Matteo", showQr = false).contains("scann")) }
        assertTrue(SetupGuideTexts.pairBody(ChildPhone.CHILD_PHONE, "Matteo", showQr = true).contains("scannez"))
    }

    @Test fun avoidsGuaranteeWords() {
        // Le libellé du réglage Android est cité tel quel ; ailleurs, pas de promesse de protection.
        all.map { it.replace(SetupGuideTexts.ACCESSIBILITY_ENTRY, "") }.forEach { text ->
            listOf("protège", "protection", "protéger", "sécurise").forEach { word -> assertFalse(text.lowercase().contains(word), text) }
        }
    }

    @Test fun neverWaf() = all.forEach { assertFalse(it.contains("WAF"), it) }

    @Test fun samePhoneSendsBackHere() {
        val steps = SetupGuideTexts.childSteps(ChildPhone.THIS_PHONE, "Matteo")
        assertEquals(4, steps.size)
        assertTrue(steps[3].startsWith("Revenir ici"))
        assertTrue(SetupGuideTexts.pairBody(ChildPhone.THIS_PHONE, "Matteo", false).contains("Revenez ensuite ici"))
    }

    @Test fun followStepsTickThemselves() {
        assertEquals(listOf(true, false, false), SetupGuideTexts.followSteps("Matteo", false, false).map { it.done })
        assertEquals(listOf(true, true, false), SetupGuideTexts.followSteps("Matteo", true, false).map { it.done })
        // Accessibilité activée : l'accord a forcément été donné, même si l'événement n'est pas encore arrivé.
        assertEquals(listOf(true, true, true), SetupGuideTexts.followSteps("Matteo", false, true).map { it.done })
    }

    @Test fun permissionsBeforeParentCode() {
        // Appli Enfant (13/12/2026) : accord et autorisations d'abord, le code des parents à la fin.
        ChildPhone.entries.forEach { c ->
            val steps = SetupGuideTexts.childSteps(c, "Matteo")
            val access = steps.indexOfFirst { it.contains("Accessibilité") }
            val code = steps.indexOfFirst { it.contains("code à 6 chiffres") }
            assertTrue(steps.indexOfFirst { it.contains("accord") } < access, steps.toString())
            assertTrue(access in 0 until code, steps.toString())
        }
    }

    @Test fun playStoreOnly() {
        // Version publiée : rien de propre à un fichier APK (Adrien, 11/12 : le guide de la version finale, pas de la bêta).
        all.forEach { t -> listOf(".apk", "Play Protect", "paramètres restreints", "Installer quand même").forEach { assertFalse(t.contains(it), t) } }
        assertTrue(SetupGuideTexts.CHILD_STORE_URL.endsWith("id=eu.parentalcontrol.child"))
        assertTrue(SetupGuideTexts.installSteps(ChildPhone.THIS_PHONE, "Matteo")[0].contains(SetupGuideTexts.OPEN_STORE))
    }
}
