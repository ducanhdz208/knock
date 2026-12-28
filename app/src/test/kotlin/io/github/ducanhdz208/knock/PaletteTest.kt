package io.github.ducanhdz208.knock

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import io.github.ducanhdz208.knock.core.Look
import io.github.ducanhdz208.knock.ui.theme.Palette
import io.github.ducanhdz208.knock.ui.theme.paletteOf
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrast as WCAG AA wants it, also where the glow is at its brightest. */
class PaletteTest {

    private fun contrast(a: Color, b: Color): Float {
        val (dim, bright) = listOf(a.luminance(), b.luminance()).sorted()
        return (bright + 0.05f) / (dim + 0.05f)
    }

    private fun check(what: String, front: Color, behind: Color, least: Float) {
        val ratio = contrast(front, behind)
        assertTrue("$what: $ratio", ratio >= least)
    }

    private fun each(test: (String, Palette) -> Unit) {
        for (look in Look.entries) for (dark in listOf(false, true)) test("$look ${if (dark) "dark" else "light"}", paletteOf(look, dark))
    }

    private fun Palette.grounds() = listOf(ground) + glow.map { it.compositeOver(ground) }

    @Test fun `text can be read on every ground and card`() = each { name, palette ->
        for (ground in palette.grounds()) {
            val card = palette.card.compositeOver(ground)
            check("$name ink on ground", palette.ink, ground, 4.5f)
            check("$name ink on card", palette.ink, card, 4.5f)
            check("$name secondary on ground", palette.secondary, ground, 4.5f)
            check("$name secondary on card", palette.secondary, card, 4.5f)
            check("$name danger on card", palette.danger, card, 4.5f)
        }
    }

    @Test fun `a label can be read all along its button`() = each { name, palette ->
        for (lamp in palette.lamps) check("$name label", palette.onLamp, lamp, 4.5f)
    }

    @Test fun `rings and bars stand out from their card`() = each { name, palette ->
        if (palette.glows) for (mark in palette.marks + palette.lampMark) check("$name mark", mark, palette.cardSolid, 3f)
    }
}
