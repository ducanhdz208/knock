package io.github.ducanhdz208.knock.ui.parts

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** The radius of the cylinder, in rows. */
private const val RADIUS = 2.5f

/** How far a flick carries: a wheel at ten rows a second goes on for four. */
private const val FRICTION = 2.5f
private const val FASTEST = 70f

/** Where one wheel stands. An [endless] one starts over after its last value. */
class WheelState(private val scope: CoroutineScope, val count: Int, start: Int, val endless: Boolean) {

    /** In rows. On an endless wheel this runs on past the last value, in both directions. */
    internal var place by mutableFloatStateOf(start.toFloat())
        private set

    /** The value in the middle or, when the wheel was sent somewhere, the one it is on its way to. */
    var value by mutableIntStateOf(start)
        private set
    internal var rolling by mutableStateOf(false)
        private set
    internal var held by mutableStateOf(false)
        private set
    private var motion: Job? = null

    /** Sends the wheel to [value], the short way around. */
    fun turnTo(value: Int) {
        this.value = value
        move(if (endless) nearestTurn(place, value, count) else value.toFloat(), spring(0.92f, 170f), 0f, null)
    }

    internal fun hold() {
        motion?.cancel()
        held = true
    }

    internal fun drag(rows: Float, onValue: () -> Unit) {
        val beyond = !endless && (place < 0 || place > count - 1)
        place += if (beyond) rows * 0.3f else rows
        take(onValue)
    }

    /** Rolls out from the speed of the finger and comes to rest exactly on a value. */
    internal fun letGo(rowsPerSecond: Float, onValue: () -> Unit) {
        held = false
        val speed = rowsPerSecond.coerceIn(-FASTEST, FASTEST)
        val goal = goal(place + speed / FRICTION)
        val way = goal - place
        if (abs(way) >= 2 && way * speed > 0) {
            // A cubic curve starts three times as fast as it runs on average. This much time makes
            // it start at the speed that the finger had.
            val seconds = 3 * way / speed
            move(goal, tween((seconds * 1000).roundToInt(), easing = { 1 - (1 - it).pow(3) }), 0f, onValue)
        } else {
            move(goal, spring(1f, 300f), speed, onValue)
        }
    }

    internal fun roll(rows: Int, onValue: () -> Unit) = move(goal(place + rows), spring(1f, 220f), 0f, onValue)

    private fun goal(at: Float): Float {
        val row = at.roundToInt()
        return (if (endless) row else row.coerceIn(0, count - 1)).toFloat()
    }

    /** [onValue] is null when no hand turns the wheel: then its value is known from the start. */
    private fun move(goal: Float, spec: AnimationSpec<Float>, speed: Float, onValue: (() -> Unit)?) {
        motion?.cancel()
        motion = scope.launch {
            rolling = true
            try {
                animate(place, goal, speed, spec) { at, _ ->
                    place = at
                    if (onValue != null) take(onValue)
                }
            } finally {
                rolling = false
            }
        }
    }

    /** Makes the value in the middle the one that counts, and tells if it is another than before. */
    private fun take(onValue: () -> Unit) {
        val row = place.roundToInt()
        val now = if (endless) row.mod(count) else row.coerceIn(0, count - 1)
        if (now != value) {
            value = now
            onValue()
        }
    }
}

/** The turn closest to [place] at which an endless wheel with [count] values shows [value]. */
internal fun nearestTurn(place: Float, value: Int, count: Int): Float =
    value + ((place - value) / count).roundToInt() * count.toFloat()

@Composable
fun rememberWheelState(count: Int, start: Int, endless: Boolean = true): WheelState {
    val scope = rememberCoroutineScope()
    return remember(count, endless) { WheelState(scope, count, start, endless) }
}

@Composable
private fun rowHeight(): Dp = with(LocalDensity.current) { Type.wheel.lineHeight.toDp() } + 8.dp

