package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.data.ScreenTally
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTallyTest {

    @Test fun `time runs while a screen is up`() {
        val tally = ScreenTally(0)
        tally.shown("app", "A", 100)
        tally.hidden("app", "A", 400)
        tally.shown("app", "A", 500)
        assertEquals(mapOf("app" to 800L), tally.finish(1000))
    }

    @Test fun `moving between two screens of one app counts once`() {
        val tally = ScreenTally(0)
        tally.shown("app", "A", 100)
        tally.shown("app", "B", 200)
        tally.hidden("app", "A", 210)
        tally.hidden("app", "B", 300)
        tally.hidden("app", "B", 305) // Android reports "paused" and then "stopped"
        assertEquals(mapOf("app" to 200L), tally.finish(1000))
    }

    @Test fun `an app that was open before the start counts from the start`() {
        val tally = ScreenTally(1000)
        tally.hidden("app", "A", 1300)
        tally.hidden("app", "A", 1310)
        assertEquals(mapOf("app" to 300L), tally.finish(2000))
    }

    @Test fun `switching the phone off stops the clock`() {
        val tally = ScreenTally(0)
        tally.shown("app", "A", 100)
        tally.allHidden(150)
        assertEquals(mapOf("app" to 50L), tally.finish(1000))
    }
}
