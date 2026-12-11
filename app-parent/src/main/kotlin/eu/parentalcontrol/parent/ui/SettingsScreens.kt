package eu.parentalcontrol.parent.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import eu.parentalcontrol.parent.ui.motion.SweepSectionHeader
import eu.parentalcontrol.parent.ui.motion.pressScale
import eu.parentalcontrol.parent.ui.motion.staggered
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Sensitivity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.presentation.AlertTexts
import eu.parentalcontrol.core.presentation.Brand
import eu.parentalcontrol.core.presentation.HelpLines
import eu.parentalcontrol.core.presentation.RelativeTime
import eu.parentalcontrol.core.presentation.SettingsTexts
import eu.parentalcontrol.core.presentation.dotTone
import eu.parentalcontrol.core.presentation.DotTone
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.core.ui.AppScreen
import eu.parentalcontrol.core.ui.AppType
import eu.parentalcontrol.core.ui.BackLink
import eu.parentalcontrol.core.ui.BodyText
import eu.parentalcontrol.core.ui.Dot
import eu.parentalcontrol.core.ui.InfoRow
import eu.parentalcontrol.core.ui.NavRow
import eu.parentalcontrol.core.ui.OutlinedBox
import eu.parentalcontrol.core.ui.PrimaryButton
import eu.parentalcontrol.core.ui.RadioOption
import eu.parentalcontrol.core.ui.ScreenTitle
import eu.parentalcontrol.core.ui.SecondaryButton
import eu.parentalcontrol.core.ui.SectionHeader
import eu.parentalcontrol.core.ui.SmallText
import eu.parentalcontrol.core.ui.TextLink
import eu.parentalcontrol.core.ui.ThinDivider
import eu.parentalcontrol.core.ui.ToggleRow
import eu.parentalcontrol.parent.data.FamilyChild
import eu.parentalcontrol.parent.data.ParentState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** P13 Réglages (propres à l'enfant sélectionné). */
@Composable
fun SettingsScreen(child: FamilyChild, onPickChild: () -> Unit, open: (Route) -> Unit) {
    val s = child.settings
    val name = child.profile.firstName
    AppScreen {
        ScreenTitle("Réglages")
        TextLink("Pour $name ﹀", onPickChild)
        SweepSectionHeader("Alertes", delayMs = 100)
        Column {
            Box(Modifier.staggered(0, 120)) { NavRow("Sujets surveillés", { open(Route.Topics) }, SettingsTexts.topics(s)) }
            Box(Modifier.staggered(1, 120)) { NavRow("Applis surveillées", { open(Route.Apps) }, SettingsTexts.apps(s)) }
            Box(Modifier.staggered(2, 120)) { NavRow("Sensibilité", { open(Route.Sensitivity) }, SettingsTexts.sensitivity(s)) }
            Box(Modifier.staggered(3, 120)) { NavRow("Notifications", { open(Route.Notifications) }, SettingsTexts.notifications(s)) }
        }
        SweepSectionHeader("Compte", delayMs = 300)
        Column {
            Box(Modifier.staggered(0, 350)) { NavRow("Ajouter un enfant", { open(Route.AddChild) }) }
            Box(Modifier.staggered(1, 350)) { NavRow(name, { open(Route.ChildCard) }, if (child.protection.active) "Protection active" else "Protection coupée") }
            Box(Modifier.staggered(2, 350)) { NavRow("Aide et numéros utiles", { open(Route.Help) }) }
        }
        SmallText("$name voit la liste des sujets et des applis surveillés dans son appli. Les réglages sont propres à chaque enfant. Les messages ne sont pas stockés.")
    }
}

/** P13a Sujets surveillés. */
@Composable
fun TopicsScreen(settings: MonitoringSettings, onBack: () -> Unit, onChange: (MonitoringSettings) -> Unit) {
    AppScreen {
        BackLink("Réglages", onBack)
        ScreenTitle("Sujets surveillés")
        BodyText("${Brand.NAME} ne cherche que ces sujets. Un sujet désactivé ne déclenche aucune alerte.")
        Column {
            AlertCategory.entries.forEachIndexed { i, c ->
                Box(Modifier.staggered(i, 100)) { ToggleRow(AlertTexts.topicLabel(c), AlertTexts.topicDescription(c), c in settings.categories) { on -> onChange(settings.withCategory(c, on)) } }
            }
        }
    }
}

/** P13b Applis surveillées (jamais au-delà de la liste déclarée au Play Store). */
@Composable
fun AppsScreen(settings: MonitoringSettings, onBack: () -> Unit, onChange: (MonitoringSettings) -> Unit) {
    AppScreen {
        BackLink("Réglages", onBack)
        ScreenTitle("Applis surveillées")
        BodyText("${Brand.NAME} lit le texte seulement dans les applis activées.")
        Column {
            SourceApp.monitored.forEachIndexed { i, a ->
                Box(Modifier.staggered(i, 100)) { ToggleRow(a.labelFr, SettingsTexts.appDescription(a), a in settings.apps) { on -> onChange(settings.withApp(a, on)) } }
            }
        }
    }
}

/** P13c Sensibilité. */
@Composable
fun SensitivityScreen(settings: MonitoringSettings, onBack: () -> Unit, onChange: (MonitoringSettings) -> Unit) {
    AppScreen {
        BackLink("Réglages", onBack)
        ScreenTitle("Sensibilité")
        BodyText("Choisissez à partir de quelle gravité vous êtes prévenu.")
        RadioOption("Graves et à surveiller", "Vous êtes prévenu pour tous les sujets activés.", settings.sensitivity == Sensitivity.CRITICAL_AND_WATCH) {
            onChange(settings.copy(sensitivity = Sensitivity.CRITICAL_AND_WATCH))
        }
        RadioOption("Graves seulement", "Moins d'alertes : seulement les situations les plus graves.", settings.sensitivity == Sensitivity.CRITICAL_ONLY) {
            onChange(settings.copy(sensitivity = Sensitivity.CRITICAL_ONLY))
        }
    }
}

/** P13d Notifications. */
@Composable
fun NotificationSettingsScreen(child: FamilyChild, onBack: () -> Unit, onChange: (MonitoringSettings) -> Unit, onTest: () -> Unit) {
    val s = child.settings
    AppScreen {
        BackLink("Réglages", onBack)
        ScreenTitle("Notifications")
        BodyText("Les alertes graves sont toujours immédiates.")
        RadioOption("Immédiate", "Une notification dès qu'une alerte à surveiller est repérée.", s.notificationMode == NotificationMode.IMMEDIATE) {
            onChange(s.copy(notificationMode = NotificationMode.IMMEDIATE))
        }
        RadioOption("Résumé à 20 h", "Les alertes à surveiller sont regroupées chaque soir.", s.notificationMode == NotificationMode.EVENING_DIGEST) {
            onChange(s.copy(notificationMode = NotificationMode.EVENING_DIGEST))
        }
        Column {
            ToggleRow("Pas de bruit la nuit", "De 22 h à 7 h, sauf alerte grave", s.quietNights) { onChange(s.copy(quietNights = it)) }
            ToggleRow("Réponses de ${child.profile.firstName}", "Une notification quand ${child.profile.firstName} répond à votre message", s.childReplyNotifications) {
                onChange(s.copy(childReplyNotifications = it))
            }
        }
        SmallText("Sur l'écran verrouillé, la notification n'indique que le nombre d'alertes et leur gravité. La nature des alertes s'affiche une fois le téléphone déverrouillé.")
        TextLink("Afficher un aperçu de la notification", onTest)
    }
}

/** P17 Vos enfants. */
@Composable
fun ChildrenScreen(state: ParentState, selectedId: String?, onBack: () -> Unit, onPick: (String) -> Unit, onAdd: () -> Unit) {
    AppScreen(actions = { SecondaryButton("Ajouter un enfant", onAdd) }) {
        BackLink(onClick = onBack)
        ScreenTitle("Vos enfants")
        Column {
            state.pairedChildren.forEachIndexed { i, c ->
                val unread = state.inbox.unread(c.profile.id, c.settings)
                Column(Modifier.staggered(i).fillMaxWidth().pressScale().clickable(role = Role.Button) { onPick(c.profile.id) }) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(c.profile.firstName, style = AppType.RowStrong)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallText(if (unread.isEmpty()) "Rien à lire" else "${unread.size} à lire")
                                unread.sortedByDescending { it.severity }.forEach {
                                    Dot(if (it.severity.dotTone() == DotTone.PROBLEM) AppColors.Problem else AppColors.GreyDot, 8.dp)
                                }
                            }
                        }
                        if (c.profile.id == selectedId) Text("✓", style = AppType.RowStrong)
                    }
                    ThinDivider()
                }
            }
        }
        SmallText("Chaque enfant a ses propres alertes et ses propres réglages.")
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)

