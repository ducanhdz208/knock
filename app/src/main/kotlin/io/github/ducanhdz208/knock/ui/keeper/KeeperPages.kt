package io.github.ducanhdz208.knock.ui.keeper

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Brain
import io.github.ducanhdz208.knock.keeper.Cloud
import io.github.ducanhdz208.knock.keeper.KeyCheck
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Divider
import io.github.ducanhdz208.knock.ui.parts.HoldButton
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.KeeperEye
import io.github.ducanhdz208.knock.ui.parts.Line
import io.github.ducanhdz208.knock.ui.parts.Mood
import io.github.ducanhdz208.knock.ui.parts.Note
import io.github.ducanhdz208.knock.ui.parts.Page
import io.github.ducanhdz208.knock.ui.parts.SectionTitle
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.tap
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlinx.coroutines.launch

/** Everything about letting a company's model decide: the key, the model, and what is sent. */
@Composable
fun CloudPage(cloud: Cloud, onBack: () -> Unit) {
    val palette = LocalPalette.current
    val app = LocalContext.current.knock
    val scope = rememberCoroutineScope()
    val settings by app.house.settings.state.collectAsStateWithLifecycle()
    val secret = app.secret(cloud)
    var saved by remember { mutableStateOf(secret.exists()) }
    var key by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<KeyCheck?>(null) }

    fun check(value: String, model: String) {
        checking = true
        result = null
        scope.launch {
            val found = cloud.check(value, model)
            // A key that is turned down is not kept. Everything else may be the network's fault.
            if (found != KeyCheck.REJECTED) {
                secret.write(value)
                saved = true
                key = ""
                app.house.settings.update { it.copy(brain = cloud.brain) }
            }
            result = found
            checking = false
        }
    }

    Page(cloud.title, onBack) {
        SectionTitle(stringResource(R.string.cloud_key))
        Card {
            if (saved) {
                Line(stringResource(R.string.cloud_key_saved), icon = Icons.Check)
                Divider()
                Line(
                    stringResource(R.string.cloud_key_remove), titleColor = palette.danger,
                    onClick = {
                        secret.forget()
                        saved = false
                        result = null
                        app.house.settings.update { if (it.brain == cloud.brain) it.copy(brain = Brain.PHONE) else it }
                    },
                )
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                ) {
                    val hint = stringResource(R.string.cloud_key_hint)
                    BasicTextField(
                        key, { key = it.trim(); result = null },
                        Modifier.weight(1f).semantics { contentDescription = hint },
                        textStyle = Type.body.copy(color = palette.ink), cursorBrush = SolidColor(palette.lampMark),
                        singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        decorationBox = { field ->
                            if (key.isEmpty()) Text(hint, color = palette.secondary)
                            field()
                        },
                    )
                    val ready = key.isNotEmpty() && !checking
                    Box(
                        Modifier.clip(Capsule()).background(if (ready) palette.lampBrush else SolidColor(palette.fill))
                            .tap(enabled = ready) { check(key, settings.modelOf(cloud.brain)) }.padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        Text(
                            stringResource(R.string.save), style = Type.subheadStrong,
                            color = if (ready) palette.onLamp else palette.secondary,
                        )
                    }
                }
            }
        }
        val message = if (checking) R.string.key_checking else when (result) {
            KeyCheck.WORKS -> R.string.key_works
            KeyCheck.REJECTED -> R.string.key_rejected
            KeyCheck.NO_MODEL -> R.string.key_no_model
            KeyCheck.BUSY -> R.string.key_busy
            KeyCheck.OFFLINE -> R.string.key_offline
            KeyCheck.FAILED -> R.string.key_failed
            null -> null
        }
        if (message != null) {
            Text(
                stringResource(message, cloud.title),
                Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                Type.subheadStrong, if (result == KeyCheck.REJECTED) palette.danger else palette.ink,
            )
        }
        Note(
            stringResource(
                when (cloud) {
                    Cloud.CLAUDE -> R.string.claude_key_note
                    Cloud.GEMINI -> R.string.gemini_key_note
                },
            ),
        )

        SectionTitle(stringResource(R.string.cloud_model))
        Card {
            cloud.models.forEachIndexed { index, model ->
                if (index > 0) Divider()
                Line(
                    model.title, detail = stringResource(model.detail),
                    onClick = { app.house.settings.update { it.withModel(cloud.brain, model.id) } },
                    trailing = { if (settings.modelOf(cloud.brain) == model.id) Icon(Icons.Check, 20.dp) },
                )
            }
        }

        SectionTitle(stringResource(R.string.about_you))
        Card {
            var notes by remember { mutableStateOf(settings.keeper.notes) }
            val label = stringResource(R.string.about_you)
            BasicTextField(
                notes,
                {
                    notes = it.take(400)
                    app.house.settings.update { s -> s.copy(keeper = s.keeper.copy(notes = notes)) }
                },
                Modifier.fillMaxWidth().padding(18.dp).heightIn(min = 72.dp).semantics { contentDescription = label },
                textStyle = Type.body.copy(color = palette.ink), cursorBrush = SolidColor(palette.lampMark),
                decorationBox = { field ->
                    if (notes.isEmpty()) Text(stringResource(R.string.about_you_hint), color = palette.secondary)
                    field()
                },
            )
        }
        Note(stringResource(R.string.about_you_note, cloud.title))

        SectionTitle(stringResource(R.string.sent_title, cloud.title))
        Card {
            Column(Modifier.padding(18.dp), Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.sent_yes), style = Type.subhead)
                Text(stringResource(R.string.sent_no), style = Type.subheadStrong)
            }
        }
    }
}

