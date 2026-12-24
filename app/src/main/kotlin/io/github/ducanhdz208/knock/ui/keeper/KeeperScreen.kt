package io.github.ducanhdz208.knock.ui.keeper

import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Brain
import io.github.ducanhdz208.knock.core.Settings
import io.github.ducanhdz208.knock.core.Tone
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.keeper.Cloud
import io.github.ducanhdz208.knock.keeper.Limits
import io.github.ducanhdz208.knock.keeper.Lines
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.glass.LiquidSlider
import io.github.ducanhdz208.knock.ui.glass.LiquidToggle
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Divider
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.KeeperEye
import io.github.ducanhdz208.knock.ui.parts.Line
import io.github.ducanhdz208.knock.ui.parts.Mood
import io.github.ducanhdz208.knock.ui.parts.SectionTitle
import io.github.ducanhdz208.knock.ui.parts.Segments
import io.github.ducanhdz208.knock.ui.parts.Spread
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.clickableRound
import io.github.ducanhdz208.knock.ui.parts.clockOfDay
import io.github.ducanhdz208.knock.ui.parts.rememberCardBackdrop
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import io.github.ducanhdz208.knock.update.UpdateState
import kotlin.math.roundToInt

enum class KeeperPage {
    CLAUDE, GEMINI, LANGUAGE, UPDATES, PERMISSIONS, PRIVACY, ABOUT;

    companion object {
        fun of(cloud: Cloud) = when (cloud) {
            Cloud.CLAUDE -> CLAUDE
            Cloud.GEMINI -> GEMINI
        }
    }
}

private val STRICT_NAMES = listOf(R.string.strict_1, R.string.strict_2, R.string.strict_3, R.string.strict_4, R.string.strict_5)

/**
 * Who stands at the door. [change] applies a new set of rules, or asks for a knock first.
 * [withKey] are the companies for which there is a key.
 */
@Composable
fun KeeperScreen(permissionsMissing: Boolean, withKey: Set<Cloud>, change: (Settings) -> Unit, onPage: (KeeperPage) -> Unit) {
    val palette = LocalPalette.current
    val settings by LocalContext.current.knock.house.settings.state.collectAsStateWithLifecycle()
    val keeper = settings.keeper
    val vietnamese = LocalConfiguration.current.locales[0].language == "vi"
    var step by remember(keeper.strictness) { mutableFloatStateOf(keeper.strictness.toFloat()) }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        KeeperEye(Mood.WATCHING, keeper.tone, Modifier.size(132.dp))
        NameField(keeper.name) { change(settings.copy(keeper = keeper.copy(name = it))) }
        // A taste of the manner, in the keeper's own words.
        AnimatedContent(
            Lines.hello(Why.EVERY_VISIT, keeper.tone, vietnamese, seed = 0), label = "sample",
            transitionSpec = { fadeIn(tween(240, 80)) togetherWith fadeOut(tween(100)) },
        ) { line ->
            Text(
                "“$line”", Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 12.dp), Type.subhead,
                palette.secondary, TextAlign.Center,
            )
        }
    }

    SectionTitle(stringResource(R.string.manner))
    Segments(
        listOf(R.string.tone_warm, R.string.tone_direct, R.string.tone_cheeky, R.string.tone_deadpan).map { stringResource(it) },
        keeper.tone.ordinal, { change(settings.copy(keeper = keeper.copy(tone = Tone.entries[it]))) },
    )

    SectionTitle(stringResource(R.string.strictness))
    Card {
        Column(Modifier.padding(18.dp), Arrangement.spacedBy(6.dp)) {
            val level = step.roundToInt()
            Spread { Text(stringResource(STRICT_NAMES[level - 1]), style = Type.title3) }
            val label = stringResource(R.string.strictness)
            LiquidSlider(
                { step },
                {
                    step = it
                    if (it.roundToInt() != keeper.strictness) {
                        change(settings.copy(keeper = keeper.copy(strictness = it.roundToInt())))
                    }
                },
                1f..5f, 0.01f, rememberCardBackdrop(),
                Modifier.padding(horizontal = 6.dp).semantics { contentDescription = label }, steps = 3,
            )
            Text(
                stringResource(R.string.strict_note, Limits.longestVisit(level), Limits.shut(level)),
                style = Type.footnote, color = palette.secondary,
            )
        }
    }

    SectionTitle(stringResource(R.string.decides))
    Card {
        Line(
            stringResource(R.string.brain_phone), detail = stringResource(R.string.brain_phone_detail),
            icon = Icons.Phone, onClick = { change(settings.copy(brain = Brain.PHONE)) },
            trailing = { Chosen(settings.brain == Brain.PHONE) },
        )
        for (cloud in Cloud.entries) {
            Divider(54.dp)
            CloudLine(
                cloud, hasKey = cloud in withKey, chosen = settings.brain == cloud.brain,
                onChoose = { change(settings.copy(brain = cloud.brain)) }, onOpen = { onPage(KeeperPage.of(cloud)) },
            )
        }
    }

    SectionTitle(stringResource(R.string.house_rules))
    Card {
        val night = settings.night
        SwitchLine(stringResource(R.string.night), stringResource(R.string.night_detail), Icons.Moon, night.on) {
            change(settings.copy(night = night.copy(on = it)))
        }
        AnimatedVisibility(night.on) {
            Column {
                Divider(54.dp)
                TimeLine(stringResource(R.string.night_from), night.from) { change(settings.copy(night = night.copy(from = it))) }
                Divider(54.dp)
                TimeLine(stringResource(R.string.night_until), night.until) { change(settings.copy(night = night.copy(until = it))) }
            }
        }
        Divider(54.dp)
        SwitchLine(
            stringResource(R.string.lock_rules), stringResource(R.string.lock_rules_detail), Icons.Lock, settings.rulesLocked,
        ) { change(settings.copy(rulesLocked = it)) }
    }

    Card(Modifier.padding(top = 28.dp)) {
        Line(
            stringResource(R.string.language), icon = Icons.Globe, onClick = { onPage(KeeperPage.LANGUAGE) }, chevron = true,
            value = AppLanguage.chosen(LocalContext.current).title(),
        )
        Divider(54.dp)
        val update by LocalContext.current.knock.updates.state.collectAsStateWithLifecycle()
        Line(
            stringResource(R.string.updates), icon = Icons.Download, onClick = { onPage(KeeperPage.UPDATES) }, chevron = true,
            value = (update as? UpdateState.Available)?.let { stringResource(R.string.update_available, it.release.version) }
                ?: BuildConfig.VERSION_NAME,
        )
        Divider(54.dp)
        Line(
            stringResource(R.string.permissions), icon = Icons.Eye, onClick = { onPage(KeeperPage.PERMISSIONS) }, chevron = true,
            value = stringResource(if (permissionsMissing) R.string.permissions_missing else R.string.permissions_ok),
        )
        Divider(54.dp)
        Line(stringResource(R.string.privacy), icon = Icons.Shield, onClick = { onPage(KeeperPage.PRIVACY) }, chevron = true)
        Divider(54.dp)
        Line(stringResource(R.string.about), icon = Icons.Info, onClick = { onPage(KeeperPage.ABOUT) }, chevron = true)
    }
}

