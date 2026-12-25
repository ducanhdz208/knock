package io.github.ducanhdz208.knock.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Answer
import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.DoorPolicy
import io.github.ducanhdz208.knock.core.Doorway
import io.github.ducanhdz208.knock.core.Knock
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Outcome
import io.github.ducanhdz208.knock.core.Rule
import io.github.ducanhdz208.knock.core.Settings
import io.github.ducanhdz208.knock.core.contains
import io.github.ducanhdz208.knock.core.endsAt
import io.github.ducanhdz208.knock.core.phaseAt
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.parts.AppIcon
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Divider
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.Line
import io.github.ducanhdz208.knock.ui.parts.Pill
import io.github.ducanhdz208.knock.ui.parts.RingedIcon
import io.github.ducanhdz208.knock.ui.parts.SectionTitle
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.WeekChart
import io.github.ducanhdz208.knock.ui.parts.clock
import io.github.ducanhdz208.knock.ui.parts.duration
import io.github.ducanhdz208.knock.ui.parts.minutesUntil
import io.github.ducanhdz208.knock.ui.parts.rememberAppName
import io.github.ducanhdz208.knock.ui.parts.rememberNow
import io.github.ducanhdz208.knock.ui.parts.tap
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    permissionsMissing: Boolean, onFixPermissions: () -> Unit, onDoor: (Door) -> Unit, onAdd: () -> Unit,
    onAllKnocks: () -> Unit, onFocus: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val house = context.knock.house
    val settings by house.settings.state.collectAsStateWithLifecycle()
    val doorway by house.doorway.state.collectAsStateWithLifecycle()
    val knocks by house.knocks.state.collectAsStateWithLifecycle()
    val now by rememberNow(1000)
    val used = rememberUsedToday()
    // An app that was uninstalled keeps its rule, in case it comes back, but has no door to show.
    // An app that is just being updated is gone for a moment, so this looks again on each return.
    var returns by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { returns++ }
    val doors = remember(settings.doors, returns) {
        settings.doors.filter { context.knock.apps.isInstalled(it.packageName) }
    }
    val total = doors.sumOf { used[it.packageName] ?: 0 }

    Text(stringResource(R.string.tab_today), Modifier.semantics { heading() }, Type.largeTitle)
    Text(
        if (total > 0) stringResource(R.string.today_total, context.duration(total))
        else stringResource(R.string.today_none),
        Modifier.padding(top = 2.dp), Type.subhead, palette.secondary,
    )

    Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(12.dp)) {
        if (permissionsMissing) {
            Card {
                Line(
                    stringResource(R.string.banner_title, settings.keeper.name),
                    detail = stringResource(R.string.banner_detail), icon = Icons.Eye, onClick = onFixPermissions,
                    chevron = true,
                )
            }
        }
        HouseState(settings, doorway, now, onFocus) { house.openSideDoor(0) }
    }

    FlowRow(
        Modifier.fillMaxWidth().padding(top = 14.dp), maxItemsInEachRow = 3,
        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        for (door in doors) {
            DoorTile(door, settings, doorway, now, used[door.packageName] ?: 0, Modifier.weight(1f)) { onDoor(door) }
        }
        AddTile(Modifier.weight(1f), onAdd)
        repeat((3 - (doors.size + 1) % 3) % 3) { Spacer(Modifier.weight(1f)) }
    }

    val week = rememberWeek(settings.doors.mapTo(HashSet()) { it.packageName })
    // A few minutes on one day are not a week worth charting.
    if (week != null && week.sumOf { it.second } >= 7) {
        SectionTitle(stringResource(R.string.week_title))
        Card(Modifier.padding(0.dp)) {
            Column(Modifier.padding(18.dp), Arrangement.spacedBy(14.dp)) {
                val average = week.sumOf { it.second } / week.size
                Text(
                    stringResource(R.string.week_detail) + "\n" +
                        stringResource(R.string.week_average, context.duration(average)),
                    style = Type.footnote, color = palette.secondary,
                )
                WeekChart(week)
            }
        }
    }

    SectionTitle(stringResource(R.string.knocks_title)) {
        if (knocks.size > SHOWN_KNOCKS) {
            Pill(stringResource(R.string.see_all), onAllKnocks)
        }
    }
    Card {
        if (knocks.isEmpty()) {
            Text(
                stringResource(R.string.knocks_empty), Modifier.padding(18.dp), Type.subhead, palette.secondary,
            )
        }
        knocks.take(SHOWN_KNOCKS).forEachIndexed { index, knock ->
            if (index > 0) Divider(66.dp)
            KnockLine(knock)
        }
    }
}

