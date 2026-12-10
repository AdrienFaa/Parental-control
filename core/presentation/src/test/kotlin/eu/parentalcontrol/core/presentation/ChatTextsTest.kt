package eu.parentalcontrol.core.presentation

import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp
import kotlin.test.Test
import kotlin.test.assertEquals

class ChatTextsTest {
    @Test fun sentMessage() {
        assertEquals(
            "MisterCharles a identifié qu'un message que tu as envoyé sur WhatsApp est grave. " +
                "Est-ce que je le regarde, ou préfères-tu qu'on en parle d'abord ?",
            ChatTexts.parentRequest(alert("a", source = SourceApp.WHATSAPP, direction = Direction.OUTGOING)),
        )
    }

    @Test fun receivedAndUnknown() {
        assert(ChatTexts.parentRequest(alert("a", direction = Direction.INCOMING)).contains("que tu as reçu sur Instagram"))
        assert(ChatTexts.parentRequest(alert("a")).startsWith("MisterCharles a identifié qu'un message sur Instagram"))
    }

    @Test fun onlyTwoReplies() {
        assertEquals(2, ChildReply.entries.size)
        assertEquals("Tu peux le regarder", ChatTexts.replyButton(ChildReply.MAY_VIEW))
        assertEquals("Je préfère en parler d'abord.", ChatTexts.reply(ChildReply.PREFER_TALK))
    }

    @Test fun browserSearch() {
        assert(ChatTexts.parentRequest(alert("a", source = SourceApp.CHROME)).contains("une recherche que tu as faite sur internet"))
        assert(ChatTexts.parentRequest(alert("a", source = SourceApp.YOUTUBE)).contains("une recherche que tu as faite sur YouTube"))
    }
}