@Composable
fun PrivacyPage(onBack: () -> Unit) {
    val palette = LocalPalette.current
    val house = LocalContext.current.knock.house
    val knocks by house.knocks.state.collectAsStateWithLifecycle()
    Page(stringResource(R.string.privacy), onBack) {
        Card(Modifier.padding(top = 12.dp)) {
            val facts: List<Triple<ImageVector, Int, Int>> = listOf(
                Triple(Icons.Eye, R.string.privacy_screen, R.string.privacy_screen_detail),
                Triple(Icons.Bars, R.string.privacy_time, R.string.privacy_time_detail),
                Triple(Icons.Doors, R.string.privacy_words, R.string.privacy_words_detail),
                Triple(Icons.Download, R.string.privacy_updates, R.string.privacy_updates_detail),
                Triple(Icons.Shield, R.string.privacy_people, R.string.privacy_people_detail),
            )
            facts.forEachIndexed { index, (icon, title, detail) ->
                if (index > 0) Divider(54.dp)
                Line(stringResource(title), detail = stringResource(detail), icon = icon)
            }
        }
        if (knocks.isNotEmpty()) {
            SectionTitle(stringResource(R.string.forget_knocks))
            HoldButton(stringResource(R.string.forget_knocks_hold)) { house.knocks.update { emptyList() } }
        }
        Text("", color = palette.secondary)
    }
}

@Composable
fun AboutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    var open by remember { mutableStateOf<String?>(null) }
    Page(stringResource(R.string.about), onBack) {
        Column(
            Modifier.fillMaxWidth().padding(top = 20.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
        ) {
            KeeperEye(Mood.HAPPY, context.knock.house.settings.value.keeper.tone, Modifier.size(120.dp))
            Text("Knock", Modifier.padding(top = 12.dp), Type.title)
            Text(stringResource(R.string.about_line), color = palette.secondary)
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = Type.footnote, color = palette.secondary)
        }
        SectionTitle(stringResource(R.string.licences))
        Card {
            val parts = remember {
                context.assets.open("licenses/index.txt").bufferedReader().readLines().filter { it.isNotBlank() }
                    .map { line -> line.split('|').map { it.trim() } }
            }
            parts.forEachIndexed { index, (name, by, file) ->
                if (index > 0) Divider()
                Line(name, detail = by, onClick = { open = if (open == name) null else name })
                if (open == name) {
                    val text = remember(file) { context.assets.open("licenses/$file").bufferedReader().readText() }
                    Text(
                        text, Modifier.padding(horizontal = 18.dp, vertical = 8.dp).clip(RoundedRectangle(12.dp)),
                        Type.caption, palette.secondary,
                    )
                }
            }
        }
    }
}

/** Opens a page of Android's own settings, if the phone has it. */
fun android.content.Context.openSettings(intent: Intent) {
    try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: android.content.ActivityNotFoundException) {
        startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