/** P14 Fiche de l'enfant. */
@Composable
fun ChildCardScreen(child: FamilyChild, onBack: () -> Unit, onRemove: () -> Unit) {
    val name = child.profile.firstName
    val p = child.protection
    var confirm by remember { mutableStateOf(false) }
    AppScreen(actions = { SecondaryButton("Retirer $name", { confirm = true }) }) {
        BackLink("Réglages", onBack)
        ScreenTitle(name)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Dot(if (p.active) AppColors.Accent else AppColors.Problem)
            Text(if (p.active) "Protection active" else "Protection coupée", style = AppType.RowStrong)
        }
        Column {
            InfoRow("Âge", child.profile.ageRange.labelFr)
            InfoRow("Applis suivies", SettingsTexts.appList(child.settings.apps))
            p.lastSignal?.let { InfoRow("Dernier signal", RelativeTime.format(it, Instant.now(), ZoneId.systemDefault())) }
            p.consentAt?.let { InfoRow("Accord de $name", "donné le " + dayFormat.format(it.atZone(ZoneId.systemDefault()))) }
        }
        SmallText("Si vous retirez cet enfant, $name en est informé et ${Brand.NAME} s'arrête sur son téléphone.")
        if (confirm) {
            OutlinedBox(accent = true) {
                BodyText("Retirer $name ? Les alertes et les réglages de $name seront effacés de ce téléphone.", strong = true)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextLink("Retirer", onRemove)
                    TextLink("Annuler", { confirm = false })
                }
            }
        }
    }
}

/** P15 Aide et numéros utiles. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    AppScreen {
        BackLink("Réglages", onBack)
        ScreenTitle("Aide")
        SweepSectionHeader("Numéros utiles, gratuits", delayMs = 100)
        Column {
            HelpLines.parentDirectory.forEach { (label, number) -> InfoRow(label, number) }
        }
        SweepSectionHeader("Réactiver la protection", delayMs = 300)
        listOf(
            "Ouvrez ${Brand.NAME} Enfant sur le téléphone de votre enfant.",
            "Touchez « Réactiver ».",
            "Activez ${Brand.NAME} dans Accessibilité, puis revenez.",
        ).forEachIndexed { i, t ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}", style = AppType.RowStrong)
                BodyText(t)
            }
        }
    }
}
