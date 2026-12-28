package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.data.Arrivals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrivalsTest {

    @Test fun `each arrival is news once`() {
        val arrivals = Arrivals(since = 1000)
        assertTrue(arrivals.isNew(1200))
        assertFalse(arrivals.isNew(1200))
        assertTrue(arrivals.isNew(1300))
    }

    @Test fun `what happened before the start is not news`() {
        assertFalse(Arrivals(since = 1000).isNew(900))
    }

    @Test fun `an arrival that is written down late is still found`() {
        val arrivals = Arrivals(since = 1000)
        arrivals.readFrom(now = 2000) // nothing there yet
        assertTrue(arrivals.readFrom(now = 2300) <= 1950)
        assertTrue(arrivals.isNew(1950))
    }

    @Test fun `after hours in one app it reads only the last seconds`() {
        assertEquals(7_190_000L, Arrivals(since = 1000).readFrom(now = 7_200_000))
    }

    @Test fun `a clock that is set back does not blind it`() {
        val arrivals = Arrivals(since = 1000)
        arrivals.isNew(9_000_000)
        arrivals.readFrom(now = 5_000_000)
        assertTrue(arrivals.isNew(5_000_100))
    }
}
