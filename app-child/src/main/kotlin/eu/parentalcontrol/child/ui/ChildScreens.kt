package eu.parentalcontrol.child.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.child.data.ChildChat
import eu.parentalcontrol.child.data.ChildState
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.presentation.AlertTexts
import eu.parentalcontrol.core.presentation.Brand
import eu.parentalcontrol.core.presentation.ChatTexts
import eu.parentalcontrol.core.presentation.ChildHistoryEvent
import eu.parentalcontrol.core.presentation.HelpLines
import eu.parentalcontrol.core.presentation.RelativeTime
import eu.parentalcontrol.core.presentation.SettingsTexts
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.core.ui.AppScreen
import eu.parentalcontrol.core.ui.AppType
import eu.parentalcontrol.core.ui.BackLink
import eu.parentalcontrol.core.ui.BodyText
import eu.parentalcontrol.core.ui.CodeField
import eu.parentalcontrol.core.ui.Dot
import eu.parentalcontrol.core.ui.Eyebrow
import eu.parentalcontrol.core.ui.NavRow
import eu.parentalcontrol.core.ui.OutlinedBox
import eu.parentalcontrol.core.ui.PrimaryButton
import eu.parentalcontrol.core.ui.ScreenTitle
import eu.parentalcontrol.core.ui.SecondaryButton
import eu.parentalcontrol.core.ui.SectionHeader
import eu.parentalcontrol.core.ui.SmallText
import eu.parentalcontrol.core.ui.StatusPill
import eu.parentalcontrol.core.ui.StrokeIcons
import eu.parentalcontrol.core.ui.TextLink
import eu.parentalcontrol.core.ui.ThinDivider
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

// Appli Enfant : tutoiement, ton simple et rassurant. Numéros des maquettes entre parenthèses.

/** (C01) Associer ce téléphone à celui des parents. */
@Composable
fun PairScreen(pair: suspend (String) -> Boolean) {
    var code by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var scanInfo by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AppScreen(topPadding = 72.dp, actions = {
        PrimaryButton("Valider le code", enabled = code.length == 6, onClick = { scope.launch { error = !pair(code) } })
        // TODO(appairage) : lecture du QR code avec la caméra, branchée par le chantier « Serveur et appairage ».
        SecondaryButton("Scanner le QR code", { scanInfo = true })
    }) {
        Eyebrow("Dernière étape")
        ScreenTitle("Associe ce téléphone à celui de tes parents.", large = true)
        BodyText("Saisis le code à 6 chiffres affiché sur leur téléphone, ou scanne le QR code.")
        CodeField(code, { code = it; error = false }, label = "Code à 6 chiffres")
        if (error) SmallText("Ce code ne marche pas. Demande à tes parents d'en afficher un nouveau.")
        if (scanInfo) SmallText("Le scan arrive bientôt. Pour l'instant, saisis le code.")
    }
}

/** Vérification : les deux téléphones affichent les mêmes nombres. */
@Composable
fun VerifyScreen(fingerprint: String) {
    AppScreen(topPadding = 72.dp) {
        ScreenTitle("Vérifie avec tes parents")
        BodyText("Leur téléphone affiche les mêmes nombres. S'ils sont identiques, ils valident de leur côté.")
        OutlinedBox(accent = true) { Text(fingerprint, style = AppType.BigNumber, modifier = Modifier.padding(vertical = 8.dp)) }
        SmallText("En attente de leur confirmation…")
    }
}

/**
 * (C02 + C03) Ce que l'appli voit, et ce qu'elle ne voit pas.
 * [intro] : premier écran de l'appli, avant l'accord et avant l'association (accueil et explication réunis).
 * Avant l'association, les réglages sont ceux par défaut (tout coché) : l'enfant voit le maximum possible.
 */
