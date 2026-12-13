package eu.parentalcontrol.parent.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import eu.parentalcontrol.parent.ui.motion.LocalReducedMotion
import eu.parentalcontrol.parent.ui.motion.Motion
import eu.parentalcontrol.parent.ui.motion.SlidingBottomTabs
import eu.parentalcontrol.parent.ui.motion.rememberReducedMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.core.ui.StrokeIcons
import eu.parentalcontrol.core.ui.TabItem
import eu.parentalcontrol.parent.data.PairingState
import kotlinx.coroutines.launch

/** Racine de l'appli Parent : choisit l'écran selon la pile de navigation. */
@Composable
fun ParentApp(
    vm: ParentViewModel,
    onExit: () -> Unit,
    onPreviewNotification: () -> Unit,
    notificationsOff: Boolean = false,
    onEnableNotifications: () -> Unit = {},
    /** Ouvre l'appli Enfant installée sur ce téléphone, code copié si fourni. false si elle n'est pas installée. */
    openChildApp: (code: String?) -> Boolean = { false },
    /** Ouvre la fiche Play Store de l'appli Enfant. */
    openChildStore: () -> Unit = {},
    /** Partage le lien de la fiche Play Store (SMS, WhatsApp…), choisi par le parent. */
    shareChildStoreLink: () -> Unit = {},
) {
    val state by vm.repository.state.collectAsStateWithLifecycle()
    val repo = vm.repository
    val scope = rememberCoroutineScope()
    val route = vm.current

    BackHandler { if (!vm.back()) onExit() }

    // L'enfant sélectionné doit exister (après un retrait, on bascule sur le premier).
    val paired = state.pairedChildren
    if (paired.none { it.profile.id == vm.selectedChildId }) vm.selectedChildId = paired.firstOrNull()?.profile?.id
    val selected = state.child(vm.selectedChildId)

    // Enfant retiré pendant le guide : retour à l'écran précédent, ou à la racine si le guide a remplacé la pile.
    val leaveMissingChild: () -> Unit = {
        if (!vm.back()) vm.reset(if (state.pairedChildren.isEmpty()) Route.AddChild else Route.Alerts)
    }

    val reduced = rememberReducedMotion()
    val shift = with(LocalDensity.current) { Motion.ScreenOffset.roundToPx() }
    CompositionLocalProvider(LocalReducedMotion provides reduced) {
    Column(Modifier.fillMaxSize().background(AppColors.Background)) {
        AnimatedContent(
            targetState = route,
            modifier = Modifier.weight(1f),
            transitionSpec = { screenTransition(reduced, vm.forward, shift) },
            label = "screen",
        ) { route ->
          // Pendant la transition, l'écran qui s'en va est encore dessiné : il ne doit plus déclencher de navigation.
          val active = route == vm.current
          Box(Modifier.fillMaxSize()) {
            when (route) {
                Route.Welcome -> WelcomeScreen { vm.navigate(Route.Email) }
                Route.Email -> EmailScreen(onBack = { vm.back() }, requestCode = repo::requestLoginCode) { vm.navigate(Route.Code(it)) }
                is Route.Code -> CodeScreen(
                    route.email,
                    onBack = { vm.back() },
                    resend = repo::requestLoginCode,
                    verify = { repo.verifyLoginCode(route.email, it) },
                    onSignedIn = { vm.reset(if (state.pairedChildren.isEmpty()) Route.AddChild else Route.Alerts) },
                )
                Route.AddChild -> AddChildScreen(canGoBack = vm.backStack.size > 1, onBack = { vm.back() }) { name, age ->
                    // Retour arrière puis nouvelle saisie : l'enfant déjà créé mais jamais associé est remplacé, pas doublé.
                    state.children.filter { it.pairing == PairingState.NotStarted }.forEach { repo.removeChild(it.profile.id) }
                    val child = repo.addChild(name, age)
                    vm.navigate(Route.InstallChild(child.id))
                }
                is Route.InstallChild -> state.child(route.childId).also { if (it == null && active) LaunchedEffect(Unit) { leaveMissingChild() } }?.let { c ->
                    InstallChildScreen(
                        c.profile.firstName, vm.childPhone(route.childId),
                        onPhone = { vm.childPhone[route.childId] = it },
                        onBack = { vm.back() },
                        onOpenStore = openChildStore,
                        onShareLink = shareChildStoreLink,
                        onNext = { vm.navigate(Route.ChildSteps(route.childId)) },
                    )
                }
                is Route.ChildSteps -> state.child(route.childId).also { if (it == null && active) LaunchedEffect(Unit) { leaveMissingChild() } }?.let { c ->
                    ChildStepsScreen(c.profile.firstName, vm.childPhone(route.childId), onBack = { vm.back() }) {
                        scope.launch { repo.startPairing(route.childId) }
                        vm.navigate(Route.Pair(route.childId))
                    }
                }
                is Route.FollowSetup -> state.child(route.childId).also { if (it == null && active) LaunchedEffect(Unit) { leaveMissingChild() } }?.let { c ->
                    if (active) LaunchedEffect(c.pairing) {
                        if (c.pairing == PairingState.Refused) vm.reset(Route.Refused(c.profile.id))
                    }
                    FollowSetupScreen(
                        c.profile.firstName, vm.childPhone(route.childId),
                        consentGiven = c.protection.consentAt != null,
                        enabled = c.protection.active,
                        onOpenChildApp = { openChildApp(null) },
                        onNext = { vm.navigate(Route.SettingsGuide(route.childId, 1)) },
                    )
                }
                is Route.SettingsGuide -> state.child(route.childId).also { if (it == null && active) LaunchedEffect(Unit) { leaveMissingChild() } }?.let { c ->
                    SettingsGuideScreen(
                        route.step, c,
                        onChange = { repo.updateSettings(c.profile.id, it) },
                        onBack = { vm.back() },
                        onNext = {
                            vm.navigate(if (route.step < SETTINGS_GUIDE_STEPS) Route.SettingsGuide(route.childId, route.step + 1) else Route.SetupDone(route.childId))
                        },
                    )
                }
                is Route.SetupDone -> state.child(route.childId).also { if (it == null && active) LaunchedEffect(Unit) { leaveMissingChild() } }?.let { c ->
                    SetupDoneScreen(c) { vm.selectChild(c.profile.id); vm.reset(Route.Alerts) }
                }
                is Route.Pair -> {
                    val child = state.child(route.childId)
                    if (child == null) {
                        if (active) LaunchedEffect(Unit) { vm.back() }
                    } else {
                        if (active) LaunchedEffect(child.pairing) {
                            when (child.pairing) {
                                is PairingState.Paired -> { vm.selectChild(child.profile.id); vm.reset(Route.FollowSetup(child.profile.id)) }
                                PairingState.Refused -> { vm.back(); vm.navigate(Route.Refused(child.profile.id)) }
                                else -> Unit
                            }
                        }
                        PairScreen(
                            child,
                            onBack = { repo.cancelPairing(child.profile.id); vm.back() },
                            onConfirm = { repo.confirmFingerprint(child.profile.id) },
                            onMismatch = { scope.launch { repo.startPairing(child.profile.id) } },
                            phone = vm.childPhone(child.profile.id),
                            onOpenChildApp = { openChildApp(it) },
                        )
                    }
                }
                is Route.Refused -> RefusedScreen(
                    state.child(route.childId)?.profile?.firstName.orEmpty(),
                    onRetry = { scope.launch { repo.startPairing(route.childId) }; vm.back(); vm.navigate(Route.Pair(route.childId)) },
                    onLater = { vm.reset(if (state.pairedChildren.isEmpty()) Route.AddChild else Route.Alerts) },
                )
                Route.Alerts -> if (selected != null) {
                    AlertListScreen(
                        state, selected, vm.filter, onFilter = { vm.filter = it },
                        onPickChild = { vm.navigate(Route.Children) },
                        onOpen = { vm.navigate(Route.AlertDetail(it.id)) },
                        onOpenBundle = { vm.navigate(Route.AlertBundle(it.id)) },
                        onOpenProtection = { vm.navigate(Route.Protection(selected.profile.id)) },
                        notificationsOff = notificationsOff,
                        onEnableNotifications = onEnableNotifications,
                    )
                } else if (active) {
                    LaunchedEffect(Unit) { vm.reset(Route.AddChild) }
                }
                is Route.AlertBundle -> {
                    val first = state.inbox.alerts.firstOrNull { it.id == route.bundleId }
                    val child = first?.let { state.child(it.childId) }
                    val bundle = child?.let { state.inbox.bundleOf(route.bundleId, it.settings) }
                    if (bundle == null || child == null) {
                        if (active) LaunchedEffect(Unit) { vm.back() }
                    } else {
                        AlertBundleScreen(
                            bundle, child,
                            isSeen = { state.inbox.isSeen(it) },
                            onBack = { vm.back() },
                            onOpen = { vm.navigate(Route.AlertDetail(it.id)) },
                            onMarkAllSeen = { bundle.alerts.forEach { repo.markSeen(it.id) }; vm.back() },
                        )
                    }
                }
                is Route.AlertDetail -> {
                    val alert = state.inbox.alerts.firstOrNull { it.id == route.alertId }
                    val child = alert?.let { state.child(it.childId) }
                    if (alert == null || child == null) {
                        if (active) LaunchedEffect(Unit) { vm.back() }
                    } else {
                        AlertDetailScreen(
                            alert, child,
                            seen = state.inbox.isSeen(alert.id),
                            revealNow = route.revealNow,
                            reveal = { repo.revealMessage(alert.id) },
                            onBack = { vm.back() },
                            onChat = { vm.navigate(Route.Chat(alert.id)) },
                            onMarkSeen = { repo.markSeen(alert.id); vm.back() },
                        )
                    }
                }
                is Route.Protection -> state.child(route.childId)?.let {
                    ProtectionOffScreen(it, onBack = { vm.back() }, onHelp = { vm.navigate(Route.Help) })
                }
                is Route.Chat -> {
                    val alert = state.inbox.alerts.firstOrNull { it.id == route.alertId }
                    val child = alert?.let { state.child(it.childId) }
                    if (alert != null && child != null) {
                        ChatScreen(
                            state, alert, child,
                            onBack = { vm.back() },
                            onSend = { repo.sendChatRequest(alert.id) },
                            onSeeMessage = { vm.back(); vm.back(); vm.navigate(Route.AlertDetail(alert.id, revealNow = true)) },
                        )
                    }
                }
                Route.Children -> ChildrenScreen(
                    state, vm.selectedChildId,
                    onBack = { vm.back() },
                    onPick = { vm.selectChild(it); vm.back() },
                    onAdd = { vm.navigate(Route.AddChild) },
                )
                Route.Settings -> selected?.let { SettingsScreen(it, onPickChild = { vm.navigate(Route.Children) }, open = vm::navigate) }
                Route.Topics -> selected?.let { c -> TopicsScreen(c.settings, { vm.back() }) { repo.updateSettings(c.profile.id, it) } }
                Route.Apps -> selected?.let { c -> AppsScreen(c.settings, { vm.back() }) { repo.updateSettings(c.profile.id, it) } }
                Route.Sensitivity -> selected?.let { c -> SensitivityScreen(c.settings, { vm.back() }) { repo.updateSettings(c.profile.id, it) } }
                Route.Notifications -> selected?.let { c ->
                    NotificationSettingsScreen(c, { vm.back() }, { repo.updateSettings(c.profile.id, it) }, onPreviewNotification)
                }
                Route.ChildCard -> selected?.let { c ->
                    ChildCardScreen(c, onBack = { vm.back() }, onRemove = {
                        repo.removeChild(c.profile.id)
                        vm.reset(if (state.pairedChildren.size > 1) Route.Settings else Route.AddChild)
                    })
                }
                Route.Help -> HelpScreen { vm.back() }
            }
          }
        }
        if (route == Route.Alerts || route == Route.Settings) {
            Box(Modifier.navigationBarsPadding()) {
                SlidingBottomTabs(
                    listOf(
                        TabItem("Alertes", StrokeIcons.Bell, route == Route.Alerts) { vm.reset(Route.Alerts) },
                        TabItem("Réglages", StrokeIcons.Sliders, route == Route.Settings) { vm.reset(Route.Settings) },
                    ),
                )
            }
        }
    }
}
}

/** Écran suivant : glisse de 28 dp depuis la droite en apparaissant ; retour : depuis la gauche. */
private fun screenTransition(reduced: Boolean, forward: Boolean, shift: Int): ContentTransform {
    if (reduced) return EnterTransition.None togetherWith ExitTransition.None
    val dir = if (forward) 1 else -1
    val move = tween<androidx.compose.ui.unit.IntOffset>(Motion.SCREEN_MS, easing = Motion.Enter)
    return (slideInHorizontally(move) { dir * shift } + fadeIn(tween(Motion.SCREEN_MS))) togetherWith
        (slideOutHorizontally(move) { -dir * shift / 2 } + fadeOut(tween(Motion.SCREEN_MS / 2)))
}
