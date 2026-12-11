package eu.parentalcontrol.parent.ui.motion

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Règles de mouvement de l'appli Parent (V2). Détail et raisons : docs/mouvement.md.
 * Les écrans ne changent pas : seuls les mouvements s'ajoutent, et rien ne bouge si Android demande
 * de supprimer les animations.
 */
object Motion {
    /** Courbe d'entrée : départ vif, arrivée douce. Équivaut à cubic-bezier(.2,.8,.2,1) de la maquette. */
    val Enter = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    /** Courbe des gouttes : elles s'étendent vite puis ralentissent. */
    val Drop = CubicBezierEasing(0.2f, 0.65f, 0.3f, 1f)

    /** Entrée d'un élément (fondu + montée de 10 dp). */
    const val ENTER_MS = 500

    /** Changement d'écran. */
    const val SCREEN_MS = 340

    /** Décalage entre deux éléments d'une liste. */
    const val STAGGER_MS = 60

    /** Appui : léger rétrécissement. */
    const val PRESS_MS = 120
    const val PRESS_SCALE = 0.97f

    val EnterOffset = 10.dp
    val ScreenOffset = 28.dp
}

/** true quand Android demande de supprimer les animations (Accessibilité > Supprimer les animations). */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Entrée d'un élément à l'ouverture de l'écran : fondu + légère montée, décalée de [delayMs]. */
fun Modifier.entrance(delayMs: Int = 0): Modifier = composed {
    if (LocalReducedMotion.current) return@composed Modifier
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        frameDelay(delayMs.toLong())
        progress.animateTo(1f, tween(Motion.ENTER_MS, easing = Motion.Enter))
    }
    Modifier.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * Motion.EnterOffset.toPx()
    }
}

/** Élément n° [index] d'une liste qui arrive en cascade. */
fun Modifier.staggered(index: Int, startMs: Int = 80): Modifier = entrance(startMs + index * Motion.STAGGER_MS)

/** Léger rétrécissement sous le doigt. N'intercepte pas le toucher : le clic reste géré par l'élément. */
fun Modifier.pressScale(): Modifier = composed {
    if (LocalReducedMotion.current) return@composed Modifier
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) Motion.PRESS_SCALE else 1f, tween(Motion.PRESS_MS), label = "press")
    Modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pressed = true
                waitForUpOrCancellation(PointerEventPass.Initial)
                pressed = false
            }
        }
}

/**
 * Attente cadencée par les images (et non par une minuterie) : l'horloge de Compose la voit,
 * ce qui garde les animations synchrones entre elles et permet aux tests d'attendre la fin des entrées.
 */
suspend fun frameDelay(ms: Long) {
    if (ms <= 0) return
    Animatable(0f).animateTo(1f, tween(ms.toInt(), easing = LinearEasing))
}