@Composable
fun WhatItSeesScreen(state: ChildState, buttonLabel: String, onBack: (() -> Unit)?, intro: Boolean = false, onNext: () -> Unit) {
    val apps = SettingsTexts.messagingAppList(state.settings.apps)
    val topics = AlertCategory.entries.filter { it.fromText && it in state.settings.categories }.joinToString(", ") { AlertTexts.topicLabel(it).lowercase() }
    AppScreen(topPadding = if (intro) 72.dp else 32.dp, actions = { PrimaryButton(buttonLabel, onNext) }) {
        onBack?.let { BackLink(onClick = it) }
        if (intro) {
            Eyebrow("${Brand.NAME} Enfant")
            ScreenTitle("Tes parents veulent pouvoir t'aider si ça ne va pas.", large = true)
            BodyText("Voici ce que l'appli voit, et ce qu'elle ne voit pas. Tu choisis ensuite.", strong = true)
        } else {
            ScreenTitle("Ce que l'appli voit, et ce qu'elle ne voit pas")
        }
        SectionHeader("Elle lit")
        BodyText("Les textes des messages dans $apps, ceux que tu écris et ceux que tu reçois.", strong = true)
        SettingsTexts.searchAppList(state.settings.apps)?.let { searchApps ->
            BodyText("Dans $searchApps : ce que tu cherches et l'adresse des sites, une fois validés, même en navigation privée. Pas le contenu des pages ni des vidéos.", strong = true)
        }
        if (AlertCategory.UNMONITORED_BROWSER in state.settings.categories) {
            BodyText("La liste des navigateurs installés sur ton téléphone, pour prévenir tes parents si l'un d'eux n'est pas surveillé.", strong = true)
        }
        BodyText("Elle ne repère que les sujets graves, directement sur ton téléphone : $topics.")
        SectionHeader("Elle ne fait pas")
        BodyText("Elle ne regarde pas tes photos et ne garde pas tes messages ni tes recherches.", strong = true)
        BodyText("Elle ne bloque aucun site.", strong = true)
        BodyText("Elle ne montre pas le reste de tes conversations.", strong = true)
        SectionHeader("Tes parents reçoivent")
        BodyText("Une alerte : le sujet, l'appli et l'heure. Ils peuvent choisir de lire le message concerné. Tu le vois dans ton appli.", strong = true)
        if (intro) SmallText("Tes parents pourront retirer des applis ou des sujets de cette liste, jamais en ajouter d'autres.")
    }
}

/** (C04) Choix de l'enfant. */
@Composable
fun ConsentScreen(onBack: () -> Unit, onAccept: () -> Unit, onRefuse: () -> Unit) {
    var agree by rememberSaveable { mutableStateOf(false) }
    AppScreen(actions = {
        PrimaryButton("J'accepte", onAccept, enabled = agree)
        TextLink("Je refuse pour l'instant", onRefuse)
    }) {
        BackLink("Relire", onBack)
        ScreenTitle("C'est à toi de décider.")
        BodyText("Si tu refuses, rien n'est activé.")
        Row(
            Modifier
                .fillMaxWidth()
                .border(1.dp, if (agree) AppColors.Accent else AppColors.Line, RoundedCornerShape(16.dp))
                .toggleable(value = agree, role = Role.Checkbox, onValueChange = { agree = it })
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(24.dp).border(1.5.dp, if (agree) AppColors.Accent else AppColors.Ink, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) { if (agree) Image(StrokeIcons.Check, null, colorFilter = ColorFilter.tint(AppColors.Ink), modifier = Modifier.size(20.dp)) }
            Text("J'ai compris ce que l'appli voit et ce que mes parents reçoivent.", style = AppType.Row)
        }
    }
}

/** (C05) Refus. */
@Composable
fun RefusedScreen(onBackToChoice: () -> Unit) {
    AppScreen(topPadding = 72.dp, actions = { SecondaryButton("Revenir à mon choix", onBackToChoice) }) {
        ScreenTitle("Pas de souci, rien n'est activé.")
        BodyText("Tu peux revenir sur ton choix quand tu veux.", strong = true)
    }
}