private const val SHOWN_KNOCKS = 4

/** What holds for the whole house right now, if anything does. */
@Composable
private fun HouseState(settings: Settings, doorway: Doorway, now: Long, onFocus: () -> Unit, onShutSideDoor: () -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()

    @Composable
    fun state(icon: ImageVector, title: Int, until: Long, onClick: (() -> Unit)? = null, action: Int? = null) = Card {
        Line(
            stringResource(title), detail = stringResource(R.string.state_until, context.clock(until)), icon = icon,
            onClick = onClick.takeIf { action == null }, chevron = onClick != null && action == null,
            trailing = if (action != null && onClick != null) ({ Pill(stringResource(action), onClick) }) else null,
        )
    }
    val phase = doorway.focus?.phaseAt(now)
    when {
        doorway.sideDoorUntil > now ->
            state(Icons.Doors, R.string.state_side_door, doorway.sideDoorUntil, onShutSideDoor, R.string.state_side_shut)
        phase != null -> state(Icons.Timer, R.string.state_focus, doorway.focus!!.endsAt, onFocus)
        settings.night.contains(now, zone) -> state(Icons.Moon, R.string.state_night, settings.night.endsAt(now, zone))
    }
}

@Composable
private fun DoorTile(
    door: Door, settings: Settings, doorway: Doorway, now: Long, usedMinutes: Int, modifier: Modifier, onClick: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val answer = DoorPolicy.answer(door.packageName, settings, doorway, now, ZoneId.systemDefault()) { usedMinutes * MINUTE }
    val visit = doorway.visits[door.packageName]?.takeIf { it.until > now }
    val left = (door.dailyMinutes - usedMinutes).coerceAtLeast(0)
    val shut = answer is Answer.Stop && door.rule == Rule.DAILY_LIMIT
    val (ring, status) = when {
        visit != null ->
            ((visit.until - now) / (visit.until - visit.from).toFloat()) to
                stringResource(R.string.door_open, context.duration(minutesUntil(visit.until, now)))
        door.rule == Rule.EVERY_VISIT -> 0f to stringResource(R.string.door_every)
        shut -> 0f to stringResource(R.string.door_shut)
        else -> (left / door.dailyMinutes.toFloat()) to stringResource(R.string.door_left, context.duration(left))
    }
    Column(
        modifier.clip(RoundedRectangle(22.dp)).tap(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RingedIcon(door.packageName, 88.dp, { ring }, shut = shut && visit == null)
        Text(
            rememberAppName(door.packageName), Modifier.padding(top = 9.dp), Type.subheadStrong, maxLines = 1,
            align = TextAlign.Center,
        )
        Text(status, style = Type.footnote, color = palette.secondary, maxLines = 1, align = TextAlign.Center)
    }
}

@Composable
private fun AddTile(modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier.clip(RoundedRectangle(22.dp)).tap(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(88.dp).padding(5.dp).clip(CircleShape).background(palette.fill), Alignment.Center) {
            Icon(Icons.Plus, 28.dp, palette.secondary)
        }
        Text(stringResource(R.string.door_add), Modifier.padding(top = 9.dp), Type.subheadStrong, palette.secondary)
        Text(" ", style = Type.footnote)
    }
}

@Composable
fun KnockLine(knock: Knock) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val outcome = when (knock.outcome) {
        Outcome.OPENED -> stringResource(R.string.knock_opened, context.duration(knock.minutes))
        Outcome.WAIT -> stringResource(R.string.knock_wait)
        Outcome.SHUT -> stringResource(R.string.knock_shut)
        Outcome.SIDE_DOOR -> stringResource(R.string.knock_side_door, context.duration(knock.minutes))
        Outcome.WALKED_AWAY -> stringResource(R.string.knock_left)
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp).semantics(mergeDescendants = true) { },
        Arrangement.spacedBy(14.dp),
    ) {
        if (knock.packageName == context.packageName) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(palette.fill), Alignment.Center) { Icon(Icons.Lock, 17.dp) }
        } else {
            AppIcon(knock.packageName, 34.dp)
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(outcome, style = Type.subheadStrong)
                Text(context.clock(knock.at), style = Type.footnote, color = palette.secondary)
            }
            if (knock.reason.isNotEmpty()) Text("“${knock.reason}”", style = Type.subhead, maxLines = 3)
            if (knock.words.isNotEmpty()) {
                Text(knock.words, style = Type.footnote, color = palette.secondary, maxLines = 3)
            }
        }
    }
}
