package io.github.ducanhdz208.knock.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.data.InstalledApp
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.glass.LiquidButton
import io.github.ducanhdz208.knock.ui.parts.AppIcon
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Divider
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.Page
import io.github.ducanhdz208.knock.ui.parts.SectionTitle
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The apps on the phone, to pick doors from. An app that has a door already is in the list too, or
 * people look for it in vain. During the [setup] that choice can be taken back here, later on only
 * in the door's own sheet.
 */
@Composable
fun AddDoorsPage(setup: Boolean, onBack: () -> Unit, onDone: (packageNames: List<String>) -> Unit) {
    val palette = LocalPalette.current
    val app = LocalContext.current.knock
    val owner = LocalLifecycleOwner.current
    val doors = remember { app.house.settings.value.doors.map { it.packageName } }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var picked by rememberSaveable { mutableStateOf(if (setup) doors else emptyList()) }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(owner) {
        // Read again after a trip to another app, which may have been the store.
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { apps = withContext(Dispatchers.Default) { app.apps.all() } }
    }
    val found = remember(apps, search) { apps.filter { it.name.isFoundBy(search) } }
    val list = rememberLazyListState()
    LaunchedEffect(search) { list.scrollToItem(0) }

    Page(
        stringResource(R.string.add_title), onBack, scrolls = false,
        floating = { backdrop ->
            Box(Modifier.fillMaxSize().imePadding().navigationBarsPadding().padding(16.dp), Alignment.BottomCenter) {
                if (picked.isNotEmpty()) {
                    LiquidButton(
                        { onDone(picked) }, backdrop, Modifier.fillMaxWidth(), height = 54.dp,
                        lit = true,
                    ) {
                        Text(
                            pluralStringResource(R.plurals.add_button, picked.size, picked.size), style = Type.headline,
                            color = palette.onLamp,
                        )
                    }
                }
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedRectangle(22.dp)).background(palette.fill)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            Icon(Icons.Search, 18.dp, palette.secondary)
            BasicTextField(
                search, { search = it }, Modifier.weight(1f), textStyle = Type.body.copy(color = palette.ink),
                cursorBrush = SolidColor(palette.lampMark), singleLine = true,
                decorationBox = { field ->
                    if (search.isEmpty()) Text(stringResource(R.string.add_search), color = palette.secondary)
                    field()
                },
            )
        }
        LazyColumn(Modifier.weight(1f), list, contentPadding = PaddingValues(top = 14.dp, bottom = 120.dp)) {
            item {
                Text(
                    stringResource(if (found.isEmpty() && apps.isNotEmpty()) R.string.add_none else R.string.add_note),
                    Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp), Type.footnote, palette.secondary,
                )
            }
            val row: @Composable LazyItemScope.(InstalledApp) -> Unit = { item ->
                val on = item.packageName in picked
                AppRow(item, on, hasDoor = !setup && item.packageName in doors, Modifier.animateItem()) {
                    picked = if (on) picked - item.packageName else picked + item.packageName
                }
            }
            if (search.isNotBlank()) {
                items(found, key = { it.packageName }, itemContent = row)
            } else {
                val (sinks, others) = found.partition { it.timeSink }
                if (sinks.isNotEmpty()) item(key = "sinks") { ListTitle(stringResource(R.string.add_sinks)) }
                items(sinks, key = { it.packageName }, itemContent = row)
                if (sinks.isNotEmpty() && others.isNotEmpty()) item(key = "others") { ListTitle(stringResource(R.string.add_others)) }
                items(others, key = { it.packageName }, itemContent = row)
            }
        }
    }
}

@Composable
private fun ListTitle(text: String) = Text(
    text, Modifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp).semantics { heading() }, Type.footnoteStrong,
    LocalPalette.current.secondary,
)

/** An app to put a tick on. One that [hasDoor] only says so. */
@Composable
private fun AppRow(app: InstalledApp, on: Boolean, hasDoor: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier.fillMaxWidth().clip(RoundedRectangle(18.dp))
            .toggleable(
                on || hasDoor, interactionSource = null, indication = null, enabled = !hasDoor, role = Role.Checkbox,
            ) { onToggle() }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        AppIcon(app.packageName, 44.dp)
        Text(app.name, Modifier.weight(1f), maxLines = 1)
        if (hasDoor) {
            Text(stringResource(R.string.add_has_door), style = Type.subhead, color = palette.secondary)
        } else {
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(if (on) palette.lampBrush else SolidColor(palette.fill)), Alignment.Center,
            ) { if (on) Icon(Icons.Check, 16.dp, palette.onLamp) }
        }
    }
}

/** Case, accents, spaces and signs don't matter: "tik tok" finds TikTok, and "dien thoai" finds "Điện thoại". */
internal fun String.isFoundBy(search: String): Boolean = bare().contains(search.bare())

private fun String.bare(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace('đ', 'd')
    .replace(Regex("[^\\p{L}\\p{N}]+"), "")

/** Every knock that is still remembered, by day. */
@Composable
fun KnocksPage(onBack: () -> Unit) {
    val knocks by LocalContext.current.knock.house.knocks.state.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val days = remember(knocks) { knocks.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.toList() }
    Page(stringResource(R.string.knocks_title), onBack, scrolls = false) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 48.dp)) {
            for ((day, list) in days) {
                item(key = day.toString()) {
                    SectionTitle(
                        when (day) {
                            today -> stringResource(R.string.today)
                            today.minusDays(1) -> stringResource(R.string.yesterday)
                            else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
                        },
                    )
                    Card {
                        list.forEachIndexed { index, knock ->
                            if (index > 0) Divider(66.dp)
                            KnockLine(knock)
                        }
                    }
                }
            }
        }
    }
}