/**
 * (C06) Les autorisations, toutes sur un seul écran, juste après l'accord et avant l'association
 * (retour d'un testeur, 13/12 : plus aucune demande ne doit arriver après le code des parents).
 * Notifications : une fenêtre d'Android. Accessibilité : aucune fenêtre possible, Android impose ses Réglages.
 */
@Composable
fun PermissionsScreen(notificationsGranted: Boolean, showRestrictedHelp: Boolean, onContinue: () -> Unit) {
    // Notifications pas encore accordées : le bouton ouvre d'abord la fenêtre d'Android, puis enchaîne sur l'Accessibilité.
    val label = if (notificationsGranted) "Ouvrir l'Accessibilité" else "Continuer"
    AppScreen(topPadding = 72.dp, actions = { PrimaryButton(label, onContinue) }) {
        Eyebrow("Encore 2 réglages")
        ScreenTitle("Deux autorisations, et c'est fini.")
        PermissionRow(
            number = 1,
            done = notificationsGranted,
            title = "Notifications",
            body = if (notificationsGranted) "Pour recevoir les messages de tes parents. C'est fait."
            else "Pour recevoir les messages de tes parents. Android te le demande dans une petite fenêtre.",
        )
        PermissionRow(
            number = 2,
            done = false,
            title = "Accessibilité",
            body = "Android l'ouvre dans ses Réglages, c'est obligatoire pour toutes les applis. Là-bas :\n" +
                "1. Touche « Protection des messages »\n2. Active l'interrupteur\n3. Touche « Autoriser »\n" +
                "Android affiche un avertissement : il est le même pour toutes les applis. ${Brand.NAME} ne lit le texte que dans " +
                "WhatsApp, Instagram, Snapchat, TikTok, la recherche de YouTube et la barre d'adresse de ton navigateur.",
        )
        SmallText("Ensuite, il ne restera que le code de tes parents. Si tu désactives ce réglage plus tard, tes parents en seront informés.")
        if (showRestrictedHelp) {
            SmallText(
                "Si « Protection des messages » est grisé : Paramètres › Applis › ${Brand.NAME} Enfant › menu ⋮ en haut à droite › " +
                    "« Autoriser les paramètres restreints », puis recommence.",
            )
        }
    }
}

@Composable
private fun PermissionRow(number: Int, done: Boolean, title: String, body: String) {
    ThinDivider()
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.size(24.dp).border(1.5.dp, if (done) AppColors.Accent else AppColors.Line, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Image(StrokeIcons.Check, null, colorFilter = ColorFilter.tint(AppColors.Ink), modifier = Modifier.size(18.dp))
            else Text("$number", style = AppType.Row)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = AppType.RowStrong)
            SmallText(body)
        }
    }
}

/** (C07) Accueil de l'enfant, protection active. */
@Composable
fun HomeScreen(state: ChildState, open: (ChildRoute) -> Unit) {
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    AppScreen(actions = { SecondaryButton("J'ai besoin de parler à quelqu'un", { open(ChildRoute.Help) }) }) {
        ScreenTitle(state.firstName ?: "Ton espace")
        OutlinedBox(accent = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Dot(AppColors.Accent)
                Text("Protection active", style = AppType.RowStrong)
            }
            SmallText("${SettingsTexts.appList(state.settings.apps)}. Tes messages ne sont pas gardés.")
        }
        SectionHeader("Ce que tes parents ont reçu")
        if (state.history.isEmpty()) {
            SmallText("Rien pour l'instant.")
        } else {
            Column { state.history.take(2).forEach { HistoryRow(it, now, zone) } }
            SmallText("Tu vois ici tout ce qui a été envoyé, rien de plus.")
        }
        Column {
            state.chat?.let { chat ->
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(ChildRoute.Chat) }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Un message de tes parents", style = AppType.Row, modifier = Modifier.weight(1f))
                        if (chat.reply == null) Dot(AppColors.Accent)
                        Text("  ›", style = AppType.Row)
                    }
                    ThinDivider()
                }
            }
            NavRow("Voir tout l'historique", { open(ChildRoute.History) })
            NavRow("Relire ce que l'appli voit", { open(ChildRoute.WhatItSees) })
        }
    }
}

