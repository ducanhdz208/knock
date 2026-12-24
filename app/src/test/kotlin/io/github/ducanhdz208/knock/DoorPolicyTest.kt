package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.core.Answer
import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.DoorPolicy
import io.github.ducanhdz208.knock.core.Doorway
import io.github.ducanhdz208.knock.core.Focus
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Night
import io.github.ducanhdz208.knock.core.Rule
import io.github.ducanhdz208.knock.core.Settings
import io.github.ducanhdz208.knock.core.Visit
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.core.contains
import io.github.ducanhdz208.knock.core.endsAt
import io.github.ducanhdz208.knock.core.phaseAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DoorPolicyTest {

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val noon = at(12, 0)
    private val limited = Settings(doors = listOf(Door("app", Rule.DAILY_LIMIT, 45)))
    private val everyVisit = Settings(doors = listOf(Door("app", Rule.EVERY_VISIT)))

    private fun at(hour: Int, minute: Int, day: Int = 10) =
        LocalDateTime.of(2026, 3, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun ask(
        settings: Settings, doorway: Doorway = Doorway(), now: Long = noon, usedMinutes: Int = 0,
    ) = DoorPolicy.answer("app", settings, doorway, now, zone) { usedMinutes * MINUTE }

    @Test fun `an app without a door is left alone`() =
        assertEquals(Answer.Pass(), ask(Settings()))

    @Test fun `a limited app is open until its time is used up`() {
        assertEquals(Answer.Pass(noon + 25 * MINUTE), ask(limited, usedMinutes = 20))
        assertEquals(Answer.Stop(Why.LIMIT), ask(limited, usedMinutes = 45))
        assertEquals(Answer.Stop(Why.LIMIT), ask(limited, usedMinutes = 90))
    }

    @Test fun `an every-visit app always asks`() =
        assertEquals(Answer.Stop(Why.EVERY_VISIT), ask(everyVisit))

    @Test fun `a visit opens the door until it ends`() {
        val visiting = Doorway(visits = mapOf("app" to Visit(noon - MINUTE, noon + 9 * MINUTE)))
        assertEquals(Answer.Pass(noon + 9 * MINUTE), ask(everyVisit, visiting))
        assertEquals(Answer.Stop(Why.EVERY_VISIT), ask(everyVisit, visiting, noon + 9 * MINUTE))
    }

    @Test fun `the side door beats every rule`() {
        val doorway = Doorway(sideDoorUntil = noon + 60 * MINUTE, focus = Focus(noon - MINUTE, 25))
        assertEquals(Answer.Pass(noon + 60 * MINUTE), ask(everyVisit, doorway))
    }

    @Test fun `focus shuts the door even with time left`() {
        val doorway = Doorway(focus = Focus(noon - MINUTE, 25))
        assertEquals(Answer.Stop(Why.FOCUS), ask(limited, doorway))
        assertEquals(Answer.Pass(noon + 24 * MINUTE + 45 * MINUTE), ask(limited, doorway, noon + 24 * MINUTE))
    }

    @Test fun `a break lets them in, but not past its end`() {
        val doorway = Doorway(focus = Focus(noon - 26 * MINUTE, workMinutes = 25, breakMinutes = 5, rounds = 4))
        assertEquals(Answer.Pass(noon + 4 * MINUTE), ask(limited, doorway))
    }

    @Test fun `night shuts every door`() {
        val settings = limited.copy(night = Night(on = true, from = 23 * 60, until = 6 * 60 + 30))
        assertEquals(Answer.Stop(Why.NIGHT), ask(settings, now = at(23, 0)))
        assertEquals(Answer.Stop(Why.NIGHT), ask(settings, now = at(3, 0)))
        assertEquals(Answer.Pass(at(7, 15)), ask(settings, now = at(6, 30)))
        // 45 minutes are left, but the night begins in 10.
        assertEquals(Answer.Pass(at(23, 0)), ask(settings, now = at(22, 50)))
    }

    @Test fun `night hours can lie within one day`() {
        val siesta = Night(on = true, from = 13 * 60, until = 15 * 60)
        assertTrue(siesta.contains(at(14, 0), zone))
        assertFalse(siesta.contains(at(15, 0), zone))
        assertEquals(at(15, 0), siesta.endsAt(at(14, 0), zone))
        assertEquals(at(6, 30, day = 11), Night(on = true).endsAt(at(23, 30), zone))
    }

    @Test fun `rounds and breaks follow each other, with no break at the end`() {
        val focus = Focus(startedAt = 0, workMinutes = 25, breakMinutes = 5, rounds = 2)
        assertEquals(55 * MINUTE, focus.endsAt)
        assertTrue(focus.phaseAt(0)!!.working)
        assertFalse(focus.phaseAt(25 * MINUTE)!!.working)
        assertEquals(30 * MINUTE, focus.phaseAt(29 * MINUTE)!!.endsAt)
        assertEquals(2, focus.phaseAt(30 * MINUTE)!!.round)
        assertNull(focus.phaseAt(55 * MINUTE))
        assertNull(focus.phaseAt(-1))
    }
}
