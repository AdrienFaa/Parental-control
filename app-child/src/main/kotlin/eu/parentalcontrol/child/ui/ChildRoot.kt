package eu.parentalcontrol.child.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.parentalcontrol.child.data.ChildPairing
import eu.parentalcontrol.child.data.ChildRepository
import eu.parentalcontrol.child.data.ChildState
import eu.parentalcontrol.child.data.Consent

/** Écrans secondaires, ouverts par-dessus l'écran principal. */
sealed interface ChildRoute {
    data object WhatItSees : ChildRoute
    data object Consent : ChildRoute
    data object History : ChildRoute
    data object Help : ChildRoute
    data object Chat : ChildRoute
}

/**
 * Écran principal, déduit de l'état. Ordre (décision d'Adrien du 13/12/2026, retour d'un testeur) :
 * explication › accord › autorisations › code des parents › vérification. Tout est demandé au début :
 * plus aucune autorisation après l'association. L'accord reste avant l'Accessibilité (règle Google Play).
 */
enum class BaseScreen { END, WELCOME, REFUSED, PERMISSIONS, PAIR, VERIFY, OFF, HOME }

fun baseScreen(state: ChildState, protectionEnabled: Boolean, wasEverEnabled: Boolean, dismissedOff: Boolean): BaseScreen = when {
    state.ended -> BaseScreen.END
    state.consent == Consent.UNKNOWN -> BaseScreen.WELCOME
    state.consent == Consent.REFUSED -> BaseScreen.REFUSED
    !protectionEnabled && !wasEverEnabled -> BaseScreen.PERMISSIONS
    state.pairing == ChildPairing.NotPaired -> BaseScreen.PAIR
    state.pairing is ChildPairing.Verifying -> BaseScreen.VERIFY
    protectionEnabled -> BaseScreen.HOME
    dismissedOff -> BaseScreen.HOME
    else -> BaseScreen.OFF
}

class ChildNavViewModel : ViewModel() {
    val stack = mutableStateListOf<ChildRoute>()
    var dismissedOff by mutableStateOf(false)
    var lastBase: BaseScreen? = null
}

@Composable
fun ChildRoot(
    repo: ChildRepository,
    nav: ChildNavViewModel,
    protectionEnabled: Boolean,
    wasEverEnabled: Boolean,
    notificationsGranted: Boolean,
    showRestrictedHelp: Boolean,
    /** Demande les notifications (fenêtre d'Android) si besoin, puis ouvre le réglage Accessibilité. */
    requestPermissions: () -> Unit,
    openAccessibilitySettings: () -> Unit,
    call: (String) -> Unit,
    onExit: () -> Unit,
) {
    val state by repo.state.collectAsStateWithLifecycle()
    val base = baseScreen(state, protectionEnabled, wasEverEnabled, nav.dismissedOff)
    LaunchedEffect(base) {
        // Un changement d'étape (appairage, accord…) ferme les écrans secondaires.
        if (nav.lastBase != null && nav.lastBase != base) nav.stack.clear()
        nav.lastBase = base
        if (base == BaseScreen.HOME && protectionEnabled) nav.dismissedOff = false
    }
    BackHandler { if (nav.stack.isEmpty()) onExit() else nav.stack.removeAt(nav.stack.lastIndex) }
    val back: () -> Unit = { if (nav.stack.isNotEmpty()) nav.stack.removeAt(nav.stack.lastIndex) }
    val open: (ChildRoute) -> Unit = { nav.stack.add(it) }

    when (nav.stack.lastOrNull()) {
        ChildRoute.WhatItSees -> WhatItSeesScreen(
            state,
            buttonLabel = if (state.consent == Consent.GIVEN) "Retour" else "Continuer",
            onBack = back,
            onNext = { if (state.consent == Consent.GIVEN) back() else open(ChildRoute.Consent) },
        )
        ChildRoute.Consent -> ConsentScreen(
            onBack = back,
            onAccept = { repo.recordConsent(true) },
            onRefuse = { repo.recordConsent(false) },
        )
        ChildRoute.History -> HistoryScreen(state, back)
        ChildRoute.Help -> HelpScreen(back, call)
        ChildRoute.Chat -> state.chat?.let { chat -> ChatScreen(chat, back) { repo.answerChat(chat.alertId, it) } } ?: back()
        null -> when (base) {
            BaseScreen.END -> EndScreen(onHelp = { open(ChildRoute.Help) }, onRestart = repo::reset)
            BaseScreen.PAIR -> PairScreen(repo::pairWithCode)
            BaseScreen.VERIFY -> VerifyScreen((state.pairing as ChildPairing.Verifying).fingerprint)
            BaseScreen.WELCOME -> WhatItSeesScreen(state, buttonLabel = "Continuer", onBack = null, intro = true) { open(ChildRoute.Consent) }
            BaseScreen.REFUSED -> RefusedScreen { open(ChildRoute.Consent) }
            BaseScreen.PERMISSIONS -> PermissionsScreen(notificationsGranted, showRestrictedHelp, requestPermissions)
            BaseScreen.OFF -> ProtectionOffScreen(onReactivate = openAccessibilitySettings, onLater = { nav.dismissedOff = true })
            BaseScreen.HOME -> HomeScreen(state, open)
        }
    }
}
