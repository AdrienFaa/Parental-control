package eu.parentalcontrol.core.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LoginTextsTest {
    @Test fun eachFailureHasItsOwnMessage() {
        assertTrue(LoginTexts.codeRequestError(0).startsWith("Connexion au serveur impossible"))
        assertTrue(LoginTexts.codeRequestError(400).contains("adresse e-mail"))
        assertTrue(LoginTexts.codeRequestError(429).contains("une minute"))
    }

    @Test fun emailFailureIsTheDefault() {
        val sendFailed = "L'e-mail n'a pas pu être envoyé. Réessayez dans un instant."
        assertEquals(sendFailed, LoginTexts.codeRequestError(502))
        assertEquals(sendFailed, LoginTexts.codeRequestError(500))
    }

    @Test fun unexpectedErrorNamesTheType() {
        assertTrue(LoginTexts.unexpectedError("SSLHandshakeException").contains("SSLHandshakeException"))
        assertTrue(LoginTexts.unexpectedError("").contains("inconnue"))
    }
}
