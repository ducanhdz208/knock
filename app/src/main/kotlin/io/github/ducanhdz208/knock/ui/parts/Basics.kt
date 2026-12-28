package io.github.ducanhdz208.knock.ui.parts

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlinx.coroutines.launch

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = Type.body,
    color: Color = Color.Unspecified,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) {
    val ink = if (color.isSpecified) color else LocalPalette.current.ink
    BasicText(
        text, modifier, style.copy(color = ink, textAlign = align),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Icon(icon: ImageVector, size: Dp = 22.dp, color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    val ink = if (color.isSpecified) color else LocalPalette.current.ink
    androidx.compose.foundation.Image(
        rememberVectorPainter(icon), contentDescription = null, modifier.size(size),
        colorFilter = ColorFilter.tint(ink),
    )
}

/** The highlight of a pressed row: at once when the finger lands, fading when it lifts. */
class PressHighlight(private val color: Color) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource, color)
    override fun equals(other: Any?) = other is PressHighlight && other.color == color
    override fun hashCode() = color.hashCode()

    private class Node(private val source: InteractionSource, private val color: Color) :
        Modifier.Node(), DrawModifierNode {

        private val strength = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> strength.snapTo(1f)
                        is PressInteraction.Release, is PressInteraction.Cancel ->
                            launch { strength.animateTo(0f, tween(260)) }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            if (strength.value > 0f) drawRect(color.copy(alpha = color.alpha * strength.value))
            drawContent()
        }
    }
}

/** Makes something tappable, with the row highlight. */
@Composable
fun Modifier.tap(role: Role = Role.Button, enabled: Boolean = true, label: String? = null, onClick: () -> Unit): Modifier {
    val color = LocalPalette.current.pressed
    val highlight = remember(color) { PressHighlight(color) }
    return clickable(
        interactionSource = null, indication = highlight, enabled = enabled, role = role,
        onClickLabel = label, onClick = onClick,
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (RowScope.() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 28.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom,
    ) {
        Text(text, Modifier.semantics { heading() }, Type.title3)
        trailing?.invoke(this)
    }
}

/** A group of rows on one white (or dark grey) card. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedRectangle(26.dp)).background(LocalPalette.current.card),
        content = content,
    )
}

@Composable
fun Divider(inset: Dp = 18.dp) {
    Box(Modifier.fillMaxWidth().padding(start = inset).height(0.7.dp).background(LocalPalette.current.rule))
}

/** Explains the card above it. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp), Type.footnote,
        LocalPalette.current.secondary,
    )
}

/** One row of a card. */
@Composable
fun Line(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    titleColor: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null,
    chevron: Boolean = false,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val palette = LocalPalette.current
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.tap(onClick = onClick) else Modifier)
            .heightIn(min = 54.dp).padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = titleColor)
            if (detail != null) Text(detail, style = Type.footnote, color = palette.secondary)
        }
        if (value != null) Text(value, color = palette.secondary, align = TextAlign.End)
        trailing?.invoke(this)
        if (chevron) Icon(Icons.ChevronRight, 14.dp, palette.faint)
    }
}

/** A small button that sits in a row or beside a title. */
@Composable
fun Pill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, prominent: Boolean = false) {
    val palette = LocalPalette.current
    Text(
        text,
        modifier.clip(Capsule()).background(if (prominent) palette.lampBrush else SolidColor(palette.fill)).tap(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        Type.subheadStrong, if (prominent) palette.onLamp else palette.ink,
    )
}
