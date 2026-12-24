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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Door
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

/** The apps on the phone, to pick doors from. */
@Composable
fun AddDoorsPage(onBack: () -> Unit, onAdd: (List<Door>) -> Unit) {
    val palette = LocalPalette.current
    val app = LocalContext.current.knock
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var picked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.Default) {
            val doors = app.house.settings.value.doors.mapTo(HashSet()) { it.packageName }
            app.apps.all().filter { it.packageName !in doors }
        }
    }
    val found = remember(apps, search) { apps.filter { it.name.plain().contains(search.plain()) } }

    Page(
        stringResource(R.string.add_title), onBack, scrolls = false,
        floating = { backdrop ->
            Box(Modifier.fillMaxSize().imePadding().navigationBarsPadding().padding(16.dp), Alignment.BottomCenter) {
                if (picked.isNotEmpty()) {
                    LiquidButton(
                        { onAdd(picked.map { Door(it) }) }, backdrop, Modifier.fillMaxWidth(), height = 54.dp,
                        tint = palette.lamp,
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
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 14.dp, bottom = 120.dp)) {
            item {
                Text(
                    stringResource(if (found.isEmpty() && apps.isNotEmpty()) R.string.add_none else R.string.add_note),
                    Modifier.padding(start = 4.dp, end = 4.dp, bottom = 10.dp), Type.footnote, palette.secondary,
                )
            }
            items(found, key = { it.packageName }) { item ->
                val on = item.packageName in picked
                Row(
                    Modifier.animateItem().fillMaxWidth().clip(RoundedRectangle(18.dp))
                        .toggleable(on, interactionSource = null, indication = null, role = Role.Checkbox) {
                            picked = if (it) picked + item.packageName else picked - item.packageName
                        }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
                ) {
                    AppIcon(item.packageName, 44.dp)
                    Text(item.name, Modifier.weight(1f), maxLines = 1)
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(if (on) palette.lamp else palette.fill),
                        Alignment.Center,
                    ) { if (on) Icon(Icons.Check, 16.dp, palette.onLamp) }
                }
            }
        }
    }
}

/** Lower case and without accents, so that "dien thoai" finds "Điện thoại". */
private fun String.plain(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "").replace('đ', 'd').trim()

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
