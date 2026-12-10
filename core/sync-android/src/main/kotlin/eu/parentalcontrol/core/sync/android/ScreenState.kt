package eu.parentalcontrol.core.sync.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Écran allumé ou éteint, suivi par les diffusions système SCREEN_ON / SCREEN_OFF (aucune permission).
 * Sert à mettre en veille la synchro quand personne n'utilise le téléphone.
 */
object ScreenState {
    private val _on = MutableStateFlow(true)
    val on: StateFlow<Boolean> = _on

    @Volatile private var started = false

    fun start(context: Context): StateFlow<Boolean> {
        if (started) return on
        synchronized(this) {
            if (started) return on
            val app = context.applicationContext
            _on.value = app.getSystemService(PowerManager::class.java)?.isInteractive != false
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    when (intent.action) {
                        Intent.ACTION_SCREEN_ON -> _on.value = true
                        Intent.ACTION_SCREEN_OFF -> _on.value = false
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            ContextCompat.registerReceiver(app, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            started = true
        }
        return on
    }
}
