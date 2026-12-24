package io.github.ducanhdz208.knock.ui.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Outcome
import io.github.ducanhdz208.knock.core.endOfDay
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.parts.HoldButton
import io.github.ducanhdz208.knock.ui.parts.Segments
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.duration
import io.github.ducanhdz208.knock.ui.parts.minutesUntil
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import java.time.ZoneId

/** The way in that asks nothing. It has to be held, and it is counted. */
@Composable
fun SideDoor(onOpen: (until: Long, minutes: Int) -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    var choice by remember { mutableIntStateOf(0) }
    val used = remember {
        val weekAgo = System.currentTimeMillis() - 7 * 24 * 60 * MINUTE
        context.knock.house.knocks.value.count { it.outcome == Outcome.SIDE_DOOR && it.at >= weekAgo }
    }
    Column(
        Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.side_door), style = Type.title2)
        Text(
            stringResource(R.string.side_door_detail), style = Type.subhead, color = palette.secondary,
            align = TextAlign.Center,
        )
        Segments(
            listOf(context.duration(10), context.duration(60), stringResource(R.string.side_rest_of_day)),
            choice, { choice = it },
        )
        HoldButton(stringResource(R.string.side_hold)) {
            val now = System.currentTimeMillis()
            val until = when (choice) {
                0 -> now + 10 * MINUTE
                1 -> now + 60 * MINUTE
                else -> endOfDay(now, ZoneId.systemDefault())
            }
            onOpen(until, minutesUntil(until, now))
        }
        if (used > 0) {
            Text(
                pluralStringResource(R.plurals.side_used, used, used), style = Type.footnote, color = palette.secondary,
            )
        }
    }
}
