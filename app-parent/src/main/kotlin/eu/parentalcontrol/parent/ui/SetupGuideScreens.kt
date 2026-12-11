package eu.parentalcontrol.parent.ui

import androidx.compose.foundation.Image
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
import eu.parentalcontrol.core.ui.ThinDivider
import eu.parentalcontrol.parent.ui.motion.SweepSectionHeader
import eu.parentalcontrol.parent.ui.motion.pressScale
import eu.parentalcontrol.parent.ui.motion.staggered

// Guide d'installation (G01 à G03) : entre « Qui accompagnez-vous ? » (P03) et l'association (P04), puis après.
// Même charte que les autres écrans : lignes fines, turquoise jamais pour du texte, aucune couleur « problème ».

/** G01 Installer l'appli Enfant : où, puis comment (version de test : fichier envoyé à la main). */
@Composable
fun InstallChildScreen(name: String, phone: ChildPhone, onPhone: (ChildPhone) -> Unit, onBack: () -> Unit, onNext: () -> Unit) {
    AppScreen(actions = { PrimaryButton("L'appli Enfant est installée", onNext, modifier = Modifier.pressScale()) }) {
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
    }
}

/** G02 Ce que l'enfant va faire, avec l'astuce du réglage grisé (applis installées hors du Play Store). */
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
                Text(SetupGuideTexts.RESTRICTED_TITLE, style = AppType.RowStrong)
                SmallText(SetupGuideTexts.RESTRICTED_HELP)
            }
        }
        Box(Modifier.staggered(6, 150)) {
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
        if (!enabled) {
            OutlinedBox {
                Text(SetupGuideTexts.RESTRICTED_TITLE, style = AppType.RowStrong)
                SmallText(SetupGuideTexts.RESTRICTED_HELP)
            }
        }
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
            Box(
                Modifier.size(24.dp).border(1.5.dp, if (step.done) AppColors.Accent else AppColors.Line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (step.done) Image(StrokeIcons.Check, null, colorFilter = ColorFilter.tint(AppColors.Ink), modifier = Modifier.size(16.dp))
            }
            Box(Modifier.width(14.dp))
            Text(step.label, style = if (step.done) AppType.RowStrong else AppType.Row, modifier = Modifier.weight(1f))
            if (!step.done) SmallText("En attente")
        }
        ThinDivider()
    }
}
