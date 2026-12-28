package io.github.ducanhdz208.knock.ui.parts

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import java.time.LocalDate
import java.time.format.TextStyle

/** Minutes per day as columns, the last one being today. A tap on a day lights it up and shows its number. */
@Composable
fun WeekChart(days: List<Pair<LocalDate, Int>>, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var picked by remember { mutableIntStateOf(days.lastIndex) }
    val most = (days.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, spring(0.9f, 160f)) }

    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
        days.forEachIndexed { index, (day, minutes) ->
            val lit by animateColorAsState(if (index == picked) palette.marks.last() else palette.faint, tween(180), label = "bar")
            val label = day.dayOfWeek.getDisplayName(TextStyle.FULL, locale) + ", " + context.duration(minutes)
            Column(
                Modifier.weight(1f)
                    .clearAndSetSemantics {
                        contentDescription = label
                        selected = index == picked
                    }
                    .clickable(interactionSource = null, indication = null) { picked = index },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The number stands on its bar, so it is clear which one it belongs to.
                Column(Modifier.height(116.dp), Arrangement.Bottom, Alignment.CenterHorizontally) {
                    if (index == picked) {
                        Text(
                            shortDuration(minutes), Modifier.fillMaxWidth().padding(bottom = 3.dp), Type.caption,
                            align = TextAlign.Center, maxLines = 1,
                        )
                    }
                    val share = minutes / most.toFloat() * grown.value
                    Box(
                        Modifier.width(22.dp).height((92 * share).coerceAtLeast(if (minutes > 0) 3f else 0f).dp)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(if (index == picked) palette.barBrush else SolidColor(lit)),
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.rule))
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), Modifier.padding(top = 6.dp),
                    Type.caption, if (index == picked) palette.ink else palette.secondary, maxLines = 1,
                )
            }
        }
    }
}

/** "1:12" for the narrow space above a column; "45" when it is under an hour. */
private fun shortDuration(minutes: Int) = if (minutes < 60) "${minutes}′" else "%d:%02d".format(minutes / 60, minutes % 60)
