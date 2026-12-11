package eu.parentalcontrol.parent.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import eu.parentalcontrol.parent.ui.motion.DropWave
import eu.parentalcontrol.parent.ui.motion.Droplets
import eu.parentalcontrol.parent.ui.motion.LocalReducedMotion
import eu.parentalcontrol.parent.ui.motion.Motion
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.MonitoringSettings
import eu.parentalcontrol.core.model.NotificationMode
import eu.parentalcontrol.core.model.Sensitivity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.presentation.AlertTexts
import eu.parentalcontrol.core.presentation.Brand
import eu.parentalcontrol.core.presentation.SettingsTexts
import eu.parentalcontrol.core.ui.InfoRow
import eu.parentalcontrol.core.ui.ToggleRow
import eu.parentalcontrol.parent.data.FamilyChild
import eu.parentalcontrol.parent.ui.motion.entrance
import eu.parentalcontrol.core.presentation.ChildPhone
import eu.parentalcontrol.core.presentation.SetupGuideTexts
import eu.parentalcontrol.core.presentation.SetupStep
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.core.ui.AppScreen
import eu.parentalcontrol.core.ui.AppType
import eu.parentalcontrol.core.ui.BackLink
import eu.parentalcontrol.core.ui.BodyText
import eu.parentalcontrol.core.ui.Eyebrow
import eu.parentalcontrol.core.ui.OutlinedBox
import eu.parentalcontrol.core.ui.PrimaryButton
import eu.parentalcontrol.core.ui.RadioOption
import eu.parentalcontrol.core.ui.ScreenTitle
import eu.parentalcontrol.core.ui.SecondaryButton
import eu.parentalcontrol.core.ui.SmallText
import eu.parentalcontrol.core.ui.StrokeIcons
import eu.parentalcontrol.core.ui.TextLink
import eu.parentalcontrol.core.ui.ThinDivider
import eu.parentalcontrol.parent.ui.motion.SweepSectionHeader
import eu.parentalcontrol.parent.ui.motion.pressScale
import eu.parentalcontrol.parent.ui.motion.staggered

// Guide d'installation (G01 à G03) : entre « Qui accompagnez-vous ? » (P03) et l'association (P04), puis après.
// Même charte que les autres écrans : lignes fines, turquoise jamais pour du texte, aucune couleur « problème ».

/** G01 Installer l'appli Enfant depuis le Play Store : QR de la fiche à viser avec l'appareil photo de l'enfant. */
@Composable
fun InstallChildScreen(
    name: String,
    phone: ChildPhone,
    onPhone: (ChildPhone) -> Unit,
    onBack: () -> Unit,
    onOpenStore: () -> Unit,
    onShareLink: () -> Unit,
    onNext: () -> Unit,
) {
    AppScreen(actions = {
        if (phone == ChildPhone.THIS_PHONE) SecondaryButton(SetupGuideTexts.OPEN_STORE, onOpenStore)
        PrimaryButton("L'appli Enfant est installée", onNext, modifier = Modifier.pressScale())
    }) {
        BackLink(onClick = onBack)
        Eyebrow("Installation")
        ScreenTitle("Installer l'appli Enfant")
        SweepSectionHeader("Où l'installer ?", delayMs = 100)
        Column {
            ChildPhone.entries.forEachIndexed { i, c ->
                Box(Modifier.staggered(i, 150)) {
                    RadioOption(SetupGuideTexts.phoneChoice(c, name), SetupGuideTexts.phoneChoiceDescription(c), c == phone) { onPhone(c) }
                }
            }
        }
        SweepSectionHeader("Comment", delayMs = 300)
        NumberedSteps(SetupGuideTexts.installSteps(phone, name), startMs = 350)
        if (phone == ChildPhone.CHILD_PHONE) {
            Column(Modifier.fillMaxWidth().entrance(500), horizontalAlignment = Alignment.CenterHorizontally) {
                QrCode(SetupGuideTexts.CHILD_STORE_URL)
            }
            SmallText(SetupGuideTexts.installFallback(name))
            TextLink(SetupGuideTexts.SHARE_LINK, onShareLink)
        }
    }
}

/** G02 Ce que l'enfant va faire, et un conseil sur la batterie. */
@Composable
fun ChildStepsScreen(name: String, phone: ChildPhone, onBack: () -> Unit, onShowCode: () -> Unit) {
    AppScreen(actions = { PrimaryButton("Afficher le code", onShowCode, modifier = Modifier.pressScale()) }) {
        BackLink(onClick = onBack)
        Eyebrow("Installation")
        ScreenTitle(SetupGuideTexts.childStepsTitle(phone, name))
        BodyText(SetupGuideTexts.childStepsIntro(phone, name))
        NumberedSteps(SetupGuideTexts.childSteps(phone, name), startMs = 150)
        Box(Modifier.staggered(5, 150)) {
            OutlinedBox {
                Text(SetupGuideTexts.BATTERY_TITLE, style = AppType.RowStrong)
                SmallText(SetupGuideTexts.BATTERY_HELP)
            }
        }
    }
}