@Composable
private fun HistoryRow(event: ChildHistoryEvent, now: Instant, zone: ZoneId) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(event.label, style = AppType.Row, modifier = Modifier.weight(1f))
            SmallText(RelativeTime.day(event.at, now, zone))
        }
        ThinDivider()
    }
}

/** (C11) Numéros d'aide, sans prévenir les parents. */
@Composable
fun HelpScreen(onBack: () -> Unit, onCall: (String) -> Unit) {
    AppScreen {
        BackLink(onClick = onBack)
        ScreenTitle("Tu peux en parler à quelqu'un.")
        BodyText("Ces numéros sont gratuits et confidentiels. Tes parents ne sont pas prévenus.", strong = true)
        Column {
            HelpLines.childDirectory.forEach { (number, label) ->
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onCall(number) }) {
                    Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(number, style = AppType.BigNumber)
                        SmallText(label)
                    }
                    ThinDivider()
                }
            }
        }
    }
}

/** (C08) Historique complet. */
@Composable
fun HistoryScreen(state: ChildState, onBack: () -> Unit) {
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    AppScreen {
        BackLink(onClick = onBack)
        ScreenTitle("Ce que tes parents ont reçu")
        BodyText("Le sujet, l'appli, le jour. Jamais tes messages, sauf si un parent choisit d'en lire un : tu le vois ici.")
        if (state.history.isEmpty()) SmallText("Rien pour l'instant.")
        Column { state.history.forEach { HistoryRow(it, now, zone) } }
    }
}

/** (C09) Réglage Accessibilité coupé. */
@Composable
fun ProtectionOffScreen(onReactivate: () -> Unit, onLater: () -> Unit) {
    AppScreen(topPadding = 72.dp, actions = {
        PrimaryButton("Réactiver", onReactivate)
        TextLink("Plus tard", onLater)
    }) {
        StatusPill("À régler", problem = true)
        ScreenTitle("La protection est coupée.")
        BodyText("Le réglage Accessibilité a été désactivé. Tes parents en sont informés.", strong = true)
    }
}

/** (C10) Fin de l'accompagnement. */
@Composable
fun EndScreen(onHelp: () -> Unit, onRestart: () -> Unit) {
    AppScreen(topPadding = 72.dp, actions = {
        SecondaryButton("Voir les numéros d'aide", onHelp)
        TextLink("Recommencer à zéro", onRestart)
    }) {
        ScreenTitle("Tes parents ont mis fin à l'accompagnement.")
        BodyText("${Brand.NAME} ne lit plus rien sur ce téléphone. Tu peux désinstaller l'appli ou la garder pour les numéros d'aide.", strong = true)
    }
}

/** (C12) Demande pré-écrite des parents, réponse par un choix. */
@Composable
fun ChatScreen(chat: ChildChat, onBack: () -> Unit, onAnswer: (ChildReply) -> Unit) {
    AppScreen {
        BackLink(onClick = onBack)
        ScreenTitle("Tes parents")
        Box(Modifier.fillMaxWidth(0.88f).border(1.dp, AppColors.Line, RoundedCornerShape(18.dp)).padding(14.dp)) {
            Text(chat.text, style = AppType.BodyLarge)
        }
        val reply = chat.reply
        if (reply == null) {
            SmallText("Choisis ta réponse. Tes parents la verront.")
            ChildReply.entries.forEach { r -> SecondaryButton(ChatTexts.replyButton(r), { onAnswer(r) }) }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(Modifier.border(1.dp, AppColors.Accent, RoundedCornerShape(18.dp)).padding(14.dp)) {
                    Text(ChatTexts.reply(reply), style = AppType.BodyLarge)
                }
            }
            SmallText("Envoyé")
        }
    }
}
