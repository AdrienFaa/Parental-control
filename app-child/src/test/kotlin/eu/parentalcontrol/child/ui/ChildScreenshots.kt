package eu.parentalcontrol.child.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import eu.parentalcontrol.child.data.ChildState
import eu.parentalcontrol.core.ui.AppTheme
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Captures de l'installation Enfant : `SCREENSHOTS_DIR=… ./gradlew :app-child:testDebugUnitTest`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class ChildScreenshots {
    @get:Rule val rule = createComposeRule()
    private val dir: File? = System.getenv("SCREENSHOTS_DIR")?.let { File(it).apply { mkdirs() } }

    @Before fun enabled() = assumeTrue(dir != null)

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { AppTheme { content() } }
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Config(qualifiers = "w390dp-h1100dp-xhdpi")
    @Test fun c01_welcome() = shot("C01_bienvenue_ce_que_voit_l_appli") { WhatItSeesScreen(ChildState(), "Continuer", onBack = null, intro = true) {} }
    @Test fun c02_consent() = shot("C02_accord") { ConsentScreen({}, {}, {}) }
    @Config(qualifiers = "w390dp-h960dp-xhdpi")
    @Test fun c03_permissions() = shot("C03_autorisations") { PermissionsScreen(notificationsGranted = false, showRestrictedHelp = false) {} }
    @Config(qualifiers = "w390dp-h960dp-xhdpi")
    @Test fun c03b_permissionsDone() = shot("C03b_autorisations_notifications_ok") { PermissionsScreen(notificationsGranted = true, showRestrictedHelp = true) {} }
    @Test fun c04_pair() = shot("C04_code_des_parents") { PairScreen { true } }
}
