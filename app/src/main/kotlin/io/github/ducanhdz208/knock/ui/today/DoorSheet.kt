package io.github.ducanhdz208.knock.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.Rule
import io.github.ducanhdz208.knock.ui.glass.LiquidSlider
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.HoldButton
import io.github.ducanhdz208.knock.ui.parts.Line
import io.github.ducanhdz208.knock.ui.parts.RingedIcon
import io.github.ducanhdz208.knock.ui.parts.Segments
import io.github.ducanhdz208.knock.ui.parts.Spread
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.duration
import io.github.ducanhdz208.knock.ui.parts.rememberAppName
import io.github.ducanhdz208.knock.ui.parts.rememberCardBackdrop
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlin.math.roundToInt

/** The steps of the limit slider: fine where minutes matter, coarse where they don't. */
private val LIMITS = listOf(5, 10, 15, 20, 25, 30, 45, 60, 75, 90, 120, 150, 180, 240)

/** One door: its rule, its time, and the way to take it down. */
@Composable
fun DoorSheet(door: Door, usedMinutes: Int, onChange: (Door) -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val name = rememberAppName(door.packageName)
    var rule by remember(door.rule) { mutableStateOf(door.rule) }
    var step by remember(door.dailyMinutes) {
        mutableFloatStateOf(LIMITS.indexOfLast { it <= door.dailyMinutes }.coerceAtLeast(0).toFloat())
    }
    val minutes = LIMITS[step.roundToInt()]

    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally,
    ) {
        RingedIcon(
            door.packageName, 92.dp,
            { if (rule == Rule.DAILY_LIMIT) 1f - usedMinutes / minutes.toFloat() else 0f },
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = Type.title2, align = TextAlign.Center)
            Text(
                stringResource(R.string.used_today, context.duration(usedMinutes)), style = Type.subhead,
                color = palette.secondary,
            )
        }
        Segments(
            listOf(stringResource(R.string.rule_limit), stringResource(R.string.rule_visit)), rule.ordinal,
            {
                rule = Rule.entries[it]
                onChange(door.copy(rule = rule))
            },
        )
        Card {
            Column(Modifier.padding(18.dp), Arrangement.spacedBy(6.dp)) {
                if (rule == Rule.DAILY_LIMIT) {
                    Spread {
                        Text(context.duration(minutes), style = Type.title3)
                        Text(stringResource(R.string.per_day), style = Type.subhead, color = palette.secondary)
                    }
                    val label = stringResource(R.string.rule_limit)
                    LiquidSlider(
                        { step }, { step = it; onChange(door.copy(dailyMinutes = LIMITS[it.roundToInt()])) },
                        0f..LIMITS.lastIndex.toFloat(), 0.01f, rememberCardBackdrop(),
                        Modifier.padding(horizontal = 6.dp).semantics { contentDescription = label },
                    )
                }
                Text(
                    stringResource(if (rule == Rule.DAILY_LIMIT) R.string.rule_limit_detail else R.string.rule_visit_detail),
                    style = Type.footnote, color = palette.secondary,
                )
            }
        }
        Card { Line(stringResource(R.string.remove_door), titleColor = palette.danger, onClick = onRemove) }
    }
}
