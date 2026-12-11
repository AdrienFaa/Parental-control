package eu.parentalcontrol.parent.ui.motion

import android.os.Build
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import eu.parentalcontrol.core.ui.AppColors
import eu.parentalcontrol.core.ui.AppType
import eu.parentalcontrol.core.ui.TabItem
import eu.parentalcontrol.core.ui.ThinDivider

/** Temps écoulé depuis l'apparition, image par image (s'arrête quand l'élément quitte l'écran). */
@Composable
private fun rememberClockMillis(running: Boolean, frozenAtMs: Long?, stopAfterMs: Long = Long.MAX_VALUE): Long {
    var elapsed by remember { mutableLongStateOf(frozenAtMs ?: 0L) }
    if (frozenAtMs == null && running) {
        LaunchedEffect(Unit) {
            val start = withInfiniteAnimationFrameMillis { it }
            // S'arrête une fois l'effet fini (point « non lu ») : plus aucune image demandée.
            while (elapsed < stopAfterMs) withInfiniteAnimationFrameMillis { elapsed = it - start }
        }
    }
    return frozenAtMs ?: elapsed
}

private fun DrawScope.drawDrops(rhythm: DropWave.Rhythm, timeMs: Long, center: Offset, maxDiameterPx: Float) {
    DropWave.frames(rhythm, timeMs) { Motion.Drop.transform(it) }.forEach { frame ->
        if (frame == null || frame.scale <= 0f) return@forEach
        // Multiplier : là où deux gouttes se croisent, la plus foncée l'emporte, sans trait de séparation.
        drawCircle(Color(frame.argb), radius = maxDiameterPx / 2f * frame.scale, center = center, blendMode = BlendMode.Multiply)
    }
}

/**
 * Gouttes pleines qui naissent en [centerX] (fraction de la largeur), [centerY] (depuis le haut) et s'étendent
 * jusqu'à [diameter]. Dessinées sous le contenu. [frozenAtMs] fige l'image (captures d'écran).
 */
@Composable
fun Droplets(
    rhythm: DropWave.Rhythm,
    diameter: Dp,
    modifier: Modifier = Modifier,
    centerX: Float = 0.5f,
    centerY: Dp? = null,
    frozenAtMs: Long? = null,
) {
    if (LocalReducedMotion.current) return
    val time = rememberClockMillis(running = true, frozenAtMs = frozenAtMs)
    Canvas(modifier.clearAndSetSemantics {}) {
        val center = Offset(size.width * centerX, centerY?.toPx() ?: (size.height / 2f))
        drawDrops(rhythm, time, center, diameter.toPx())
    }
}

/** 32 dp : la goutte s'arrête avant le texte de l'alerte (14 dp à droite du point). Choix d'Adrien du 11/12. */
private val UNREAD_DROP_DIAMETER = 32.dp

/** Point « non lu » : turquoise, il émet deux petites gouttes pleines (trois fois), puis s'éteint en gris une fois lu. */
@Composable
fun UnreadDot(unread: Boolean, modifier: Modifier = Modifier, drops: Boolean = true, frozenAtMs: Long? = null) {
    val reduced = LocalReducedMotion.current
    val color by animateColorAsState(if (unread) AppColors.Accent else AppColors.Line, tween(if (reduced) 0 else 600), label = "dot")
    val time = if (unread && drops && !reduced) {
        rememberClockMillis(running = true, frozenAtMs = frozenAtMs, stopAfterMs = DropWave.UnreadDot.endMs)
    } else {
        -1L
    }
    Box(
        modifier
            .size(10.dp)
            .drawBehind {
                if (time >= 0) drawDrops(DropWave.UnreadDot, time, center, UNREAD_DROP_DIAMETER.toPx())
            }
            .background(color, CircleShape),
    )
}

