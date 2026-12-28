package io.github.ducanhdz208.knock.ui.parts

import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.shapes.Capsule
import io.github.ducanhdz208.knock.core.Tone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** OPENING is the moment in which the pupil turns into the way in. */
enum class Mood { WATCHING, LISTENING, THINKING, WAITING, HAPPY, OPENING, SHUT }

/**
 * How the lids lie. [upper] and [lower] say how much of the disc each one covers (0 to 1),
 * the curves bend their edges: positive opens the eye, negative closes it into a smile or a line.
 */
private class Pose(
    val upper: Float, val lower: Float, val upperCurve: Float = 0.2f, val lowerCurve: Float = 0.16f,
    val lookY: Float = 0f, val pupil: Float = 1f,
)

private fun pose(mood: Mood, tone: Tone): Pose {
    val droop = if (tone == Tone.DEADPAN) 0.13f else if (tone == Tone.DIRECT) 0.05f else 0f
    val curve = when (tone) {
        Tone.WARM -> 0.24f
        Tone.CHEEKY -> 0.17f
        Tone.DIRECT -> 0.08f
        Tone.DEADPAN -> 0.02f
    }
    return when (mood) {
        Mood.WATCHING -> if (tone == Tone.CHEEKY) Pose(0.23f, 0.15f, curve, -0.2f) else Pose(0.22f + droop, 0f, curve)
        Mood.LISTENING -> Pose(0.14f + droop, 0f, curve, lookY = 0.34f, pupil = 1.06f)
        Mood.THINKING -> Pose(0.34f + droop / 2, 0.16f, curve / 2, -0.2f, lookY = -0.06f, pupil = 0.94f)
        Mood.WAITING -> Pose(0.45f, 0f, 0f, lookY = 0.2f)
        Mood.HAPPY -> Pose(0.14f, 0.36f, 0.2f, -0.34f, lookY = -0.16f, pupil = 1.08f)
        Mood.OPENING -> Pose(0f, 0f, 0f)
        Mood.SHUT -> Pose(0.56f, 0.44f, -0.2f, 0.2f, lookY = 0.1f)
    }
}

private val White = arrayOf(0f to Color.White, 0.7f to Color(0xFFF7F6F4), 1f to Color(0xFFDCDAD6))
private val LidLight = Color(0xFF424248)
private val LidDark = Color(0xFF1F1F22)
private val RimLight = Color(0xFF4A4A51)
private val RimDark = Color(0xFF0C0C0E)
private val Pupil = Color(0xFF130D06)

/** True when the person has switched animations off in Android's settings. */
@Composable
fun reducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * The keeper, looking through the peephole: an eye with a lamplit iris and two lids, under a glass
 * dome in a dark rim.
 * Its mood says how things stand, and the words beside it always say the same.
 */
@Composable
fun KeeperEye(mood: Mood, tone: Tone, modifier: Modifier = Modifier) {
    val pose = pose(mood, tone)
    val still = reducedMotion()
    val settle = spring<Float>(dampingRatio = 0.62f, stiffness = 260f)
    val upper by animateFloatAsState(pose.upper, settle, label = "upper lid")
    val lower by animateFloatAsState(pose.lower, settle, label = "lower lid")
    val upperCurve by animateFloatAsState(pose.upperCurve, settle, label = "upper curve")
    val lowerCurve by animateFloatAsState(pose.lowerCurve, settle, label = "lower curve")
    val lookY by animateFloatAsState(pose.lookY, settle, label = "look")
    val pupil by animateFloatAsState(pose.pupil, settle, label = "pupil")

    // Small glances and blinks keep it alive while it watches.
    val glance = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val blink = remember { Animatable(0f) }
    LaunchedEffect(mood, still) {
        if (still || mood == Mood.SHUT || mood == Mood.THINKING || mood == Mood.OPENING) {
            launch { blink.animateTo(0f, tween(90)) }
            glance.animateTo(Offset.Zero, spring(1f, 900f))
            return@LaunchedEffect
        }
        launch {
            while (true) {
                delay(Random.nextLong(1200, 3600))
                val far = if (mood == Mood.WATCHING) 0.34f else 0.12f
                glance.animateTo(
                    Offset(Random.nextFloat() * 2 * far - far, (Random.nextFloat() * 2 - 1) * far * 0.5f),
                    spring(0.8f, 700f),
                )
            }
        }
        launch {
            while (true) {
                delay(Random.nextLong(2200, 5200))
                blink.animateTo(1f, tween(80, easing = LinearEasing))
                blink.animateTo(0f, tween(150))
            }
        }
    }
    val sway by if (mood == Mood.THINKING && !still) {
        rememberInfiniteTransition(label = "thinking").animateFloat(
            -0.42f, 0.42f, infiniteRepeatable(tween(620), RepeatMode.Reverse), label = "sway",
        )
    } else {
        remember { Animatable(0f) }.asState()
    }

    val palette = LocalPalette.current
    val inside = rememberLayerBackdrop()
    Box(modifier.aspectRatio(1f), Alignment.Center) {
        if (palette.glows) Canvas(Modifier.fillMaxSize()) {
            // The light behind the door shines past the rim.
            val reach = size.minDimension * 0.78f
            val light = palette.marks[palette.marks.size / 2]
            drawCircle(
                Brush.radialGradient(0.55f to light.copy(alpha = 0.5f), 0.75f to light.copy(alpha = 0.16f), 1f to light.copy(alpha = 0f), radius = reach),
                reach,
            )
        }
        Canvas(Modifier.fillMaxSize()) { drawCircle(Brush.verticalGradient(listOf(RimLight, RimDark))) }
        Canvas(Modifier.fillMaxSize(OPENING).clip(CircleShape).layerBackdrop(inside)) {
            drawEyeball(Offset(glance.value.x + sway, glance.value.y + lookY), pupil, palette.iris)
        }
        Box(
            Modifier.fillMaxSize(OPENING).drawBackdrop(
                backdrop = inside,
                shape = { Capsule() },
                effects = { lens(size.minDimension * 0.14f, size.minDimension * 0.18f, depthEffect = true) },
                highlight = null,
                shadow = null,
                innerShadow = { InnerShadow(radius = 10.dp, color = Color.Black.copy(alpha = 0.3f)) },
            ),
        )
        Canvas(Modifier.fillMaxSize(OPENING).clip(CircleShape)) {
            drawLids(
                light = palette.iris[1],
                upper = upper + (0.58f - upper) * blink.value,
                lower = lower + (0.42f - lower).coerceAtLeast(0f) * blink.value,
                upperCurve = upperCurve + (-0.1f - upperCurve) * blink.value,
                lowerCurve = lowerCurve + (0.1f - lowerCurve) * blink.value,
            )
        }
        // The shine of the dome, over eye and lids alike.
        Canvas(Modifier.fillMaxSize(OPENING).clip(CircleShape)) {
            drawCircle(
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.26f), 0.42f to Color.Transparent),
                radius = size.minDimension * 0.46f,
            )
        }
    }
}

