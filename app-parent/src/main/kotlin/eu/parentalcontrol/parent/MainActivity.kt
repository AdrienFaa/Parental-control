package eu.parentalcontrol.parent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.core.ui.AppTheme
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                AlertListScreen(alerts = DemoAlerts.all)
            }
        }
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.FRENCH).withZone(ZoneId.systemDefault())

/**
 * Liste des alertes : type, gravité, appli, heure. Aucun texte de message par défaut.
 * TODO : profil de l'enfant, notifications, appairage, vraie source de données.
 */
@Composable
private fun AlertListScreen(alerts: List<Alert>) {
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text("Alertes", style = MaterialTheme.typography.headlineSmall)
            Text("Données de démonstration", style = MaterialTheme.typography.labelSmall)
            LazyColumn(
                modifier = Modifier.padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(alerts, key = { it.id }) { AlertCard(it) }
            }
        }
    }
}

@Composable
private fun AlertCard(alert: Alert) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(alert.category.labelFr, style = MaterialTheme.typography.titleMedium)
            Text(
                "Gravité : ${alert.severity.labelFr}",
                color = if (alert.severity == Severity.CRITICAL) AppColors.Critical else MaterialTheme.colorScheme.onSurface,
            )
            Text("${alert.source.labelFr} · ${timeFormat.format(alert.detectedAt)}")
            // TODO : demande chiffrée de bout en bout du message déclencheur à l'appareil de l'enfant.
            OutlinedButton(onClick = {}, enabled = false) {
                Text(if (alert.evidenceAvailable) "Voir le message (bientôt)" else "Message expiré")
            }
        }
    }
}
