package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.ui.glass.TabPlaces
import org.junit.Assert.assertEquals
import org.junit.Test

class TabPlacesTest {

    // Three tabs of 100 with a rim of 10 on both sides.
    private val places = TabPlaces(width = 320f, rim = 10f, count = 3)

    @Test fun `a finger on a tab means that tab, wherever on it`() {
        assertEquals(listOf(0, 0, 1, 1, 2, 2), listOf(12f, 105f, 115f, 205f, 215f, 308f).map(places::tabAt))
    }

    @Test fun `the pill lies right under the finger`() {
        assertEquals(1f, places.pillAt(160f), 0.001f)
        assertEquals(1.5f, places.pillAt(210f), 0.001f)
    }

    @Test fun `the pill stays inside the bar when the finger leaves it`() {
        assertEquals(0f, places.pillAt(-500f), 0.001f)
        assertEquals(2f, places.pillAt(900f), 0.001f)
        assertEquals(2, places.tabAt(900f))
    }

    @Test fun `from right to left the first tab is on the right`() {
        val mirrored = TabPlaces(width = 320f, rim = 10f, count = 3, leftToRight = false)
        assertEquals(listOf(2, 1, 0), listOf(60f, 160f, 260f).map(mirrored::tabAt))
    }
}