@Composable
private fun NameField(name: String, onName: (String) -> Unit) {
    val palette = LocalPalette.current
    val focus = LocalFocusManager.current
    var text by remember(name) { mutableStateOf(name) }
    val label = stringResource(R.string.keeper_name)
    BasicTextField(
        text,
        {
            text = it.take(24)
            if (text.isNotBlank()) onName(text.trim())
        },
        Modifier.padding(top = 14.dp).fillMaxWidth().semantics { contentDescription = label },
        textStyle = Type.title.copy(color = palette.ink, textAlign = TextAlign.Center), singleLine = true,
        cursorBrush = SolidColor(palette.lampMark),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            if (text.isBlank()) text = name
            focus.clearFocus()
        }),
    )
}

/** Without a key there is nothing to choose yet, so the row leads to where one is entered. */
@Composable
private fun CloudLine(cloud: Cloud, hasKey: Boolean, chosen: Boolean, onChoose: () -> Unit, onOpen: () -> Unit) = Line(
    cloud.title,
    detail = stringResource(
        when (cloud) {
            Cloud.CLAUDE -> R.string.brain_claude_detail
            Cloud.GEMINI -> R.string.brain_gemini_detail
        },
    ),
    icon = Icons.Cloud, onClick = if (hasKey) onChoose else onOpen, chevron = !hasKey,
    trailing = if (!hasKey) null else ({
        Chosen(chosen)
        val label = stringResource(R.string.cloud_settings, cloud.title)
        Box(Modifier.size(36.dp).clickableRound(label = label, onClick = onOpen), Alignment.Center) {
            Icon(Icons.Info, 22.dp, LocalPalette.current.secondary)
        }
    }),
)

@Composable
private fun Chosen(on: Boolean) {
    if (on) Icon(Icons.Check, 20.dp)
}

@Composable
fun SwitchLine(
    title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean,
    onChange: (Boolean) -> Unit,
) = Line(
    title, detail = detail, icon = icon,
    trailing = { LiquidToggle({ on }, onChange, rememberCardBackdrop(), Modifier.semantics { contentDescription = title }) },
)

@Composable
private fun TimeLine(title: String, minute: Int, onChange: (Int) -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    Line(
        title, Modifier.padding(start = 36.dp), value = context.clockOfDay(minute),
        onClick = {
            val theme = if (palette.dark) android.R.style.Theme_DeviceDefault_Dialog_Alert
            else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
            TimePickerDialog(
                context, theme, { _, h, m -> onChange(h * 60 + m) }, minute / 60, minute % 60, DateFormat.is24HourFormat(context),
            ).show()
        },
    )
}
