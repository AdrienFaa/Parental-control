package eu.parentalcontrol.parent

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import eu.parentalcontrol.core.model.AgeRange
import eu.parentalcontrol.core.model.Alert
import eu.parentalcontrol.core.model.AlertCategory
import eu.parentalcontrol.core.model.ChatRequest
import eu.parentalcontrol.core.model.ChildProfile
import eu.parentalcontrol.core.model.ChildReply
import eu.parentalcontrol.core.model.Direction
import eu.parentalcontrol.core.model.Severity
import eu.parentalcontrol.core.model.SourceApp
import eu.parentalcontrol.core.presentation.AlertFilter
import eu.parentalcontrol.core.presentation.ChildPhone
import eu.parentalcontrol.core.presentation.AlertInbox
import eu.parentalcontrol.core.presentation.AlertNotificationContent
import eu.parentalcontrol.core.ui.AppTheme
import eu.parentalcontrol.core.ui.BottomTabs
import eu.parentalcontrol.core.ui.StrokeIcons
import eu.parentalcontrol.core.ui.TabItem
import eu.parentalcontrol.parent.data.FamilyChild
import eu.parentalcontrol.parent.data.PairingState
import eu.parentalcontrol.parent.data.ParentState
import eu.parentalcontrol.parent.data.ProtectionState
import eu.parentalcontrol.parent.notifications.AlertNotifier
import eu.parentalcontrol.parent.ui.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Captures des écrans Parent avec des données fictives : `SCREENSHOTS_DIR=… ./gradlew :app-parent:testDebugUnitTest`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class ParentScreenshots {
    @get:Rule val rule = createComposeRule()

    @Before fun enabled() = assumeTrue(screenshotsDir != null)

    private val now = Instant.now()
    private val theo = ChildProfile("theo", "Théo", AgeRange.AGE_14_15)
    private val lea = ChildProfile("lea", "Léa", AgeRange.AGE_11_13)
    private fun a(id: String, c: AlertCategory, s: Severity, app: SourceApp, ago: Duration, d: Direction, child: String = "theo") =
        Alert(id, child, c, s, app, now.minus(ago), true, d)
    private val alerts = listOf(
        a("a1", AlertCategory.SUICIDE_SELF_HARM, Severity.CRITICAL, SourceApp.WHATSAPP, Duration.ofMinutes(12), Direction.OUTGOING),
        a("a2", AlertCategory.SEXUAL_GROOMING, Severity.CRITICAL, SourceApp.SNAPCHAT, Duration.ofHours(15), Direction.INCOMING),
        a("a3", AlertCategory.HARASSMENT, Severity.HIGH, SourceApp.INSTAGRAM, Duration.ofDays(2), Direction.INCOMING),
        a("a4", AlertCategory.VIOLENCE_THREATS, Severity.HIGH, SourceApp.TIKTOK, Duration.ofDays(3), Direction.OUTGOING),
        a("b1", AlertCategory.HARASSMENT, Severity.HIGH, SourceApp.TIKTOK, Duration.ofHours(20), Direction.INCOMING, child = "lea"),
    )
    private val paired = PairingState.Paired(now)
    private val theoChild = FamilyChild(theo, pairing = paired, protection = ProtectionState(true, now, now.minusSeconds(180), now.minus(Duration.ofDays(7))))
    private val leaChild = FamilyChild(lea, pairing = paired, protection = ProtectionState(false, now.minus(Duration.ofHours(2)), now, now))
    private val state = ParentState(
        email = "parent@exemple.fr",
        children = listOf(theoChild, leaChild),
        inbox = AlertInbox(alerts, setOf("a3", "a4")),
        chats = mapOf("a1" to ChatRequest("a1", now, ChildReply.MAY_VIEW, now)),
    )

    // Paquet (13/12) : trois alertes « Détresse possible » en 10 minutes, réunies en une seule.
    private val bundled = listOf(
        a("a1b", AlertCategory.SUICIDE_SELF_HARM, Severity.CRITICAL, SourceApp.INSTAGRAM, Duration.ofMinutes(7), Direction.OUTGOING),
        a("a1c", AlertCategory.SUICIDE_SELF_HARM, Severity.CRITICAL, SourceApp.WHATSAPP, Duration.ofMinutes(2), Direction.OUTGOING),
    )
    private val bundleState = state.copy(inbox = AlertInbox(alerts + bundled, setOf("a3", "a4")))

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { AppTheme { content() } }
        rule.saveScreenshot(name)
    }

    @Composable private fun WithTabs(alertsTab: Boolean, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) { content() }
        BottomTabs(listOf(TabItem("Alertes", StrokeIcons.Bell, alertsTab) {}, TabItem("Réglages", StrokeIcons.Sliders, !alertsTab) {}))
    }

    @Test fun p01_welcome() = shot("P01_accueil") { WelcomeScreen {} }
    @Test fun p02_email() = shot("P02_email") { EmailScreen({}, {}, {}) }
    @Test fun p02b_code() = shot("P02b_code") { CodeScreen("parent@exemple.fr", {}, {}, { true }, {}) }
    @Test fun p03_addChild() = shot("P03_ajout_enfant") { AddChildScreen(false, {}) { _, _ -> } }
    private val matteoWaiting by lazy { FamilyChild(ChildProfile("matteo", "Matteo", AgeRange.AGE_11_13), pairing = PairingState.Waiting("472918", "pcpair:1:472918:demo", now)) }
    @Test fun p04_pair() = shot("P04_association") { PairScreen(matteoWaiting, {}, {}, {}) }
    @Test fun p04b_verify() = shot("P04b_verification") { PairScreen(theoChild.copy(pairing = PairingState.Verify("4829 1307 5531")), {}, {}, {}) }
    // Guide d'installation (G01 à G03) et écran du code dans les deux cas (téléphone de l'enfant, même téléphone).
    @Test fun g01_install() = shot("G01_installer_enfant") { InstallChildScreen("Matteo", ChildPhone.CHILD_PHONE, {}, {}, {}, {}, {}) }
    /** Écran entier (défilement compris), pour la planche de validation. */
    @Config(qualifiers = "w390dp-h1240dp-xhdpi")
    @Test fun g01_installFull() = shot("G01_installer_enfant_entier") { InstallChildScreen("Matteo", ChildPhone.CHILD_PHONE, {}, {}, {}, {}, {}) }
    @Config(qualifiers = "w390dp-h1000dp-xhdpi")
    @Test fun g02_childStepsFull() = shot("G02_etapes_enfant_entier") { ChildStepsScreen("Matteo", ChildPhone.CHILD_PHONE, {}, {}) }
    @Test fun g01b_installSamePhone() = shot("G01b_installer_meme_telephone") { InstallChildScreen("Matteo", ChildPhone.THIS_PHONE, {}, {}, {}, {}, {}) }
    @Test fun g02_childSteps() = shot("G02_etapes_enfant") { ChildStepsScreen("Matteo", ChildPhone.CHILD_PHONE, {}, {}) }
    @Test fun g02b_childStepsSamePhone() = shot("G02b_etapes_meme_telephone") { ChildStepsScreen("Matteo", ChildPhone.THIS_PHONE, {}, {}) }
    @Test fun g04_pairSamePhone() = shot("P04c_association_meme_telephone") {
        PairScreen(matteoWaiting, {}, {}, {}, phone = ChildPhone.THIS_PHONE, onOpenChildApp = { true })
    }
    @Test fun g04b_verifySamePhone() = shot("P04d_verification_meme_telephone") {
        PairScreen(matteoWaiting.copy(pairing = PairingState.Verify("4829 1307 5531")), {}, {}, {}, phone = ChildPhone.THIS_PHONE)
    }
    @Test fun g03_follow() = shot("G03_suivi_attente") { FollowSetupScreen("Matteo", ChildPhone.CHILD_PHONE, false, false, null, {}) }
    @Test fun g03b_followConsent() = shot("G03b_suivi_accord") { FollowSetupScreen("Matteo", ChildPhone.THIS_PHONE, true, false, {}, {}) }
    @Test fun g03c_followDone() = shot("G03c_suivi_termine") { FollowSetupScreen("Matteo", ChildPhone.CHILD_PHONE, true, true, null, {}) }
    @Test fun p18_guideTopics() = shot("P18_guide_sujets") { SettingsGuideScreen(1, theoChild, {}, {}, {}) }
    @Test fun p18a_guideApps() = shot("P18a_guide_applis") { SettingsGuideScreen(2, theoChild, {}, {}, {}) }
    @Test fun p18b_guideLevel() = shot("P18b_guide_niveau") { SettingsGuideScreen(3, theoChild, {}, {}, {}) }
    @Test fun p18d_guideNotifications() = shot("P18d_guide_notifications") { SettingsGuideScreen(4, theoChild, {}, {}, {}) }
    @Test fun p18e_done() = shot("P18e_tout_est_pret") { SetupDoneScreen(theoChild) {} }
    @Test fun p05_refused() = shot("P05_refus") { RefusedScreen("Théo", {}, {}) }
    @Test fun p06_list() = shot("P06_alertes") { WithTabs(true) { AlertListScreen(state, theoChild, AlertFilter.ALL, {}, {}, {}, {}) } }
    @Test fun p06b_listLea() = shot("P06b_alertes_lea") { WithTabs(true) { AlertListScreen(state, leaChild, AlertFilter.ALL, {}, {}, {}, {}) } }
    @Test fun p07_empty() = shot("P07_liste_vide") {
        WithTabs(true) { AlertListScreen(state.copy(inbox = AlertInbox(alerts, alerts.map { it.id }.toSet())), theoChild, AlertFilter.UNREAD, {}, {}, {}, {}) }
    }
    @Test fun p06c_listBundle() = shot("P06c_alertes_paquet") { WithTabs(true) { AlertListScreen(bundleState, theoChild, AlertFilter.ALL, {}, {}, {}, {}) } }
    @Test fun p08c_bundle() = shot("P08c_paquet") {
        val inbox = bundleState.inbox.markSeen("a1")
        AlertBundleScreen(inbox.bundleOf("a1", theoChild.settings)!!, theoChild, { inbox.isSeen(it) }, {}, {}, {})
    }
    @Test fun p12b_notificationBundle() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val notifier = AlertNotifier(context)
        val content = AlertNotificationContent.build(
            bundleState.pairedChildren.map { it.profile to bundleState.inbox.unread(it.profile.id, it.settings) }, now, ZoneId.systemDefault(),
        )!!
        render(notifier.shortView(content).apply(context, FrameLayout(context)), "P12d_notification_paquet_courte")
        render(notifier.expandedView(content).apply(context, FrameLayout(context)), "P12e_notification_paquet_developpee")
    }
    @Test fun p08_detail() = shot("P08_detail_grave") { AlertDetailScreen(alerts[0], theoChild, false, false, { null }, {}, {}, {}) }
    @Test fun p08b_detailWatch() = shot("P08b_detail_surveiller") { AlertDetailScreen(alerts[2], theoChild, true, false, { null }, {}, {}, {}) }
    @Test fun p10_message() = shot("P10_message") {
        AlertDetailScreen(alerts[0], theoChild, false, true, { "J'en peux plus, je voudrais que tout s'arrête." }, {}, {}, {})
    }
    @Test fun p11_protection() = shot("P11_protection_coupee") { ProtectionOffScreen(leaChild, {}, {}) }
    @Test fun p13_settings() = shot("P13_reglages") { WithTabs(false) { SettingsScreen(theoChild, {}, {}) } }
    @Test fun p13a_topics() = shot("P13a_sujets") { TopicsScreen(theoChild.settings, {}, {}) }
    @Test fun p13b_apps() = shot("P13b_applis") { AppsScreen(theoChild.settings, {}, {}) }
    @Test fun p13c_sensitivity() = shot("P13c_sensibilite") { SensitivityScreen(theoChild.settings, {}, {}) }
    @Test fun p13d_notifications() = shot("P13d_notifications") { NotificationSettingsScreen(theoChild, {}, {}, {}) }
    @Test fun p14_childCard() = shot("P14_fiche_enfant") { ChildCardScreen(theoChild, {}, {}) }
    @Test fun p15_help() = shot("P15_aide") { HelpScreen {} }
    @Test fun p16_chatDraft() = shot("P16_discussion") { ChatScreen(state.copy(chats = emptyMap()), alerts[0], theoChild, {}, {}, {}) }
    @Test fun p16b_chatReply() = shot("P16b_reponse") { ChatScreen(state, alerts[0], theoChild, {}, {}, {}) }
    @Test fun p17_children() = shot("P17_enfants") { ChildrenScreen(state, "theo", {}, {}, {}) }

    /** P12 / P12c : notification courte et développée, rendues depuis les mêmes RemoteViews que sur le téléphone. */
    @Test fun p12_notification() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val notifier = AlertNotifier(context)
        val content = AlertNotificationContent.build(
            state.pairedChildren.map { it.profile to state.inbox.unread(it.profile.id, it.settings) }, now, ZoneId.systemDefault(),
        )!!
        render(notifier.shortView(content).apply(context, FrameLayout(context)), "P12_notification_courte")
        render(notifier.expandedView(content).apply(context, FrameLayout(context)), "P12c_notification_developpee")
    }

    private fun render(view: View, name: String) {
        val width = (360 * view.resources.displayMetrics.density).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val pad = (16 * view.resources.displayMetrics.density).toInt()
        val bitmap = Bitmap.createBitmap(view.measuredWidth + 2 * pad, view.measuredHeight + 2 * pad, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFFF2F4F3.toInt())
        canvas.translate(pad.toFloat(), pad.toFloat())
        view.draw(canvas)
        File(screenshotsDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