/** The frame for some wheels. The bar over the values that count turns to glass while one of them turns. */
@Composable
fun Wheels(vararg wheels: WheelState, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val palette = LocalPalette.current
    val glass by animateFloatAsState(if (wheels.any { it.held || it.rolling }) 1f else 0f, spring(1f, 260f), label = "glass")
    val numbers = rememberLayerBackdrop()
    val row = rowHeight()
    Box(modifier.fillMaxWidth().height(row * 2 * RADIUS), Alignment.Center) {
        Box(Modifier.fillMaxSize().layerBackdrop(numbers).background(palette.cardSolid), Alignment.Center) {
            Row(
                Modifier.width(96.dp * wheels.size).fillMaxHeight(), Arrangement.Center, Alignment.CenterVertically, content = content,
            )
        }
        // It takes no touches, so the wheels turn under it.
        Box(
            Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(row * 1.16f).drawBackdrop(
                numbers, { Capsule() },
                effects = { lens(9.dp.toPx() * glass, 14.dp.toPx() * glass, chromaticAberration = true) },
                highlight = { Highlight.Ambient.copy(alpha = glass) },
                shadow = { Shadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.12f), alpha = glass) },
                innerShadow = { InnerShadow(radius = 5.dp * glass, alpha = 0.6f * glass) },
                layerBlock = { scaleX = 1 + 0.02f * glass; scaleY = 1 + 0.12f * glass },
                onDrawSurface = { drawRect(palette.fill, alpha = 1 - 0.6f * glass) },
            ),
        )
    }
}

/**
 * One wheel of values on a cylinder. It turns with the finger, rolls on after a flick, ticks at
 * every value, and goes to a value that is tapped. [onTurn] is called when the hand has turned it.
 */
@Composable
fun RowScope.Wheel(state: WheelState, name: String, values: List<String>, onTurn: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val turned by rememberUpdatedState(onTurn)
    val tick = remember {
        {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            turned()
        }
    }
    val row = with(LocalDensity.current) { rowHeight().toPx() }
    val measurer = rememberTextMeasurer(values.size)
    val texts = remember(values, row) { values.map { measurer.measure(it, Type.wheel) } }

    Canvas(
        Modifier.weight(1f).fillMaxHeight()
            .semantics {
                contentDescription = name
                stateDescription = values[state.value]
                progressBarRangeInfo =
                    ProgressBarRangeInfo(state.value.toFloat(), 0f..(values.size - 1).toFloat(), values.size - 2)
                setProgress { state.turnTo(it.roundToInt().coerceIn(values.indices)); turned(); true }
            }
            .pointerInput(row) {
                detectTapGestures { at ->
                    val angle = asin(((at.y - size.height / 2f) / (row * RADIUS)).coerceIn(-1f, 1f))
                    state.roll((angle * RADIUS).roundToInt(), tick)
                }
            }
            .draggable(
                rememberDraggableState { state.drag(-it / row, tick) }, Orientation.Vertical,
                startDragImmediately = state.rolling, // a finger on a rolling wheel stops it
                onDragStarted = { state.hold() },
                onDragStopped = { velocity -> state.letGo(-velocity / row, tick) },
            ),
    ) {
        val reach = (PI / 2 * RADIUS).toFloat()
        for (i in ceil(state.place - reach).toInt()..floor(state.place + reach).toInt()) {
            if (!state.endless && i !in values.indices) continue
            val away = i - state.place
            val angle = away / RADIUS
            val flat = cos(angle)
            if (flat < 0.08f) continue
            val text = texts[i.mod(values.size)]
            val (width, height) = text.size
            val near = (1 - abs(away)).coerceIn(0f, 1f)
            val grown = (1 + 0.12f * near) / (1 + 0.3f * (1 - flat)) // larger in the middle, smaller where it is farther off
            withTransform({
                translate((size.width - width) / 2f, size.height / 2f + row * RADIUS * sin(angle) - height / 2f)
                scale(grown, grown * flat, Offset(width / 2f, height / 2f))
            }) { drawText(text, lerp(palette.secondary, palette.ink, near), alpha = flat.pow(1.5f)) }
        }
    }
}
