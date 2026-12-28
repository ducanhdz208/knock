package io.github.ducanhdz208.knock.ui.theme

import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import io.github.ducanhdz208.knock.core.Look

/**
 * Colours by role. Whatever the [Look], the app is quiet, with one accent: the light that falls
 * through an open door. It marks what is open, running or about to happen, and nothing else.
 * PaletteTest checks that every text can be read.
 */
@Immutable
class Palette(
    val dark: Boolean,
    val ground: Color,
    val card: Color, // lets the glow behind it through, where there is one
    val ink: Color,
    val secondary: Color,
    val faint: Color, // chevrons and other decoration, never text
    val rule: Color,
    val fill: Color,
    val pressed: Color,
    val track: Color,
    val lamps: List<Color>, // the fill of a main button, from left to right
    val onLamp: Color,
    val lampMark: Color, // switches and sliders
    val marks: List<Color>, // rings and bars
    val iris: List<Color>, // the keeper's, from the pupil outwards
    val danger: Color,
    val glass: Color,
    val glow: List<Color> = emptyList(), // the lights behind a page: top left, top right, bottom
) {
    /** The same colour where nothing may shine through. */
    val cardSolid: Color = card.copy(alpha = 1f)
    val sheet: Color = if (dark) cardSolid else ground

    /** What the ground looks like at the top of a page, on the whole. */
    val sky: Color = if (glow.isEmpty()) ground else lerp(glow[0], glow[1], 0.5f).let { it.copy(alpha = it.alpha * 0.55f) }.compositeOver(ground)

    val glows: Boolean get() = glow.isNotEmpty()
    val lampBrush: Brush = if (lamps.size == 1) SolidColor(lamps[0]) else Brush.horizontalGradient(lamps)
    val markBrush: Brush = if (marks.size == 1) SolidColor(marks[0]) else Brush.linearGradient(marks)
    val barBrush: Brush = if (marks.size == 1) SolidColor(marks[0]) else Brush.verticalGradient(marks.reversed())
}

/** The ground of a page, with the lights of the look behind everything. */
fun Modifier.ground(palette: Palette): Modifier = drawBehind {
    drawRect(palette.ground)
    if (!palette.glows) return@drawBehind
    fun light(color: Color, x: Float, y: Float, reach: Float) {
        val at = Offset(size.width * x, size.height * y)
        val radius = size.width * reach
        // Falls off softly, or the edge of the light would show.
        drawRect(
            Brush.radialGradient(
                0f to color, 0.35f to color.copy(alpha = color.alpha * 0.55f), 0.7f to color.copy(alpha = color.alpha * 0.14f),
                1f to color.copy(alpha = 0f), center = at, radius = radius,
            ),
        )
    }
    light(palette.glow[0], 0f, 0f, 1.15f)
    light(palette.glow[1], 1.05f, 0.16f, 1.05f)
    light(palette.glow[2], 0.5f, 1.04f, 1.1f)
}

fun paletteOf(look: Look, dark: Boolean): Palette = when (look) {
    Look.LAMP -> if (dark) LampDark else LampLight
    Look.DUSK -> if (dark) DuskDark else DuskLight
    Look.SEA -> if (dark) SeaDark else SeaLight
    Look.AURORA -> if (dark) AuroraDark else AuroraLight
}

private val AmberIris = listOf(Color(0xFFFFD070), Color(0xFFFFB02E), Color(0xFFE58A00))

private val LampLight = Palette(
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
    lamps = listOf(Color(0xFFFFB524)),
    onLamp = Color(0xFF241500),
    lampMark = Color(0xFFF5A100),
    marks = listOf(Color(0xFFF5A100)),
    iris = AmberIris,
    danger = Color(0xFFD70015),
    glass = Color(0x8CFAFAFA),
)

private val LampDark = Palette(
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
    lamps = listOf(Color(0xFFFFB938)),
    onLamp = Color(0xFF241500),
    lampMark = Color(0xFFFFB938),
    marks = listOf(Color(0xFFFFB938)),
    iris = AmberIris,
    danger = Color(0xFFFF6961),
    glass = Color(0x8C1A1A1C),
)

private val DuskLamps = listOf(Color(0xFF7C3AED), Color(0xFFC0268F), Color(0xFFE11D48))
private val DuskIris = listOf(Color(0xFFFF8FB4), Color(0xFFE9358C), Color(0xFF7430E0))

private val DuskLight = Palette(
    dark = false,
    ground = Color(0xFFF9F4FB),
    card = Color(0xC7FFFFFF),
    ink = Color(0xFF140A1A),
    secondary = Color(0xFF62566C),
    faint = Color(0xFFC9BDD2),
    rule = Color(0x1F1A0026),
    fill = Color(0x147A4B96),
    pressed = Color(0xFFECE0F1),
    track = Color(0xFFE7DBED),
    lamps = DuskLamps,
    onLamp = Color.White,
    lampMark = Color(0xFFCB2A86),
    marks = listOf(Color(0xFF7C3AED), Color(0xFFD9268A), Color(0xFFE11D48)),
    iris = DuskIris,
    danger = Color(0xFFC20013),
    glass = Color(0x8CFDF8FF),
    glow = listOf(Color(0x47A855F7), Color(0x40FF4D8D), Color(0x33FF7A59)),
)

