package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.Keeper
import io.github.ducanhdz208.knock.core.Night
import io.github.ducanhdz208.knock.core.Rule
import io.github.ducanhdz208.knock.core.Settings
import io.github.ducanhdz208.knock.core.Tone
import io.github.ducanhdz208.knock.core.isLooserThan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LooseningTest {

    private val old = Settings(
        doors = listOf(Door("a", Rule.DAILY_LIMIT, 30), Door("b", Rule.EVERY_VISIT)),
        keeper = Keeper(strictness = 3), night = Night(true, 23 * 60, 6 * 60), rulesLocked = true,
    )

    private fun door(app: String, change: (Door) -> Door) =
        old.copy(doors = old.doors.map { if (it.packageName == app) change(it) else it })

    @Test fun `more freedom needs a knock`() {
        assertTrue(old.copy(rulesLocked = false).isLooserThan(old))
        assertTrue(old.copy(keeper = Keeper(strictness = 2)).isLooserThan(old))
        assertTrue(old.copy(night = old.night.copy(on = false)).isLooserThan(old))
        assertTrue(old.copy(night = old.night.copy(from = 23 * 60 + 30)).isLooserThan(old))
        assertTrue(old.copy(doors = old.doors.drop(1)).isLooserThan(old))
        assertTrue(door("a") { it.copy(dailyMinutes = 45) }.isLooserThan(old))
        assertTrue(door("b") { it.copy(rule = Rule.DAILY_LIMIT) }.isLooserThan(old))
    }

    @Test fun `less freedom, and matters of taste, do not`() {
        assertFalse(old.isLooserThan(old))
        assertFalse(old.copy(keeper = Keeper("Mia", Tone.CHEEKY, 5)).isLooserThan(old))
        assertFalse(old.copy(night = old.night.copy(from = 22 * 60)).isLooserThan(old))
        assertFalse(old.copy(doors = old.doors + Door("c")).isLooserThan(old))
        assertFalse(door("a") { it.copy(dailyMinutes = 15) }.isLooserThan(old))
        assertFalse(door("a") { it.copy(rule = Rule.EVERY_VISIT) }.isLooserThan(old))
    }
}
