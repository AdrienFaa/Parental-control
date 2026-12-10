package eu.parentalcontrol.child

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.core.ui.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                ConsentScreen(
                    onEnableProtection = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                )
            }
        }
    }
}

/**
 * Écran d'information et de consentement de l'enfant.
 * Exigence produit et Play Store : expliquer clairement ce qui est analysé AVANT d'activer l'accessibilité.
 * TODO : demande de la permission SMS, état du service, appairage avec le téléphone parent.
 */
@Composable
private fun ConsentScreen(onEnableProtection: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Ce que fait cette appli", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Elle lit les messages de WhatsApp, Instagram, Snapchat, TikTok et tes SMS, " +
                    "directement sur ce téléphone, pour repérer un danger grave : harcèlement, menaces, " +
                    "idées suicidaires, contenu sexuel, drogues.",
            )
            Text(
                "Tes messages ne quittent pas ton téléphone et ne sont pas enregistrés. " +
                    "Si un danger est repéré, tes parents reçoivent seulement le type d'alerte, l'appli et l'heure. " +
                    "Ils peuvent demander à voir le message concerné, qui est effacé au bout de 30 jours.",
            )
            Button(onClick = onEnableProtection) {
                Text("Activer la protection")
            }
        }
    }
}
