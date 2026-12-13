package eu.parentalcontrol.parent

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import eu.parentalcontrol.core.ui.AppTheme
import eu.parentalcontrol.parent.ui.WelcomeScreen
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Images successives des animations V2 (une toutes les [STEP_MS]), pour en faire des GIF de validation :
 * `SCREENSHOTS_DIR=… ./gradlew :app-parent:testDebugUnitTest --tests '*MotionScreenshots*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi", application = android.app.Application::class)
class MotionScreenshots {
    @get:Rule val rule = createComposeRule()

    @Before fun enabled() = assumeTrue(screenshotsDir != null)

    private fun frames(name: String, durationMs: Long, actions: Map<Long, () -> Unit> = emptyMap(), content: @Composable (timeMs: Long) -> Unit) {
        val dir = File(screenshotsDir, "motion/$name").apply { deleteRecursively(); mkdirs() }
        var time by mutableLongStateOf(0L)
        rule.mainClock.autoAdvance = false
        rule.setContent { AppTheme { content(time) } }
        var i = 0
        while (time <= durationMs) {
            actions[time]?.invoke()
            rule.mainClock.advanceTimeByFrame()
            val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            File(dir, "%04d.png".format(i++)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            rule.mainClock.advanceTimeBy(STEP_MS)
            time += STEP_MS
        }
    }

    private val now = java.time.Instant.now()
    private val matteo = eu.parentalcontrol.core.model.ChildProfile("m", "Matteo", eu.parentalcontrol.core.model.AgeRange.AGE_14_15)
    private val child = eu.parentalcontrol.parent.data.FamilyChild(
        matteo,
        pairing = eu.parentalcontrol.parent.data.PairingState.Paired(now),
        protection = eu.parentalcontrol.parent.data.ProtectionState(true, now, now, now),
    )
    private fun alert(id: String, c: eu.parentalcontrol.core.model.AlertCategory, s: eu.parentalcontrol.core.model.Severity, app: eu.parentalcontrol.core.model.SourceApp, minutes: Long) =
        eu.parentalcontrol.core.model.Alert(id, "m", c, s, app, now.minus(java.time.Duration.ofMinutes(minutes)), true, eu.parentalcontrol.core.model.Direction.INCOMING)
    private val alerts = listOf(
        alert("a1", eu.parentalcontrol.core.model.AlertCategory.SUICIDE_SELF_HARM, eu.parentalcontrol.core.model.Severity.CRITICAL, eu.parentalcontrol.core.model.SourceApp.WHATSAPP, 12),
        alert("a2", eu.parentalcontrol.core.model.AlertCategory.HARASSMENT, eu.parentalcontrol.core.model.Severity.CRITICAL, eu.parentalcontrol.core.model.SourceApp.INSTAGRAM, 60 * 17),
        alert("a3", eu.parentalcontrol.core.model.AlertCategory.VIOLENCE_THREATS, eu.parentalcontrol.core.model.Severity.CRITICAL, eu.parentalcontrol.core.model.SourceApp.TIKTOK, 60 * 50),
    )

    /** Liste : cascade et gouttes des points non lus ; à 4 s filtre « À lire » ; à 7 s tout est lu → « Rien à lire ». */
    @Test fun alertList() = frames("02_alertes", 16_000) { t ->
        val allSeen = t >= 7_000
        val inbox = eu.parentalcontrol.core.presentation.AlertInbox(alerts, if (allSeen) alerts.map { it.id }.toSet() else setOf("a3"))
        val state = eu.parentalcontrol.parent.data.ParentState("p@exemple.fr", listOf(child), inbox)
        val filter = if (t >= 4_000) eu.parentalcontrol.core.presentation.AlertFilter.UNREAD else eu.parentalcontrol.core.presentation.AlertFilter.ALL
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                eu.parentalcontrol.parent.ui.AlertListScreen(state, child, filter, {}, {}, {}, {}, dropsFrozenAtMs = t)
            }
            eu.parentalcontrol.parent.ui.motion.SlidingBottomTabs(
                listOf(
                    eu.parentalcontrol.core.ui.TabItem("Alertes", eu.parentalcontrol.core.ui.StrokeIcons.Bell, true) {},
                    eu.parentalcontrol.core.ui.TabItem("Réglages", eu.parentalcontrol.core.ui.StrokeIcons.Sliders, false) {},
                ),
            )
        }
    }

    /** Détail d'une alerte grave : entrée, numéro d'aide ; à 3,5 s « Voir le message », à 5,5 s « Afficher ». */
    @Test fun alertDetail() = frames(
        "03_detail",
        9_000,
        actions = mapOf(
            3_500L to { rule.onNodeWithText("Voir le message").performScrollTo().performClick(); Unit },
            5_500L to { rule.onNodeWithText("Afficher").performClick(); Unit },
            6_500L to { rule.onNodeWithText("Masquer le message").performScrollTo(); Unit },
        ),
    ) { _ ->
        eu.parentalcontrol.parent.ui.AlertDetailScreen(alerts[0], child, false, false, { kotlinx.coroutines.delay(600); "[exemple de message repéré]" }, {}, {}, {})
    }

    /** Onglet Réglages : le trait glisse, les lignes arrivent ; à 4 s « Sujets surveillés », à 6 s un interrupteur. */
    @Test fun settings() = frames(
        "04_reglages",
        8_500,
        actions = mapOf(6_000L to { rule.onNodeWithText("Harcèlement").performClick(); Unit }),
    ) { t ->
        var settings by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(child.settings) }
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                if (t < 4_000) eu.parentalcontrol.parent.ui.SettingsScreen(child.copy(settings = settings), {}, {})
                else eu.parentalcontrol.parent.ui.TopicsScreen(settings, {}) { settings = it }
            }
            if (t < 4_000) eu.parentalcontrol.parent.ui.motion.SlidingBottomTabs(
                listOf(
                    eu.parentalcontrol.core.ui.TabItem("Alertes", eu.parentalcontrol.core.ui.StrokeIcons.Bell, t < 300) {},
                    eu.parentalcontrol.core.ui.TabItem("Réglages", eu.parentalcontrol.core.ui.StrokeIcons.Sliders, t >= 300) {},
                ),
            )
        }
    }

    /** Guide d'installation : l'accord arrive à 1,5 s, l'appli est activée à 3,5 s ; puis « Tout est prêt » et ses gouttes. */
    @Test fun setupFollow() = frames("05_suivi_installation", 12_000) { t ->
        if (t < 5_500) {
            eu.parentalcontrol.parent.ui.FollowSetupScreen(
                "Matteo", eu.parentalcontrol.core.presentation.ChildPhone.CHILD_PHONE,
                consentGiven = t >= 1_500, enabled = t >= 3_500, onOpenChildApp = null, onNext = {},
            )
        } else {
            eu.parentalcontrol.parent.ui.SetupDoneScreen(child, dropsFrozenAtMs = t - 5_500) {}
        }
    }

    @Test fun welcome() = frames("01_accueil", 14_400) { t -> WelcomeScreen(dropsFrozenAtMs = t) {} }

    private companion object { const val STEP_MS = 100L }
}
