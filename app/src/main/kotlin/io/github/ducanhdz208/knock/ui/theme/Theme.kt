package io.github.ducanhdz208.knock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.ducanhdz208.knock.R

/**
 * Colours by role. The app is neutral grey, with one accent: lamplight, the warm light that falls
 * through an open door. It marks what is open, running or about to happen, and nothing else.
 */
@Immutable
class Palette(
    val dark: Boolean,
    val ground: Color,
    val card: Color,
    val ink: Color,
    val secondary: Color,
    val faint: Color, // chevrons and other decoration, never text
    val rule: Color,
    val fill: Color,
    val pressed: Color,
    val track: Color,
    val lamp: Color, // the fill of a main button
    val onLamp: Color,
    val lampMark: Color, // rings, bars and switches
    val danger: Color,
    val glass: Color,
)

private val Light = Palette(
    dark = false,
    ground = Color(0xFFF2F2F7),
    card = Color.White,
    ink = Color(0xFF0B0B0C),
    secondary = Color(0xFF66666B),
    faint = Color(0xFFC4C4C7),
    rule = Color(0x1F000000),
    fill = Color(0x14787880),
    pressed = Color(0xFFE5E5EA),
    track = Color(0xFFE1E1E6),
    lamp = Color(0xFFFFB524),
    onLamp = Color(0xFF241500),
    lampMark = Color(0xFFF5A100),
    danger = Color(0xFFD70015),
    glass = Color(0x8CFAFAFA),
)

private val Dark = Palette(
    dark = true,
    ground = Color.Black,
    card = Color(0xFF1C1C1E),
    ink = Color.White,
    secondary = Color(0xFF98989F),
    faint = Color(0xFF5A5A5F),
    rule = Color(0x2BFFFFFF),
    fill = Color(0x3D787880),
    pressed = Color(0xFF3A3A3C),
    track = Color(0xFF323235),
    lamp = Color(0xFFFFB938),
    onLamp = Color(0xFF241500),
    lampMark = Color(0xFFFFB938),
    danger = Color(0xFFFF6961),
    glass = Color(0x8C1A1A1C),
)

val LocalPalette = staticCompositionLocalOf { Light }

@Composable
fun KnockTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides if (isSystemInDarkTheme()) Dark else Light, content = content)
}

@OptIn(ExperimentalTextApi::class)
private fun inter(vararg weights: Int, opticalSize: Float) = FontFamily(
    weights.map { weight ->
        Font(
            R.font.inter,
            FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("opsz", opticalSize),
            ),
        )
    },
)

private val TextFace = inter(400, 500, 600, opticalSize = 14f)
private val DisplayFace = inter(500, 600, 700, opticalSize = 32f)

private fun text(size: Int, leading: Int, weight: Int = 400, tracking: Double = -0.011) = TextStyle(
    fontFamily = TextFace, fontSize = size.sp, lineHeight = leading.sp, fontWeight = FontWeight(weight),
    letterSpacing = tracking.em,
)

private fun display(size: Int, leading: Int, weight: Int = 700) = TextStyle(
    fontFamily = DisplayFace, fontSize = size.sp, lineHeight = leading.sp, fontWeight = FontWeight(weight),
    letterSpacing = (-0.02).em,
)

/** Sizes and leading follow Apple's text styles, set in Inter. All of them grow with the phone's font size. */
object Type {
    val largeTitle = display(34, 41)
    val title = display(28, 34)
    val title2 = display(22, 28, 600)
    val title3 = display(20, 25, 600)
    val headline = text(17, 22, 600)
    val body = text(17, 22)
    val callout = text(16, 21)
    val subhead = text(15, 20)
    val subheadStrong = text(15, 20, 600)
    val footnote = text(13, 18, tracking = -0.004)
    val footnoteStrong = text(13, 18, 600, tracking = -0.004)
    val caption = text(12, 16, tracking = 0.0)
    val tab = text(11, 13, 600, tracking = 0.0)
    val wheel = text(23, 28).copy(fontFeatureSettings = "tnum")
    val timer = display(64, 70, 600).copy(fontFeatureSettings = "tnum")
}
