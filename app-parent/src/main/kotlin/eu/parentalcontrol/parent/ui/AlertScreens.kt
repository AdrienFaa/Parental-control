package eu.parentalcontrol.parent.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import eu.parentalcontrol.parent.ui.motion.ChipItem
import eu.parentalcontrol.parent.ui.motion.DigitRoll
import eu.parentalcontrol.parent.ui.motion.DropWave
import eu.parentalcontrol.parent.ui.motion.Droplets
import eu.parentalcontrol.parent.ui.motion.LocalReducedMotion
import eu.parentalcontrol.parent.ui.motion.SlidingChips
import eu.parentalcontrol.parent.ui.motion.UnreadDot
import eu.parentalcontrol.parent.ui.motion.entrance
import eu.parentalcontrol.parent.ui.motion.fold
import eu.parentalcontrol.parent.ui.motion.pressScale
import eu.parentalcontrol.parent.ui.motion.staggered
import eu.parentalcontrol.parent.ui.motion.sweepTopLine
import eu.parentalcontrol.parent.ui.motion.unblur
import eu.parentalcontrol.parent.ui.motion.unfold
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.presentation.AlertBundle
import eu.parentalcontrol.core.presentation.AlertFilter
import eu.parentalcontrol.core.presentation.AlertTexts
import eu.parentalcontrol.core.presentation.Brand
import eu.parentalcontrol.core.presentation.ChatTexts
import eu.parentalcontrol.core.presentation.RelativeTime
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.core.ui.AppScreen
import eu.parentalcontrol.core.ui.AppType
import eu.parentalcontrol.core.ui.BackLink
import eu.parentalcontrol.core.ui.BodyText
import eu.parentalcontrol.core.ui.ChoiceChip
import eu.parentalcontrol.core.ui.Dot
import eu.parentalcontrol.core.ui.OutlinedBox
import eu.parentalcontrol.core.ui.PrimaryButton
import eu.parentalcontrol.core.ui.ScreenTitle
import eu.parentalcontrol.core.ui.SecondaryButton
import eu.parentalcontrol.core.ui.SmallText
import eu.parentalcontrol.core.ui.StatusPill
import eu.parentalcontrol.core.ui.TextLink
import eu.parentalcontrol.core.ui.ThinDivider
import eu.parentalcontrol.parent.data.FamilyChild
import eu.parentalcontrol.parent.data.ParentState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private val zone get() = ZoneId.systemDefault()

@Composable
fun SeverityPill(severity: Severity) = StatusPill(severity.labelFr, problem = severity >= Severity.CRITICAL)

