package io.github.ducanhdz208.knock.ui

import io.github.ducanhdz208.knock.ui.theme.ground
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.Settings
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.core.isLooserThan
import io.github.ducanhdz208.knock.keeper.Cloud
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.focus.FocusScreen
import io.github.ducanhdz208.knock.ui.gate.GateActivity
import io.github.ducanhdz208.knock.ui.glass.LiquidBottomTab
import io.github.ducanhdz208.knock.ui.glass.LiquidBottomTabs
import io.github.ducanhdz208.knock.ui.keeper.AboutPage
import io.github.ducanhdz208.knock.ui.keeper.CloudPage
import io.github.ducanhdz208.knock.ui.keeper.KeeperPage
import io.github.ducanhdz208.knock.ui.keeper.KeeperScreen
import io.github.ducanhdz208.knock.ui.keeper.LanguagePage
import io.github.ducanhdz208.knock.ui.keeper.LookPage
import io.github.ducanhdz208.knock.ui.keeper.NightSheet
import io.github.ducanhdz208.knock.ui.keeper.PrivacyPage
import io.github.ducanhdz208.knock.ui.keeper.UpdatesPage
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.Sheet
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.TopEdge
import io.github.ducanhdz208.knock.ui.parts.rememberAppName
import io.github.ducanhdz208.knock.ui.setup.PermissionsPage
import io.github.ducanhdz208.knock.ui.setup.rememberAllowed
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import io.github.ducanhdz208.knock.ui.today.AddDoorsPage
import io.github.ducanhdz208.knock.ui.today.DoorSheet
import io.github.ducanhdz208.knock.ui.today.KnocksPage
import io.github.ducanhdz208.knock.ui.today.TodayScreen
import io.github.ducanhdz208.knock.ui.today.rememberUsedToday

/** A page that lies over the tabs. */
private enum class Over { NOTHING, ADD, KNOCKS, CLAUDE, GEMINI, LOOK, LANGUAGE, UPDATES, PERMISSIONS, PRIVACY, ABOUT }

/** A page that a notification leads to. */
enum class Wanted { UPDATES, PERMISSIONS }

