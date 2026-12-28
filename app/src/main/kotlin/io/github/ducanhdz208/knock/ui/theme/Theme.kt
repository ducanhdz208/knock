package io.github.ducanhdz208.knock.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Look
import io.github.ducanhdz208.knock.knock

val LocalPalette = staticCompositionLocalOf { paletteOf(Look.LAMP, dark = false) }

/** In the look that the person chose, light or dark like the phone. */
@Composable
fun KnockTheme(content: @Composable () -> Unit) {
    val settings by LocalContext.current.knock.house.settings.state.collectAsState()
    CompositionLocalProvider(LocalPalette provides paletteOf(settings.look, isSystemInDarkTheme()), content = content)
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
