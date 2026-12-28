package io.github.ducanhdz208.knock.ui.glass

import kotlin.math.roundToInt

/** Where the tabs of a bar lie, and what a finger on the bar points at. All lengths in pixels. */
class TabPlaces(width: Float, private val rim: Float, private val count: Int, private val leftToRight: Boolean = true) {

    private val tabWidth = (width - 2 * rim) / count

    /** Where the pill has to be to lie under a finger at [x]: 0 is the first tab, 0.5 half-way to the second. */
    fun pillAt(x: Float): Float {
        val along = (x - rim) / tabWidth
        return ((if (leftToRight) along else count - along) - 0.5f).coerceIn(0f, count - 1f)
    }

    fun tabAt(x: Float): Int = pillAt(x).roundToInt()
}