/** [wanted]: a notification about this page was tapped. */
@Composable
fun MainScreen(wanted: Wanted?, onWantedShown: () -> Unit) {
    val context = LocalContext.current
    val house = context.knock.house
    val palette = LocalPalette.current
    val settings by house.settings.state.collectAsStateWithLifecycle()
    val allowed = rememberAllowed()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var over by rememberSaveable { mutableStateOf(Over.NOTHING) }
    var door by remember { mutableStateOf<Door?>(null) }
    var night by remember { mutableStateOf(settings.night) } // as the wheels show it
    var nightEnd by remember { mutableStateOf<Boolean?>(null) } // true while its start is set, false for its end
    LaunchedEffect(wanted) {
        over = when (wanted ?: return@LaunchedEffect) {
            Wanted.UPDATES -> Over.UPDATES
            Wanted.PERMISSIONS -> Over.PERMISSIONS
        }
        onWantedShown()
    }
    LaunchedEffect(settings.autoUpdate) { if (settings.autoUpdate) context.knock.updates.lookIfDue() }

    /** With the rules locked, anything that makes them looser needs a knock first. */
    fun change(next: Settings) {
        val current = house.settings.value
        val mayLoosen = (house.doorway.value.visits[context.packageName]?.until ?: 0) > System.currentTimeMillis()
        if (current.rulesLocked && !mayLoosen && next.isLooserThan(current)) {
            context.startActivity(GateActivity.intent(context, context.packageName, Why.RULES))
        } else {
            house.settings.update { next }
        }
    }

    Tabs(tab, { tab = it }) { at, backdrop ->
        when (at) {
            0 -> TodayScreen(
                !allowed.enough, { over = Over.PERMISSIONS }, { door = it }, { over = Over.ADD }, { over = Over.KNOCKS },
                { tab = 1 },
            )
            1 -> FocusScreen(backdrop)
            else -> KeeperScreen(
                !allowed.enough, remember(over) { Cloud.entries.filterTo(HashSet()) { context.knock.secret(it).exists() } },
                ::change,
                { atStart ->
                    night = settings.night
                    nightEnd = atStart
                },
            ) { page ->
                over = when (page) {
                    KeeperPage.CLAUDE -> Over.CLAUDE
                    KeeperPage.GEMINI -> Over.GEMINI
                    KeeperPage.LOOK -> Over.LOOK
                    KeeperPage.LANGUAGE -> Over.LANGUAGE
                    KeeperPage.UPDATES -> Over.UPDATES
                    KeeperPage.PERMISSIONS -> Over.PERMISSIONS
                    KeeperPage.PRIVACY -> Over.PRIVACY
                    KeeperPage.ABOUT -> Over.ABOUT
                }
            }
        }
    }

    BackHandler(over != Over.NOTHING) { over = Over.NOTHING }
    val glide = tween<androidx.compose.ui.unit.IntOffset>(380, easing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f))
    AnimatedContent(
        over, label = "page",
        transitionSpec = {
            if (targetState == Over.NOTHING) {
                slideInHorizontally(glide) { 0 } togetherWith slideOutHorizontally(glide) { it }
            } else {
                slideInHorizontally(glide) { it } togetherWith slideOutHorizontally(glide) { 0 }
            }
        },
    ) { page ->
        val back = { over = Over.NOTHING }
        when (page) {
            Over.NOTHING -> Unit
            Over.ADD -> AddDoorsPage(setup = false, back) { picked ->
                picked.forEach { house.putDoor(Door(it)) }
                back()
            }
            Over.KNOCKS -> KnocksPage(back)
            Over.CLAUDE -> CloudPage(Cloud.CLAUDE, back)
            Over.GEMINI -> CloudPage(Cloud.GEMINI, back)
            Over.LOOK -> LookPage(back)
            Over.LANGUAGE -> LanguagePage(back)
            Over.UPDATES -> UpdatesPage(back)
            Over.PERMISSIONS -> PermissionsPage(back)
            Over.PRIVACY -> PrivacyPage(back)
            Over.ABOUT -> AboutPage(back)
        }
    }

    // What the wheels show counts, however the sheet is closed. It is one change, so it takes one knock at most.
    val keepNight = {
        nightEnd = null
        if (night != house.settings.value.night) change(house.settings.value.copy(night = night))
    }
    Sheet(nightEnd, stringResource(R.string.night), keepNight) { atStart -> NightSheet(night, atStart, { night = it }, keepNight) }

    val used = rememberUsedToday()
    Sheet(door, door?.let { rememberAppName(it.packageName) }.orEmpty(), { door = null }) { opened ->
        val live = settings.door(opened.packageName) ?: return@Sheet
        DoorSheet(
            live, used[live.packageName] ?: 0,
            onChange = { next ->
                val now = house.settings.value
                change(now.copy(doors = now.doors.map { if (it.packageName == next.packageName) next else it }))
            },
            onRemove = {
                val now = house.settings.value
                val without = now.copy(doors = now.doors.filter { it.packageName != live.packageName })
                door = null
                change(without)
                if (house.settings.value.door(live.packageName) == null) house.removeDoor(live.packageName)
            },
        )
    }
}

/** Three tabs under a floating glass bar. Each keeps its place when you come back to it. */
@Composable
private fun Tabs(
    tab: Int, onTab: (Int) -> Unit, content: @Composable (Int, com.kyant.backdrop.Backdrop) -> Unit,
) {
    val palette = LocalPalette.current
    val page = rememberLayerBackdrop()
    val saved = rememberSaveableStateHolder()
    // The tab bar watches this reader for changes, so it has to stay the same object.
    val current by rememberUpdatedState(tab)
    val selected = remember { { current } }
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // A button inside the page can't look through the page itself, so it sees the plain ground.
    val ground = com.kyant.backdrop.backdrops.rememberCanvasBackdrop { drawRect(palette.ground) }

    Box(Modifier.fillMaxSize().background(palette.ground)) {
        Box(Modifier.fillMaxSize().layerBackdrop(page).ground(palette), Alignment.TopCenter) {
            saved.SaveableStateProvider(tab) {
                Column(
                    Modifier.widthIn(max = 640.dp).fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp).padding(top = status + 22.dp, bottom = navigation + 104.dp),
                ) { content(tab, ground) }
            }
        }
        TopEdge(page)
        LiquidBottomTabs(
            selected, onTab, page, 3,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp)
                .widthIn(max = 340.dp).fillMaxWidth().padding(horizontal = 24.dp),
        ) {
            val names = listOf(R.string.tab_today, R.string.tab_focus, R.string.tab_keeper)
            listOf(Icons.Doors, Icons.Timer, Icons.Eye).forEachIndexed { index, icon ->
                LiquidBottomTab(index == tab, { onTab(index) }) {
                    Icon(icon, 23.dp)
                    Text(stringResource(names[index]), style = Type.tab, maxLines = 1)
                }
            }
        }
    }
}
