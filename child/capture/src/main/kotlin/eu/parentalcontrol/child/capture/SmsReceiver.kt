package eu.parentalcontrol.child.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import eu.parentalcontrol.core.model.CapturedText
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.SourceApp
import java.time.Instant

/**
 * SMS reçus. Les SMS envoyés ne passent pas par ce broadcast : à traiter plus tard
 * (ContentObserver sur le fournisseur SMS ou clavier personnalisé).
 *
 * Attention Play Store : la permission SMS est soumise à la politique « SMS et journal d'appels ».
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val sink = (context.applicationContext as? CaptureSinkProvider)?.captureSink ?: return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        // Un long SMS arrive en plusieurs morceaux : on les recolle.
        val text = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
        if (text.isBlank()) return
        sink.onTextCaptured(CapturedText(SourceApp.SMS, text, Instant.now(), Direction.INCOMING))
    }
}
