package io.github.ducanhdz208.knock.ui.focus

import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
import io.github.ducanhdz208.knock.ui.parts.LitArc
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MIN = 5
private const val MAX = 120
private const val STEP = 5

fun Modifier.aspect() = aspectRatio(1f)

/** Minutes on a ring, set by dragging a glass bead around it. Once around is two hours. */
@Composable
fun Dial(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val change by rememberUpdatedState(onChange)
    val value by rememberUpdatedState(minutes)
    var held by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (held) 1f else 0f, spring(0.7f, 420f), label = "press")
    val turn = remember { Animatable(minutes / MAX.toFloat()) }
    androidx.compose.runtime.LaunchedEffect(minutes) { turn.animateTo(minutes / MAX.toFloat(), spring(0.75f, 520f)) }

    val label = stringResource(R.string.focus_unit)
    val ring = rememberLayerBackdrop()
    Box(
        modifier.aspect()
            .semantics(mergeDescendants = true) {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(minutes.toFloat(), MIN.toFloat()..MAX.toFloat(), (MAX - MIN) / STEP - 1)
                setProgress { change((it / STEP).roundToInt().times(STEP).coerceIn(MIN, MAX)); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val middle = Offset(size.width / 2f, size.height / 2f)
                    // Only the ring takes the finger, so the page still scrolls from the middle.
                    val radius = hypot(down.position.x - middle.x, down.position.y - middle.y)
                    if (radius < size.width * 0.32f || radius > size.width * 0.56f) return@awaitEachGesture
                    down.consume()
                    held = true
                    fun follow(at: Offset) {
                        val angle = atan2(at.y - middle.y, at.x - middle.x) + PI / 2
                        val around = ((angle + 2 * PI) % (2 * PI) / (2 * PI)).toFloat()
                        var next = (around * MAX / STEP).roundToInt() * STEP
                        // Passing the top does not jump from two hours to nothing, or back.
                        if (abs(next - value) > MAX / 2) next = if (value > MAX / 2) MAX else MIN
                        next = next.coerceIn(MIN, MAX)
                        if (next != value) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            change(next)
                        }
                    }
                    follow(down.position)
                    drag(down.id) { it.consume(); follow(it.position) }
                    held = false
                }
            },
        Alignment.Center,
    ) {
        val lit: @Composable (Modifier) -> Unit = { place ->
            LitArc(26.dp, 9.dp, { turn.value }, place) { at, box ->
                drawArc(palette.track, 0f, 360f, false, at, box, style = Stroke(26.dp.toPx()))
                // A mark every quarter of an hour.
                for (i in 0 until 8) rotate(i * 45f) {
                    val top = (9 + 26 + 9).dp.toPx()
                    drawLine(palette.faint, Offset(center.x, top), Offset(center.x, top + 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        // What the bead sees through its glass has a ground of its own. The page's shines through what the person sees.
        if (palette.glows) {
            Box(Modifier.fillMaxSize().alpha(0f).layerBackdrop(ring).background(palette.ground)) { lit(Modifier.fillMaxSize()) }
            lit(Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().layerBackdrop(ring).background(palette.ground)) { lit(Modifier.fillMaxSize()) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$minutes", style = Type.timer)
            Text(stringResource(R.string.focus_unit), style = Type.subhead, color = palette.secondary)
        }
        // The bead: white at rest, clear glass while it is held.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val radius = size.width / 2 - 13.dp.toPx() - 9.dp.toPx()
                val angle = turn.value * 2 * PI - PI / 2
                translationX = (radius * cos(angle)).toFloat()
                translationY = (radius * sin(angle)).toFloat()
            },
            Alignment.Center,
        ) {
            Box(
                Modifier.size(36.dp).drawBackdrop(
                    ring, { Capsule() },
                    effects = {
                        blur(6.dp.toPx() * (1 - press))
                        lens(9.dp.toPx() * press, 16.dp.toPx() * press, chromaticAberration = true)
                    },
                    highlight = { Highlight.Ambient.copy(alpha = press) },
                    shadow = { Shadow(radius = 8.dp, color = Color.Black.copy(alpha = 0.16f)) },
                    innerShadow = { InnerShadow(radius = 5.dp * press, alpha = press) },
                    layerBlock = { val s = 1f + 0.42f * press; scaleX = s; scaleY = s },
                    onDrawSurface = { drawRect(Color.White.copy(alpha = 1f - press)) },
                ),
            )
        }
    }
}
