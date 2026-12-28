package io.github.ducanhdz208.knock.ui.setup

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.service.DoorService
import io.github.ducanhdz208.knock.service.Notices
import io.github.ducanhdz208.knock.ui.keeper.openSettings
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Divider
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.Page
import io.github.ducanhdz208.knock.ui.parts.Pill
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type

/** What the person has allowed so far. */
data class Allowed(val front: Boolean, val usage: Boolean, val power: Boolean, val notes: Boolean) {
    val enough get() = front && usage

    companion object {
        fun now(context: Context) = Allowed(
            DoorService.mayStandInFront(context), context.knock.usage.isAllowed(),
            context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
            Notices.mayShow(context),
        )
    }
}

/** Looks again each time the person comes back, for example from Android's settings. */
@Composable
fun rememberAllowed(): Allowed {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Allowed.now(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = Allowed.now(context) }
    return allowed
}

@Composable
fun PermissionList(allowed: Allowed) {
    val context = LocalContext.current
    val app = Uri.fromParts("package", context.packageName, null)
    val openAppInfo = { context.openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)) }
    val askForNotes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var triedFront by rememberSaveable { mutableStateOf(false) }
    var triedUsage by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Somebody who comes back from the settings without the permission was most likely refused.
        if (triedFront && !allowed.front || triedUsage && !allowed.usage) {
            Refused(openAppInfo)
        }
        Card {
            Permission(Icons.Doors, R.string.allow_front, R.string.allow_front_detail, allowed.front) {
                triedFront = true
                context.openSettings(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, app))
            }
            Divider(54.dp)
            Permission(Icons.Eye, R.string.allow_usage, R.string.allow_usage_detail, allowed.usage) {
                triedUsage = true
                context.openSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, app))
            }
            Divider(54.dp)
            Permission(Icons.Shield, R.string.allow_power, R.string.allow_power_detail, allowed.power) {
                @SuppressLint("BatteryLife") // the shop's rule against asking; a blocker that sleeps is no blocker
                val ask = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app)
                context.openSettings(ask)
            }
            Divider(54.dp)
            Permission(Icons.Bell, R.string.allow_notes, R.string.allow_notes_detail, allowed.notes) {
                askForNotes.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        remember { Maker.ofThisPhone() }?.let { KeepAlive(it, openAppInfo) }
    }
}

/** Phones that end apps in the background in their own way, and where they hide the switch against it. */
private enum class Maker(val names: Set<String>, val step: Int) {
    COLOR_OS(setOf("oppo", "realme", "oneplus"), R.string.maker_color_step),
    VIVO(setOf("vivo", "iqoo"), R.string.maker_vivo_step),
    XIAOMI(setOf("xiaomi", "redmi", "poco"), R.string.maker_xiaomi_step);

    companion object {
        fun ofThisPhone(): Maker? {
            val name = (debugMaker.takeIf { BuildConfig.BUILD_TYPE != "release" } ?: Build.MANUFACTURER).lowercase()
            return entries.firstOrNull { name in it.names }
        }
    }
}

/** Test builds can play a phone of another maker. */
var debugMaker: String? = null

/** No app can read these switches or turn them on, so all that is left is to say where they are. */
@Composable
private fun KeepAlive(maker: Maker, onAppInfo: () -> Unit) {
    Steps(R.string.maker_title, listOf(R.string.refused_step_1, maker.step, R.string.maker_recents_step), R.string.maker_hint, onAppInfo)
}

/**
 * Android refuses both permissions to an app that was installed from a file, until the person lifts
 * that by hand. The menu entry for it appears once the switch has been tried.
 */
@Composable
private fun Refused(onAppInfo: () -> Unit) {
    Steps(
        R.string.refused_title, listOf(R.string.refused_step_1, R.string.refused_step_2, R.string.refused_step_3),
        R.string.refused_hint, onAppInfo,
    )
}

/** What to do by hand, one step after the other. The first one opens Knock's App info. */
@Composable
private fun Steps(title: Int, steps: List<Int>, hint: Int, onAppInfo: () -> Unit) {
    val palette = LocalPalette.current
    Card {
        Column(Modifier.padding(18.dp), Arrangement.spacedBy(14.dp)) {
            Text(stringResource(title), style = Type.headline)
            steps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(palette.fill), Alignment.Center) {
                        Text("${index + 1}", style = Type.footnoteStrong)
                    }
                    Text(stringResource(step), Modifier.weight(1f), Type.subhead)
                    if (index == 0) Pill(stringResource(R.string.open), onAppInfo, prominent = true)
                }
            }
            Text(stringResource(hint), style = Type.footnote, color = palette.secondary)
        }
    }
}

@Composable
private fun Permission(icon: ImageVector, title: Int, detail: Int, on: Boolean, onTurnOn: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Icon(icon)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = Type.subheadStrong)
            Text(stringResource(detail), style = Type.footnote, color = palette.secondary)
        }
        if (on) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(palette.lampBrush), Alignment.Center) {
                Icon(Icons.Check, 16.dp, palette.onLamp)
            }
        } else {
            Pill(stringResource(R.string.turn_on), onTurnOn)
        }
    }
}

@Composable
fun PermissionsPage(onBack: () -> Unit) {
    val allowed = rememberAllowed()
    Page(stringResource(R.string.permissions), onBack) {
        Box(Modifier.padding(top = 12.dp)) { PermissionList(allowed) }
    }
}