/** P06 Liste des alertes d'un enfant (P07 si vide). */
@Composable
fun AlertListScreen(
    state: ParentState,
    child: FamilyChild,
    filter: AlertFilter,
    onFilter: (AlertFilter) -> Unit,
    onPickChild: () -> Unit,
    onOpen: (Alert) -> Unit,
    onOpenProtection: () -> Unit,
    notificationsOff: Boolean = false,
    onEnableNotifications: () -> Unit = {},
    dropsFrozenAtMs: Long? = null,
    onOpenBundle: (AlertBundle) -> Unit = {},
) {
    val now = Instant.now()
    // Paquets (13/12) : les alertes d'un même sujet en 30 min ne font qu'une ligne.
    val visible = state.inbox.visibleBundles(child.profile.id, child.settings, filter)
    val unread = state.inbox.unreadBundles(child.profile.id, child.settings).size
    AppScreen {
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClick = onPickChild)
                .semantics { contentDescription = "Changer d'enfant, ${child.profile.firstName} sélectionné" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(child.profile.firstName, style = AppType.Title)
            Text("  ﹀", style = AppType.Row)
        }
        SlidingChips(
            listOf(
                ChipItem("Toutes", filter == AlertFilter.ALL) { onFilter(AlertFilter.ALL) },
                ChipItem("À lire ($unread)", filter == AlertFilter.UNREAD) { onFilter(AlertFilter.UNREAD) },
            ),
        )
        Column {
            // Sans l'autorisation Android, le parent ne reçoit aucune alerte : on le dit tant que ce n'est pas réglé.
            if (notificationsOff) {
                AlertRow(
                    index = 0,
                    unread = true,
                    title = "Notifications désactivées",
                    meta = "Vous ne serez pas prévenu des alertes",
                    pill = { StatusPill("À régler", problem = true) },
                    onClick = onEnableNotifications,
                )
            }
            if (!child.protection.active && child.pairing is eu.parentalcontrol.parent.data.PairingState.Paired) {
                AlertRow(
                    index = 1,
                    unread = true,
                    title = "Protection désactivée",
                    meta = "Android · " + (child.protection.changedAt?.let { RelativeTime.format(it, now, zone) } ?: ""),
                    pill = { StatusPill("À régler", problem = true) },
                    onClick = onOpenProtection,
                )
            }
            visible.forEachIndexed { i, bundle ->
                val alert = bundle.representative
                val when_ = RelativeTime.format(bundle.latest.detectedAt, now, zone)
                AlertRow(
                    index = i + 2,
                    drops = filter == AlertFilter.ALL,
                    dropsFrozenAtMs = dropsFrozenAtMs,
                    unread = !state.inbox.isSeen(bundle),
                    title = AlertTexts.title(alert.category, alert.source),
                    meta = if (bundle.size == 1) "${alert.source.labelFr} · $when_"
                    else "${AlertTexts.count(bundle.size)} · ${bundle.sources.joinToString(", ") { it.labelFr }} · $when_",
                    pill = { SeverityPill(bundle.severity) },
                    onClick = { if (bundle.size == 1) onOpen(alert) else onOpenBundle(bundle) },
                )
            }
        }
        if (visible.isEmpty() && child.protection.active) {
            // V2 : des gouttes au-dessus du message, sauf si Android demande de supprimer les animations.
            // Pas de gouttes sur le filtre « À lire » (choix d'Adrien du 11/12).
            if (!LocalReducedMotion.current && filter == AlertFilter.ALL) {
                Box(Modifier.fillMaxWidth().height(300.dp)) {
                    Droplets(DropWave.Empty, diameter = 560.dp, modifier = Modifier.matchParentSize(), frozenAtMs = dropsFrozenAtMs)
                }
            }
            BodyText(
                if (filter == AlertFilter.UNREAD) "Rien à lire. Tout est vu." else "Aucune alerte pour l'instant. ${Brand.NAME} veille.",
                modifier = Modifier.entrance(200),
            )
        }
    }
}

@Composable
private fun AlertRow(
    index: Int,
    unread: Boolean,
    title: String,
    meta: String,
    pill: @Composable () -> Unit,
    onClick: () -> Unit,
    drops: Boolean = true,
    dropsFrozenAtMs: Long? = null,
) {
    // V2 : les lignes arrivent en cascade ; le point « non lu » émet de petites gouttes.
    Column(Modifier.staggered(index).fillMaxWidth().pressScale().clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            UnreadDot(unread, modifier = Modifier.padding(top = 7.dp), drops = drops, frozenAtMs = dropsFrozenAtMs)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = if (unread) AppType.RowStrong else AppType.Row)
                SmallText(meta)
                pill()
            }
            Text("›", style = AppType.Row)
        }
        ThinDivider()
    }
}

/**
 * P08b Paquet d'alertes (13/12/2026) : plusieurs alertes du même sujet en 30 minutes, réunies en une seule.
 * Chaque message s'ouvre à part (P08) : le parent choisit lequel lire, et l'enfant est informé de chaque lecture.
 */
