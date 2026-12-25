package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.Night
import io.github.ducanhdz208.knock.core.Rule
import io.github.ducanhdz208.knock.core.Settings
import io.github.ducanhdz208.knock.core.length
import io.github.ducanhdz208.knock.ui.parts.nearestTurn
import io.github.ducanhdz208.knock.ui.today.isFoundBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What people pick: apps and times. */
class PickerTest {

    @Test fun `an app is found however its name is typed`() {
        for (search in listOf("tiktok", "TikTok", "tik tok", " Tik ", "ktok", "tík tók")) assertTrue(search, "TikTok".isFoundBy(search))
        assertTrue("Điện thoại".isFoundBy("dien thoai"))
        assertTrue("Đồng hồ".isFoundBy("dong"))
        assertTrue("Disney+".isFoundBy("disney+"))
        assertTrue("nothing typed yet", "TikTok".isFoundBy("  "))
        assertFalse("TikTok".isFoundBy("tiktoks"))
        assertFalse("Instagram".isFoundBy("tik"))
    }

    @Test fun `going back in the setup keeps, adds and takes back doors`() {
        val before = Settings(doors = listOf(Door("tiktok", Rule.EVERY_VISIT), Door("youtube")))
        val after = before.withDoors(listOf("tiktok", "instagram"))
        assertEquals(listOf(Door("tiktok", Rule.EVERY_VISIT), Door("instagram")), after.doors)
        assertEquals(emptyList<Door>(), after.withDoors(emptyList()).doors)
    }

    @Test fun `a wheel goes the short way around`() {
        assertEquals("23 to 6 runs over midnight", 30f, nearestTurn(23f, 6, 24))
        assertEquals("and back", 23f, nearestTurn(30f, 23, 24))
        assertEquals(-1f, nearestTurn(0.2f, 23, 24))
        assertEquals("after many turns", 246f, nearestTurn(240f, 6, 24))
        assertEquals("already there", 5f, nearestTurn(5f, 5, 12))
    }

    @Test fun `a night is as long as it is, over midnight too`() {
        assertEquals(7 * 60 + 30, Night(true, 23 * 60, 6 * 60 + 30).length)
        assertEquals(2 * 60, Night(true, 13 * 60, 15 * 60).length)
        assertEquals(0, Night(true, 60, 60).length)
    }
}