private val DuskDark = Palette(
    dark = true,
    ground = Color(0xFF0A0612),
    card = Color(0xC71E1628),
    ink = Color.White,
    secondary = Color(0xFFB3A8C2),
    faint = Color(0xFF6A5E7C),
    rule = Color(0x2BFFFFFF),
    fill = Color(0x3D9C84BC),
    pressed = Color(0xFF3B2E4C),
    track = Color(0xFF372B45),
    lamps = DuskLamps,
    onLamp = Color.White,
    lampMark = Color(0xFFE8408F),
    marks = listOf(Color(0xFFA855F7), Color(0xFFF0479A), Color(0xFFFF5468)),
    iris = DuskIris,
    danger = Color(0xFFFF7A72),
    glass = Color(0x8C1A1222),
    glow = listOf(Color(0x807C3AED), Color(0x61E11D6A), Color(0x47FF4D4D)),
)

private val SeaLamps = listOf(Color(0xFF38BDF8), Color(0xFF22D3EE))
private val SeaIris = listOf(Color(0xFF9BE8FF), Color(0xFF2FB4F0), Color(0xFF1D56D8))

private val SeaLight = Palette(
    dark = false,
    ground = Color(0xFFF1F6FB),
    card = Color(0xC7FFFFFF),
    ink = Color(0xFF06111C),
    secondary = Color(0xFF50606F),
    faint = Color(0xFFB9C6D3),
    rule = Color(0x1F001526),
    fill = Color(0x144B7096),
    pressed = Color(0xFFDFE9F2),
    track = Color(0xFFD9E4EE),
    lamps = SeaLamps,
    onLamp = Color(0xFF03202C),
    lampMark = Color(0xFF0284C7),
    marks = listOf(Color(0xFF2563EB), Color(0xFF0891B2)),
    iris = SeaIris,
    danger = Color(0xFFC20013),
    glass = Color(0x8CF8FCFF),
    glow = listOf(Color(0x3D3B82F6), Color(0x4222D3EE), Color(0x2E818CF8)),
)

private val SeaDark = Palette(
    dark = true,
    ground = Color(0xFF040A14),
    card = Color(0xC7111C2B),
    ink = Color.White,
    secondary = Color(0xFFA0AFC1),
    faint = Color(0xFF56667B),
    rule = Color(0x2BFFFFFF),
    fill = Color(0x3D7896BC),
    pressed = Color(0xFF26374D),
    track = Color(0xFF233246),
    lamps = SeaLamps,
    onLamp = Color(0xFF03202C),
    lampMark = Color(0xFF38BDF8),
    marks = listOf(Color(0xFF4C8DF8), Color(0xFF22D3EE)),
    iris = SeaIris,
    danger = Color(0xFFFF7A72),
    glass = Color(0x8C0F1824),
    glow = listOf(Color(0x732563EB), Color(0x4D06B6D4), Color(0x404F46E5)),
)

private val AuroraLamps = listOf(Color(0xFF34D399), Color(0xFF2DD4BF), Color(0xFF5CC8F5))
private val AuroraIris = listOf(Color(0xFFA7F5D0), Color(0xFF2CC98F), Color(0xFF5B4BE0))

private val AuroraLight = Palette(
    dark = false,
    ground = Color(0xFFF0F8F5),
    card = Color(0xC7FFFFFF),
    ink = Color(0xFF04140F),
    secondary = Color(0xFF4C6059),
    faint = Color(0xFFB6CAC2),
    rule = Color(0x1F00261A),
    fill = Color(0x144B967A),
    pressed = Color(0xFFDDECE6),
    track = Color(0xFFD7E7E0),
    lamps = AuroraLamps,
    onLamp = Color(0xFF03241B),
    lampMark = Color(0xFF059669),
    marks = listOf(Color(0xFF059669), Color(0xFF0891B2)),
    iris = AuroraIris,
    danger = Color(0xFFC20013),
    glass = Color(0x8CF8FFFC),
    glow = listOf(Color(0x4734D399), Color(0x38A78BFA), Color(0x3367E8F9)),
)

private val AuroraDark = Palette(
    dark = true,
    ground = Color(0xFF040F0C),
    card = Color(0xC710211C),
    ink = Color.White,
    secondary = Color(0xFFACC1BA),
    faint = Color(0xFF557068),
    rule = Color(0x2BFFFFFF),
    fill = Color(0x3D78BCA4),
    pressed = Color(0xFF223F36),
    track = Color(0xFF203831),
    lamps = AuroraLamps,
    onLamp = Color(0xFF03241B),
    lampMark = Color(0xFF34D399),
    marks = listOf(Color(0xFF34D399), Color(0xFF38C6E8)),
    iris = AuroraIris,
    danger = Color(0xFFFF7A72),
    glass = Color(0x8C0E1C18),
    glow = listOf(Color(0x6610B981), Color(0x596D5BF0), Color(0x3322D3EE)),
)
