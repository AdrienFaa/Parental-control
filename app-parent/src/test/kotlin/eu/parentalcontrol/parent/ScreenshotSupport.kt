package eu.parentalcontrol.parent

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import java.io.File

/** Dossier de sortie des captures ; les tests de capture sont ignorés s'il n'est pas défini. */
val screenshotsDir: File? = System.getenv("SCREENSHOTS_DIR")?.let { File(it).apply { mkdirs() } }

fun ComposeContentTestRule.saveScreenshot(name: String) {
    waitForIdle()
    val bitmap = onRoot().captureToImage().asAndroidBitmap()
    File(screenshotsDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