@Composable
fun AlertBundleScreen(
    bundle: AlertBundle,
    child: FamilyChild,
    isSeen: (String) -> Boolean,
    onBack: () -> Unit,
    onOpen: (Alert) -> Unit,
    onMarkAllSeen: () -> Unit,
) {
    val name = child.profile.firstName
    val now = Instant.now()
    val alert = bundle.representative
    val allSeen = bundle.alerts.all { isSeen(it.id) }
    AppScreen(actions = {
        if (allSeen) SecondaryButton("Retour aux alertes", onBack) else SecondaryButton("Tout marquer comme vu", onMarkAllSeen)
    }) {
        BackLink("Alertes", onBack)
        Box(Modifier.entrance(100)) { SeverityPill(bundle.severity) }
        Text(AlertTexts.headline(alert, name), style = AppType.Headline, modifier = Modifier.entrance(160))
        SmallText(
            "${AlertTexts.bundleContents(bundle)} · ${bundle.sources.joinToString(", ") { it.labelFr }} · " +
                RelativeTime.format(bundle.latest.detectedAt, now, zone),
            modifier = Modifier.entrance(220),
        )
        BodyText(AlertTexts.summary(alert, name), modifier = Modifier.entrance(280), strong = true)
        AlertTexts.helpLine(alert.category)?.let {
            OutlinedBox(Modifier.entrance(340).sweepTopLine(500)) {
                SmallText(it.label)
                DigitRoll(it.number, AppType.BigNumber)
                SmallText(it.note)
            }
        }
        if (alert.category.fromText) {
            SmallText("Ouvrez chaque message pour le lire, si vous le souhaitez. $name verra dans son appli chaque message que vous consultez.", modifier = Modifier.entrance(400))
        }
        Column {
            // Du plus ancien au plus récent : l'ordre dans lequel les messages sont arrivés.
            bundle.alerts.reversed().forEachIndexed { i, item ->
                AlertRow(
                    index = i + 4,
                    unread = !isSeen(item.id),
                    title = AlertTexts.bundleItem(item, i + 1),
                    meta = "${item.source.labelFr} · ${RelativeTime.format(item.detectedAt, now, zone)}",
                    pill = {},
                    onClick = { onOpen(item) },
                    drops = false,
                )
            }
        }
    }
}

/** P08 Détail d'une alerte, P09 confirmation, P10 message affiché. */
@Composable
fun AlertDetailScreen(
    alert: Alert,
    child: FamilyChild,
    seen: Boolean,
    revealNow: Boolean,
    reveal: suspend () -> String?,
    onBack: () -> Unit,
    onChat: () -> Unit,
    onMarkSeen: () -> Unit,
) {
    val name = child.profile.firstName
    // Le texte n'est gardé qu'en mémoire, le temps de l'affichage (jamais dans l'état du dépôt).
    var message by remember(alert.id) { mutableStateOf<String?>(null) }
    var confirming by remember(alert.id) { mutableStateOf(false) }
    var loading by remember(alert.id) { mutableStateOf(false) }
    var unavailable by remember(alert.id) { mutableStateOf(!alert.evidenceAvailable) }
    val scope = rememberCoroutineScope()
    val show: () -> Unit = {
        confirming = false
        loading = true
        scope.launch {
            message = reveal()
            unavailable = message == null
            loading = false
        }
    }
    LaunchedEffect(alert.id, revealNow) { if (revealNow && message == null && alert.evidenceAvailable) show() }
    val help = AlertTexts.helpLine(alert.category)

    AppScreen(actions = {
        if (seen) SecondaryButton("Retour aux alertes", onBack) else SecondaryButton("Marquer comme vue", onMarkSeen)
    }) {
        BackLink("Alertes", onBack)
        Box(Modifier.entrance(100)) { SeverityPill(alert.severity) }
        Text(AlertTexts.headline(alert, name), style = AppType.Headline, modifier = Modifier.entrance(160))
        SmallText("${AlertTexts.origin(alert)} · ${RelativeTime.format(alert.detectedAt, Instant.now(), zone)}", modifier = Modifier.entrance(220))
        BodyText(AlertTexts.summary(alert, name), modifier = Modifier.entrance(280), strong = true)
        help?.let {
            // V2 : un trait turquoise se dessine en haut de l'encadré, le numéro défile chiffre par chiffre.
            OutlinedBox(Modifier.entrance(340).sweepTopLine(500)) {
                SmallText(it.label)
                DigitRoll(it.number, AppType.BigNumber)
                SmallText(it.note)
            }
        }
        if (!unavailable) {
            SecondaryButton("En discuter avec $name", onChat, modifier = Modifier.entrance(400).pressScale())
            // L'entrée est portée par la boîte : le bouton ne réapparaît pas en fondu à chaque changement de libellé.
            Box(Modifier.entrance(460)) {
                when {
                    message != null -> PrimaryButton("Masquer le message", { message = null }, modifier = Modifier.pressScale())
                    loading -> PrimaryButton("Demande au téléphone de $name…", {}, enabled = false)
                    else -> PrimaryButton("Voir le message", { confirming = true }, modifier = Modifier.pressScale())
                }
            }
            AnimatedVisibility(confirming, enter = unfold(), exit = fold()) {
                OutlinedBox(accent = true) {
                    BodyText("Afficher le message de $name ? $name verra dans son appli que vous l'avez consulté.", strong = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        TextLink("Afficher", show)
                        TextLink("Annuler", { confirming = false })
                    }
                }
            }
            // Le texte n'existe que le temps de l'affichage : l'animation de sortie n'en garde pas de copie.
            val shown = message
            if (shown != null) {
                OutlinedBox(Modifier.entrance(0), accent = true) {
                    SmallText(
                        when (alert.direction) {
                            Direction.OUTGOING -> "Message repéré, envoyé par $name"
                            Direction.INCOMING -> "Message repéré, reçu par $name"
                            Direction.UNKNOWN -> "Message repéré"
                        },
                    )
                    Text("« $shown »", style = AppType.BodyLarge, modifier = Modifier.unblur())
                    SmallText("Seul ce message est affiché, pas la conversation. Votre consultation est indiquée dans l'appli de $name.")
                }
            }
        } else if (alert.category.fromText) {
            SmallText("Le message n'est plus disponible : il est effacé du téléphone de $name au bout de 30 jours.")
        }
    }
}