/** Numéro d'aide : chaque chiffre monte à sa place, l'un après l'autre. Lu d'un bloc par les lecteurs d'écran. */
@Composable
fun DigitRoll(text: String, style: TextStyle, startMs: Int = 450) {
    val reduced = LocalReducedMotion.current
    // Un Text par chiffre perd l'espacement des lettres du style : on le remet en marge entre les chiffres.
    val spacing = with(LocalDensity.current) {
        val ls = style.letterSpacing
        when {
            ls.isEm -> (style.fontSize.toPx() * ls.value).toDp()
            ls.isSp -> ls.toDp()
            else -> 0.dp
        }
    }
    Row(Modifier.clipToBounds().clearAndSetSemantics { contentDescription = text }, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        text.forEachIndexed { i, c ->
            val progress = remember { Animatable(if (reduced) 1f else 0f) }
            if (!reduced) {
                LaunchedEffect(Unit) {
                    frameDelay((startMs + i * 90).toLong())
                    progress.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
                }
            }
            Text(
                c.toString(),
                style = style,
                modifier = Modifier.graphicsLayer {
                    alpha = progress.value.coerceIn(0f, 1f)
                    translationY = (1f - progress.value) * size.height * 1.1f
                },
            )
        }
    }
}

/** Trait turquoise qui se dessine de gauche à droite sur le bord haut d'un encadré arrondi. */
fun Modifier.sweepTopLine(delayMs: Int = 500, corner: Dp = 16.dp): Modifier = composed {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    if (!reduced) LaunchedEffect(Unit) { frameDelay(delayMs.toLong()); progress.animateTo(1f, tween(700, easing = Motion.Enter)) }
    Modifier
        .clip(RoundedCornerShape(corner))
        .drawWithContent {
            drawContent()
            val stroke = 1.5.dp.toPx()
            drawLine(AppColors.Accent, Offset(0f, stroke / 2), Offset(size.width * progress.value, stroke / 2), stroke)
        }
}

/** Message affiché : il passe du flou au net (Android 12 et plus ; avant, simple fondu). */
fun Modifier.unblur(delayMs: Int = 150): Modifier = composed {
    if (LocalReducedMotion.current) return@composed Modifier
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { frameDelay(delayMs.toLong()); progress.animateTo(1f, tween(700)) }
    val blurred = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur((9f * (1f - progress.value)).dp) else Modifier
    blurred.graphicsLayer { alpha = progress.value }
}

/** Titre de section : petites capitales, puis la ligne fine qui se dessine. Même rendu final que SectionHeader. */
@Composable
fun SweepSectionHeader(text: String, delayMs: Int = 100) {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    if (!reduced) LaunchedEffect(Unit) { frameDelay(delayMs.toLong()); progress.animateTo(1f, tween(700, easing = Motion.Enter)) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text.uppercase(), style = AppType.Section, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.weight(1f).height(1.dp).drawBehind {
                drawRect(AppColors.SectionLine, size = size.copy(width = size.width * progress.value))
            },
        )
    }
}

data class ChipItem(val label: String, val selected: Boolean, val onClick: () -> Unit)

/**
 * Pastilles exclusives (filtre Toutes / À lire). Même rendu que ChoiceChip, mais le fond turquoise pâle
 * glisse d'une pastille à l'autre avec un léger rebond.
 */
