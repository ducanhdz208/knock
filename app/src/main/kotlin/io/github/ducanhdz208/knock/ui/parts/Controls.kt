package io.github.ducanhdz208.knock.ui.parts

import io.github.ducanhdz208.knock.ui.theme.ground
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.shapes.Capsule
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.ui.glass.LiquidButton
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type

/** A tap on something small and round, without a highlight of its own. */
fun Modifier.clickableRound(enabled: Boolean = true, label: String, onClick: () -> Unit): Modifier =
    semantics { contentDescription = label }
        .clickable(interactionSource = null, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)

/** What lies behind the glass thumb of a switch or slider that sits on a card. */
@Composable
fun rememberCardBackdrop(color: Color = LocalPalette.current.cardSolid): Backdrop = rememberCanvasBackdrop { drawRect(color) }

/** Two to four choices in one capsule. */
@Composable
fun Segments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) =
    Segments(labels.size, selected, onSelect, modifier) { index ->
        Text(
            labels[index], Modifier.padding(horizontal = 6.dp),
            if (index == selected) Type.footnoteStrong else Type.footnote, maxLines = 1, align = TextAlign.Center,
        )
    }

@Composable
fun Segments(
    count: Int, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, height: Dp = 44.dp,
    label: @Composable (Int) -> Unit,
) {
    val palette = LocalPalette.current
    BoxWithConstraints(
        modifier.fillMaxWidth().height(height).clip(Capsule()).background(palette.fill).padding(3.dp),
    ) {
        val width = maxWidth / count
        val at by animateDpAsState(width * selected, spring(0.82f, 520f), label = "segment")
        Box(
            Modifier.offset(x = at).size(width, height - 6.dp).shadow(3.dp, Capsule(), ambientColor = Color(0x40000000))
                .clip(Capsule()).background(if (!palette.dark) Color.White else if (palette.glows) palette.faint else Color(0xFF636366)),
        )
        Row(Modifier.fillMaxSize().selectableGroup()) {
            repeat(count) { index ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().selectable(
                        index == selected, interactionSource = null, indication = null, role = Role.RadioButton,
                    ) { onSelect(index) },
                    Alignment.Center,
                ) { label(index) }
            }
        }
    }
}

/** Blurs and fades what scrolls up under the status bar and the floating buttons. */
@Composable
fun TopEdge(backdrop: Backdrop, modifier: Modifier = Modifier, below: Int = 14) {
    val palette = LocalPalette.current
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier.fillMaxWidth().height(status + below.dp).drawPlainBackdrop(
            backdrop, { androidx.compose.ui.graphics.RectangleShape },
            effects = {
                blur(6.dp.toPx())
                runtimeShaderEffect("EdgeFade", EDGE_FADE, "content") {
                    setFloatUniform("size", size.width, size.height)
                    setColorUniform("tint", palette.sky)
                }
            },
        ),
    )
}

private const val EDGE_FADE = """
uniform shader content;
uniform float2 size;
layout(color) uniform half4 tint;

half4 main(float2 at) {
    float strength = smoothstep(size.y, size.y * 0.35, at.y);
    half4 seen = mix(content.eval(at), tint, 0.72);
    return seen * strength;
}"""

/** A page that lies over the tabs: a round glass Back button, a title, and what it is about. */
@Composable
fun Page(
    title: String, onBack: () -> Unit, scrolls: Boolean = true,
    floating: @Composable ((Backdrop) -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    val backdrop = rememberLayerBackdrop()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize().background(palette.ground)) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).ground(palette), Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxSize()
                    .then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 16.dp).padding(top = status + 68.dp, bottom = if (scrolls) 48.dp else 0.dp),
                content = content,
            )
        }
        TopEdge(backdrop, below = 62)
        Box(Modifier.fillMaxWidth().padding(top = status + 6.dp).padding(horizontal = 16.dp).height(48.dp)) {
            RoundGlass(Icons.ChevronLeft, stringResource(R.string.back), backdrop, onBack)
            Text(
                title, Modifier.align(Alignment.Center).padding(horizontal = 60.dp).semantics { heading() },
                Type.headline, maxLines = 1,
            )
        }
        floating?.invoke(backdrop)
    }
}

/** A round glass button with one symbol. */
@Composable
fun RoundGlass(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, backdrop: Backdrop, onClick: () -> Unit,
    modifier: Modifier = Modifier, ink: Color = Color.Unspecified,
) {
    LiquidButton(
        onClick, backdrop, modifier.size(48.dp).semantics { contentDescription = label }, height = 48.dp, padding = 0.dp,
    ) { Icon(icon, 22.dp, ink) }
}

/** A line of text on the left and a control on the right, for the top of a sheet. */
@Composable
fun Spread(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { content() }