/** G03 Suivi en direct : les étapes se cochent quand le téléphone de l'enfant les signale. */
@Composable
fun FollowSetupScreen(
    name: String,
    phone: ChildPhone,
    consentGiven: Boolean,
    enabled: Boolean,
    onOpenChildApp: (() -> Unit)?,
    onNext: () -> Unit,
) {
    AppScreen(actions = {
        if (phone == ChildPhone.THIS_PHONE && !enabled && onOpenChildApp != null) SecondaryButton(SetupGuideTexts.OPEN_CHILD_APP, onOpenChildApp)
        PrimaryButton(if (enabled) "Régler les alertes" else "Régler les alertes en attendant", onNext, modifier = Modifier.pressScale())
    }) {
        Eyebrow("Installation")
        ScreenTitle(SetupGuideTexts.followTitle(phone, name))
        Column {
            SetupGuideTexts.followSteps(name, consentGiven, enabled).forEachIndexed { i, s ->
                Box(Modifier.staggered(i, 150)) { CheckRow(s) }
            }
        }
        BodyText(SetupGuideTexts.followNote(name, consentGiven, enabled))
    }
}

/** Étapes numérotées : chiffre dans un rond au trait fin, texte à droite. */
@Composable
fun NumberedSteps(steps: List<String>, startMs: Int = 100) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        steps.forEachIndexed { i, t ->
            Row(Modifier.staggered(i, startMs).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(28.dp).border(1.dp, AppColors.Accent, CircleShape), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", style = AppType.Small, textAlign = TextAlign.Center)
                }
                BodyText(t, modifier = Modifier.weight(1f).padding(top = 3.dp))
            }
        }
    }
}

/** Ligne du suivi : rond vide tant que l'étape attend, rond turquoise coché une fois faite. */
@Composable
private fun CheckRow(step: SetupStep) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            // Quand l'étape se fait, le rond passe au turquoise et la coche apparaît avec un léger rebond.
            val reduced = LocalReducedMotion.current
            val ring by animateColorAsState(if (step.done) AppColors.Accent else AppColors.Line, if (reduced) snap() else tween(Motion.ENTER_MS), label = "ring")
            val tick by animateFloatAsState(
                if (step.done) 1f else 0f,
                if (reduced) snap() else spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow),
                label = "tick",
            )
            Box(Modifier.size(24.dp).border(1.5.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
                if (tick > 0.01f) {
                    Image(
                        StrokeIcons.Check, null, colorFilter = ColorFilter.tint(AppColors.Ink),
                        modifier = Modifier.size(16.dp).graphicsLayer { scaleX = tick; scaleY = tick; alpha = tick.coerceAtMost(1f) },
                    )
                }
            }
            Box(Modifier.width(14.dp))
            Text(step.label, style = if (step.done) AppType.RowStrong else AppType.Row, modifier = Modifier.weight(1f))
            if (!step.done) SmallText("En attente")
        }
        ThinDivider()
    }
}

/** Nombre d'étapes du guide de réglage (P18). « Lecture du message » (P18c) attend son réglage dans le modèle. */
const val SETTINGS_GUIDE_STEPS = 4

/**
 * P18 Guide de réglage à la première association : les mêmes réglages que dans Réglages, un par écran,
 * avec la valeur recommandée déjà choisie. [step] va de 1 à [SETTINGS_GUIDE_STEPS].
 */