@Composable
fun SlidingChips(items: List<ChipItem>, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val bounds = remember { mutableStateMapOf<Int, Pair<Dp, Dp>>() }
    val selected = items.indexOfFirst { it.selected }
    val target = bounds[selected]
    val bouncy = spring<Dp>(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
    val x by animateDpAsState(target?.first ?: 0.dp, if (reduced) tween(0) else bouncy, label = "chipX")
    val w by animateDpAsState(target?.second ?: 0.dp, if (reduced) tween(0) else bouncy, label = "chipW")
    val shape = RoundedCornerShape(22.dp)
    Box(modifier) {
        if (target != null) {
            Box(
                Modifier
                    .offset(x = x)
                    .width(w)
                    .height(44.dp)
                    .background(AppColors.AccentPale, shape)
                    .border(1.dp, AppColors.Accent, shape),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEachIndexed { i, item ->
                val border by animateColorAsState(
                    if (item.selected) Color.Transparent else AppColors.Line,
                    tween(if (reduced) 0 else 250),
                    label = "chipBorder",
                )
                Box(
                    Modifier
                        .onGloballyPositioned {
                            with(density) { bounds[i] = it.positionInParent().x.toDp() to it.size.width.toDp() }
                        }
                        .heightIn(min = 44.dp)
                        .border(1.dp, border, shape)
                        .pressScale()
                        .selectable(selected = item.selected, role = Role.RadioButton, onClick = item.onClick)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(item.label, style = AppType.Body.copy(color = AppColors.Ink)) }
            }
        }
    }
}

/** Barre d'onglets du bas : même rendu que BottomTabs, le trait turquoise glisse vers l'onglet choisi. */
@Composable
fun SlidingBottomTabs(items: List<TabItem>) {
    val reduced = LocalReducedMotion.current
    val density = LocalDensity.current
    val selected = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    // Emplacement du trait dans chaque colonne, mesuré (x, y) par rapport à la barre.
    var origin by remember { mutableStateOf(Offset.Zero) }
    val slots = remember { mutableStateMapOf<Int, Offset>() }
    val slot = slots[selected]?.let { it - origin }
    val spec = if (reduced) tween<Dp>(0) else spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
    val x by animateDpAsState(with(density) { (slot?.x ?: 0f).toDp() }, spec, label = "tab")
    Column(Modifier.fillMaxWidth().background(AppColors.Background)) {
        ThinDivider()
        Box(Modifier.fillMaxWidth().onGloballyPositioned { origin = it.positionInRoot() }) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                items.forEachIndexed { i, item ->
                    val color by animateColorAsState(if (item.selected) AppColors.Ink else AppColors.InkMuted, tween(if (reduced) 0 else 250), label = "tabColor")
                    Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .selectable(selected = item.selected, role = Role.Tab, onClick = item.onClick),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Image(item.icon, contentDescription = null, colorFilter = ColorFilter.tint(color), modifier = Modifier.size(24.dp))
                        Text(item.label, style = AppType.Small.copy(color = color))
                        Box(
                            Modifier.padding(top = 4.dp).width(24.dp).height(2.dp)
                                .onGloballyPositioned { slots[i] = it.positionInRoot() },
                        )
                    }
                }
            }
            if (slot != null) {
                Box(
                    Modifier
                        .offset(x = x, y = with(density) { slot.y.toDp() })
                        .width(24.dp)
                        .height(2.dp)
                        .background(AppColors.Accent),
                )
            }
        }
    }
}

/** Encadré qui se déroule vers le bas (confirmation « Voir le message »). */
@Composable
fun unfold(): EnterTransition =
    if (LocalReducedMotion.current) EnterTransition.None
    else expandVertically(tween(380, easing = Motion.Enter), expandFrom = Alignment.Top) + fadeIn(tween(380))

@Composable
fun fold(): ExitTransition =
    if (LocalReducedMotion.current) ExitTransition.None
    else shrinkVertically(tween(240, easing = Motion.Enter), shrinkTowards = Alignment.Top) + fadeOut(tween(180))

/** Grand titre de l'accueil : un seul texte (même mise en page que ScreenTitle), les mots apparaissent l'un après l'autre. */
@Composable
fun WordByWordTitle(text: String, startMs: Int, stepMs: Int) {
    val reduced = LocalReducedMotion.current
    val words = remember(text) { text.split(' ') }
    val progress = remember(text) { words.map { Animatable(if (reduced) 1f else 0f) } }
    if (!reduced) {
        progress.forEachIndexed { i, a ->
            LaunchedEffect(text, i) {
                frameDelay((startMs + i * stepMs).toLong())
                a.animateTo(1f, tween(Motion.ENTER_MS, easing = Motion.Enter))
            }
        }
    }
    val ink = AppType.Display.color
    val annotated = buildAnnotatedString {
        words.forEachIndexed { i, w ->
            withStyle(SpanStyle(color = ink.copy(alpha = ink.alpha * progress[i].value))) { append(w) }
            if (i < words.lastIndex) append(' ')
        }
    }
    Text(annotated, style = AppType.Display, modifier = Modifier.semantics { heading() })
}
