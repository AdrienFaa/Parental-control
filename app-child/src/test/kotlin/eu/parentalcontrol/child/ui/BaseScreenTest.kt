package eu.parentalcontrol.child.ui

import eu.parentalcontrol.child.data.ChildPairing
import eu.parentalcontrol.child.data.ChildState
import eu.parentalcontrol.child.data.Consent
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ordre de l'installation Enfant (13/12/2026) : explication, accord, autorisations, puis code des parents. */
class BaseScreenTest {
    private fun screen(
        consent: Consent = Consent.UNKNOWN,
        pairing: ChildPairing = ChildPairing.NotPaired,
        enabled: Boolean = false,
        everEnabled: Boolean = enabled,
        dismissedOff: Boolean = false,
        ended: Boolean = false,
    ) = baseScreen(ChildState(pairing = pairing, consent = consent, ended = ended), enabled, everEnabled, dismissedOff)

    @Test fun firstOpenExplainsBeforeAnything() = assertEquals(BaseScreen.WELCOME, screen())

    @Test fun permissionsComeRightAfterConsent() = assertEquals(BaseScreen.PERMISSIONS, screen(consent = Consent.GIVEN))

    @Test fun parentCodeComesLast() {
        assertEquals(BaseScreen.PAIR, screen(consent = Consent.GIVEN, enabled = true))
        assertEquals(BaseScreen.VERIFY, screen(consent = Consent.GIVEN, enabled = true, pairing = ChildPairing.Verifying("12 34")))
        assertEquals(BaseScreen.HOME, screen(consent = Consent.GIVEN, enabled = true, pairing = ChildPairing.Paired))
    }

    @Test fun noPermissionAskedAfterPairing() {
        // Réglage coupé après coup : écran « protection coupée », pas de retour au parcours d'installation.
        assertEquals(BaseScreen.OFF, screen(consent = Consent.GIVEN, pairing = ChildPairing.Paired, enabled = false, everEnabled = true))
        assertEquals(BaseScreen.HOME, screen(consent = Consent.GIVEN, pairing = ChildPairing.Paired, enabled = false, everEnabled = true, dismissedOff = true))
    }

    @Test fun refusalActivatesNothing() {
        assertEquals(BaseScreen.REFUSED, screen(consent = Consent.REFUSED))
        assertEquals(BaseScreen.REFUSED, screen(consent = Consent.REFUSED, pairing = ChildPairing.Paired))
    }

    @Test fun endedWinsOverEverything() = assertEquals(BaseScreen.END, screen(consent = Consent.GIVEN, pairing = ChildPairing.Paired, enabled = true, ended = true))

    @Test fun alreadyPairedPhoneFromOlderVersionStillAsksPermissionsFirst() {
        // Téléphone associé avec l'ancien ordre, accord donné mais Accessibilité jamais activée.
        assertEquals(BaseScreen.PERMISSIONS, screen(consent = Consent.GIVEN, pairing = ChildPairing.Paired))
    }
}
