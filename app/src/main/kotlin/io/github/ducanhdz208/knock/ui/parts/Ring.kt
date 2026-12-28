package io.github.ducanhdz208.knock.ui.parts

import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A ring that shows how much is left, clockwise from the top. */
@Composable
fun Ring(
    left: () -> Float, modifier: Modifier = Modifier, width: Dp = 5.dp,
    track: Color = LocalPalette.current.track,
) {
    Box(modifier) {
        LitArc(width, 0.dp, { left().coerceIn(0f, 1f) }, Modifier.matchParentSize()) { at, box ->
            drawArc(track, 0f, 360f, false, at, box, style = Stroke(width.toPx()))
        }
    }
}

/**
 * The lit part of a ring that lies [inset] from the edge, over whatever [below] draws.
 * In a look that glows, its light spills over the edges.
 */
@Composable
fun LitArc(
    width: Dp, inset: Dp, share: () -> Float, modifier: Modifier = Modifier, below: DrawScope.(at: Offset, box: Size) -> Unit,
) {
    val palette = LocalPalette.current
    fun DrawScope.place(draw: DrawScope.(at: Offset, box: Size) -> Unit) {
        val edge = inset.toPx() + width.toPx() / 2
        draw(Offset(edge, edge), Size(size.width - 2 * edge, size.height - 2 * edge))
    }
    fun DrawScope.arc(alpha: Float) = place { at, box ->
        val sweep = 360f * share()
        if (sweep > 0.5f) drawArc(palette.markBrush, -90f, sweep, false, at, box, alpha, Stroke(width.toPx(), cap = StrokeCap.Round))
    }
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) { place(below) }
        if (palette.glows) {
            Canvas(Modifier.matchParentSize().blur(width * 0.7f + 3.dp, BlurredEdgeTreatment.Unbounded)) { arc(0.75f) }
        }
        Canvas(Modifier.matchParentSize()) { arc(1f) }
    }
}

private val Grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun rememberAppIcon(packageName: String): ImageBitmap? {
    val apps = LocalContext.current.knock.apps
    var icon by remember(packageName) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(packageName) { icon = withContext(Dispatchers.Default) { apps.icon(packageName) } }
    return icon
}

@Composable
fun rememberAppName(packageName: String): String {
    val apps = LocalContext.current.knock.apps
    return remember(packageName) { apps.name(packageName) }
}

/** An app's icon, cut to a circle. Grey when its door is shut. */
@Composable
fun AppIcon(packageName: String, size: Dp, modifier: Modifier = Modifier, grey: Boolean = false) {
    val icon = rememberAppIcon(packageName)
    val base = modifier.size(size).clip(CircleShape)
    if (icon == null) Box(base.background(LocalPalette.current.fill))
    else Image(icon, null, base.alpha(if (grey) 0.5f else 1f), colorFilter = if (grey) Grey else null)
}

/** An app's icon with a ring around it: a door seen from the hallway. */
@Composable
fun RingedIcon(packageName: String, size: Dp, left: () -> Float, modifier: Modifier = Modifier, shut: Boolean = false) {
    Box(modifier.size(size), Alignment.Center) {
        Ring(left, Modifier.fillMaxSize(), width = size * 0.058f)
        AppIcon(packageName, size * 0.74f, Modifier.padding(0.dp), grey = shut)
    }
}