/** P11 Protection désactivée sur le téléphone de l'enfant. */
@Composable
fun ProtectionOffScreen(child: FamilyChild, onBack: () -> Unit, onHelp: () -> Unit) {
    val name = child.profile.firstName
    AppScreen {
        BackLink("Alertes", onBack)
        StatusPill("À régler", problem = true)
        Text("La protection de $name est désactivée", style = AppType.Headline)
        SmallText("Android · " + (child.protection.changedAt?.let { RelativeTime.format(it, Instant.now(), zone) } ?: ""))
        BodyText("Le réglage Accessibilité a été coupé sur le téléphone de $name. Tant qu'il l'est, ${Brand.NAME} ne peut plus repérer d'alerte.", strong = true)
        listOf(
            "Demandez à $name ce qui s'est passé, sans présumer.",
            "Proposez de réactiver le réglage depuis l'appli ${Brand.NAME}.",
            "Vous serez prévenu dès que la protection est rétablie.",
        ).forEachIndexed { i, t ->
            Row(Modifier.staggered(i, 200), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}", style = AppType.RowStrong)
                BodyText(t)
            }
        }
        OutlinedBox {
            SmallText("Besoin d'un coup de main pour le réglage ?")
            TextLink("Voir le guide en 3 étapes", onHelp)
        }
    }
}

/** P16 Discussion pré-écrite avec l'enfant à propos d'une alerte. */
@Composable
fun ChatScreen(state: ParentState, alert: Alert, child: FamilyChild, onBack: () -> Unit, onSend: () -> Unit, onSeeMessage: () -> Unit) {
    val name = child.profile.firstName
    val chat = state.chats[alert.id]
    AppScreen(actions = if (chat == null) ({ PrimaryButton("Envoyer", onSend) }) else null) {
        BackLink("Alerte", onBack)
        ScreenTitle(name)
        if (chat == null) SmallText("Message proposé par ${Brand.NAME}. Il ne contient pas le message repéré.")
        Box(Modifier.entrance(100)) { Bubble(ChatTexts.parentRequest(alert), mine = true) }
        if (chat != null) SmallText(if (chat.reply == null) "Envoyé. En attente de la réponse de $name." else "Envoyé")
        chat?.reply?.let { reply ->
            Box(Modifier.entrance(200)) { Bubble(ChatTexts.reply(reply), mine = false) }
            when (reply) {
                ChildReply.MAY_VIEW -> PrimaryButton("Voir le message", onSeeMessage)
                ChildReply.PREFER_TALK -> BodyText("Proposez un moment calme pour en parler. Vous pourrez voir le message ensuite, si $name le souhaite.")
            }
        }
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier
                .fillMaxWidth(0.85f)
                .border(1.dp, if (mine) AppColors.Line else AppColors.Accent, RoundedCornerShape(18.dp))
                .padding(14.dp),
        ) { Text(text, style = AppType.BodyLarge) }
    }
}