private fun DrawScope.drawEyeball(look: Offset, pupilScale: Float, colours: List<Color>) {
    val r = size.minDimension / 2
    drawCircle(Brush.radialGradient(*White, center = center, radius = r))
    val iris = r * IRIS * pupilScale
    val at = center + Offset(look.x, look.y) * (r * 0.5f)
    drawCircle(Brush.radialGradient(0.45f to colours[0], 0.8f to colours[1], 1f to colours[2], center = at, radius = iris), iris, at)
    drawCircle(Pupil, iris * PUPIL_IN_IRIS, at)
    drawCircle(Color.White, iris * 0.19f, at + Offset(-iris * 0.36f, -iris * 0.4f))
    drawCircle(Color.White.copy(alpha = 0.55f), iris * 0.08f, at + Offset(iris * 0.34f, iris * 0.38f))
}

private fun DrawScope.drawLids(light: Color, upper: Float, lower: Float, upperCurve: Float, lowerCurve: Float) {
    val r = size.minDimension / 2
    // As the lids meet, what is left between them turns to lamplight.
    val shut = ((upper + lower - 0.8f) / 0.2f).coerceIn(0f, 1f)
    if (shut > 0f) drawCircle(light, r, alpha = shut)

    // A thin line of light stays between the lids, even when the eye is shut.
    val gap = r * 0.024f
    val upperEdge = size.height * upper - gap
    val lowerEdge = size.height * (1 - lower) + gap
    // A soft shadow under the upper lid, so that it lies on the eye.
    drawPath(
        edgePath(upperEdge + r * 0.05f, r * upperCurve, up = true), Color.Black.copy(alpha = 0.14f * (1 - shut)),
        style = Stroke(r * 0.12f),
    )
    val lid = Brush.verticalGradient(listOf(LidLight, LidDark))
    drawPath(lidPath(upperEdge, r * upperCurve, up = true), lid)
    if (lower > 0.01f) drawPath(lidPath(lowerEdge, r * lowerCurve, up = false), lid)
}

private fun DrawScope.edgePath(edge: Float, curve: Float, up: Boolean) = Path().apply {
    val bend = if (up) -curve else curve
    moveTo(-1f, edge - bend)
    quadraticTo(size.width / 2, edge + bend * 1.6f, size.width + 1f, edge - bend)
}

private fun DrawScope.lidPath(edge: Float, curve: Float, up: Boolean) = edgePath(edge, curve, up).apply {
    val far = if (up) -size.height else 2 * size.height
    lineTo(size.width + 1f, far)
    lineTo(-1f, far)
    close()
}

/** The opening in the rim, the iris in the opening, and the pupil in the iris, as parts of their radius. */
private const val OPENING = 0.9f
private const val IRIS = 0.5f
private const val PUPIL_IN_IRIS = 0.62f

/** The radius of the pupil, as a part of the radius of the whole eye. */
const val PUPIL = OPENING * IRIS * PUPIL_IN_IRIS
