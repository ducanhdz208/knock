package io.github.ducanhdz208.knock.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.ducanhdz208.knock.core.Brain
import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.Doorway
import io.github.ducanhdz208.knock.core.Focus
import io.github.ducanhdz208.knock.core.Look
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Night
import io.github.ducanhdz208.knock.core.Rule
import io.github.ducanhdz208.knock.core.Tone
import io.github.ducanhdz208.knock.core.Visit
import io.github.ducanhdz208.knock.keeper.Cloud
import io.github.ducanhdz208.knock.keeper.debugServer
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.service.Dropping
import io.github.ducanhdz208.knock.service.debugDropping
import io.github.ducanhdz208.knock.ui.setup.debugMaker

/**
 * Only in debug builds: puts the app into a state from the command line, for tests on an emulator.
 * adb shell am broadcast -n <package>/io.github.ducanhdz208.knock.debug.TestReceiver --es reset 1 ...
 */
class TestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val house = context.knock.house
        val now = System.currentTimeMillis()
        fun text(name: String) = intent.getStringExtra(name)

        text("reset")?.let { house.doorway.update { Doorway() } }
        text("forget")?.let { house.knocks.update { emptyList() } }
        text("setup")?.let { done -> house.settings.update { it.copy(setupDone = done == "1") } }
        text("every")?.let { house.putDoor(Door(it, Rule.EVERY_VISIT)) }
        text("limit")?.let { house.putDoor(Door(it, Rule.DAILY_LIMIT, text("minutes")!!.toInt())) }
        text("remove")?.let(house::removeDoor)
        text("strict")?.let { n -> house.settings.update { it.copy(keeper = it.keeper.copy(strictness = n.toInt())) } }
        text("tone")?.let { t -> house.settings.update { it.copy(keeper = it.keeper.copy(tone = Tone.valueOf(t))) } }
        text("name")?.let { n -> house.settings.update { it.copy(keeper = it.keeper.copy(name = n)) } }
        text("night")?.let { on -> house.settings.update { it.copy(night = Night(on == "1", 0, 24 * 60 - 1)) } }
        text("lock")?.let { on -> house.settings.update { it.copy(rulesLocked = on == "1") } }
        text("visit")?.let { app ->
            // Ends in "seconds", to watch the time run out without waiting for minutes.
            house.doorway.update { it.copy(visits = mapOf(app to Visit(now - MINUTE, now + text("seconds")!!.toLong() * 1000))) }
        }
        text("focus")?.let { seconds ->
            // A 1-minute round that began so long ago that this many seconds are left.
            house.startFocus(Focus(now - MINUTE + seconds.toLong() * 1000, 1, 1, text("rounds")?.toInt() ?: 1))
        }
        text("server")?.let { debugServer = it }
        text("dropping")?.let { debugDropping = Dropping.valueOf(it) }
        text("look")?.let { l -> house.settings.update { it.copy(look = Look.valueOf(l)) } }
        text("maker")?.let { debugMaker = it }
        text("brain")?.let { b -> house.settings.update { it.copy(brain = Brain.valueOf(b)) } }
        text("model")?.let { m -> house.settings.update { it.withModel(it.brain, m) } }
        text("key")?.let(context.knock.secret(Cloud.CLAUDE)::write)
        text("geminiKey")?.let(context.knock.secret(Cloud.GEMINI)::write)
    }
}