@Composable
fun SettingsGuideScreen(
    step: Int,
    child: FamilyChild,
    onChange: (MonitoringSettings) -> Unit,
    onBack: () -> Unit,
    onRecommended: () -> Unit,
    onNext: () -> Unit,
) {
    val s = child.settings
    val name = child.profile.firstName
    AppScreen(actions = {
        PrimaryButton("Continuer", onNext, modifier = Modifier.pressScale())
        if (step == 1) SecondaryButton("Garder les réglages recommandés", onRecommended)
    }) {
        BackLink(onClick = onBack)
        Eyebrow("Étape $step sur $SETTINGS_GUIDE_STEPS")
        when (step) {
            1 -> {
                ScreenTitle("Quels sujets surveiller ?")
                BodyText("Tous sont activés : c'est le réglage recommandé. Vous pouvez en désactiver.")
                Column {
                    AlertCategory.entries.forEachIndexed { i, c ->
                        Box(Modifier.staggered(i, 100)) {
                            ToggleRow(AlertTexts.topicLabel(c), AlertTexts.topicDescription(c), c in s.categories) { on -> onChange(s.withCategory(c, on)) }
                        }
                    }
                }
            }
            2 -> {
                ScreenTitle("Applis et navigateurs à suivre")
                BodyText("Tout est activé : c'est le réglage recommandé. Désactivez ce que vous ne voulez pas suivre.")
                Column {
                    SourceApp.monitored.forEachIndexed { i, a ->
                        Box(Modifier.staggered(i, 100)) {
                            ToggleRow(a.labelFr, SettingsTexts.appDescription(a), a in s.apps) { on -> onChange(s.withApp(a, on)) }
                        }
                    }
                }
            }
            3 -> {
                ScreenTitle("Quand êtes-vous prévenu ?")
                BodyText("Choisissez à partir de quelle gravité. Recommandé : graves et à surveiller.")
                RadioOption("Graves et à surveiller", "Vous êtes prévenu pour tous les sujets activés.", s.sensitivity == Sensitivity.CRITICAL_AND_WATCH) {
                    onChange(s.copy(sensitivity = Sensitivity.CRITICAL_AND_WATCH))
                }
                RadioOption("Graves seulement", "Moins d'alertes : seulement les situations les plus graves.", s.sensitivity == Sensitivity.CRITICAL_ONLY) {
                    onChange(s.copy(sensitivity = Sensitivity.CRITICAL_ONLY))
                }
            }
            else -> {
                ScreenTitle("Comment recevoir les alertes ?")
                BodyText("Les alertes graves sont toujours immédiates. Recommandé : immédiate, sans bruit la nuit.")
                RadioOption("Immédiate", "Une notification dès qu'une alerte à surveiller est repérée.", s.notificationMode == NotificationMode.IMMEDIATE) {
                    onChange(s.copy(notificationMode = NotificationMode.IMMEDIATE))
                }
                RadioOption("Résumé à 20 h", "Les alertes à surveiller sont regroupées chaque soir.", s.notificationMode == NotificationMode.EVENING_DIGEST) {
                    onChange(s.copy(notificationMode = NotificationMode.EVENING_DIGEST))
                }
                ToggleRow("Pas de bruit la nuit", "De 22 h à 7 h, sauf alerte grave", s.quietNights) { onChange(s.copy(quietNights = it)) }
            }
        }
        if (step == 1) SmallText("$name voit la liste des sujets et des applis suivis dans son appli. Vous pourrez tout modifier dans Réglages.")
    }
}

/** P18e Tout est prêt : résumé des réglages, puis la liste des alertes. */
@Composable
fun SetupDoneScreen(child: FamilyChild, dropsFrozenAtMs: Long? = null, onDone: () -> Unit) {
    val s = child.settings
    val name = child.profile.firstName
    Box(Modifier.fillMaxSize().background(AppColors.Background)) {
    // Gouttes de la liste vide (560 dp), nées derrière le titre.
    Droplets(DropWave.Empty, diameter = 560.dp, modifier = Modifier.fillMaxSize(), centerX = 0.3f, centerY = 110.dp, frozenAtMs = dropsFrozenAtMs)
    AppScreen(topPadding = 72.dp, background = Color.Transparent, actions = { PrimaryButton("Voir les alertes", onDone, modifier = Modifier.entrance(500).pressScale()) }) {
        Box(Modifier.entrance(0)) { ScreenTitle("Tout est prêt", large = true) }
        BodyText(
            if (child.protection.active) "${Brand.NAME} est en place sur le téléphone de $name. Vous pourrez tout modifier dans Réglages."
            else "Vous recevrez les alertes dès que $name aura activé ${Brand.NAME} dans Accessibilité. Vous pourrez tout modifier dans Réglages.",
            modifier = Modifier.entrance(100),
        )
        Column {
            Box(Modifier.staggered(0, 200)) { InfoRow("Sujets surveillés", SettingsTexts.topics(s)) }
            Box(Modifier.staggered(1, 200)) { InfoRow("Applis surveillées", SettingsTexts.apps(s)) }
            Box(Modifier.staggered(2, 200)) { InfoRow("Sensibilité", SettingsTexts.sensitivity(s)) }
            Box(Modifier.staggered(3, 200)) { InfoRow("Notifications", SettingsTexts.notifications(s)) }
        }
    }
    }
}
