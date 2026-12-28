package io.github.ducanhdz208.knock.ui.parts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The app's own symbols, drawn on a 24 by 24 grid. Many are circles, like the peephole. */
object Icons {

    private val ink = SolidColor(Color.Black)

    private fun icon(name: String, build: ImageVector.Builder.() -> Unit) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

    private fun ImageVector.Builder.line(path: String, width: Float = 2.2f) = addPath(
        addPathNodes(path), stroke = ink, strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    )

    private fun ImageVector.Builder.solid(path: String) = addPath(addPathNodes(path), fill = ink)

    private fun circle(x: Float, y: Float, r: Float) =
        "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    val Plus = icon("plus") { line("M12 5V19M5 12H19", 2.4f) }
    val Cross = icon("cross") { line("M6 6L18 18M18 6L6 18", 2.4f) }
    val ChevronRight = icon("next") { line("M8.5 4.5L16 12L8.5 19.5", 2.8f) }
    val ChevronLeft = icon("back") { line("M15.5 4L7.5 12L15.5 20", 2.4f) }
    val ArrowUp = icon("send") { line("M12 19.5V5M5.8 11.2L12 5L18.2 11.2", 2.6f) }
    val Check = icon("check") { line("M5 12.8L10 17.6L19.2 7", 2.6f) }
    val Search = icon("search") { line(circle(10.5f, 10.5f, 6.3f) + "M15.3 15.3L20 20") }

    val Doors = icon("doors") {
        solid(circle(7.2f, 7.2f, 4f) + circle(16.8f, 7.2f, 4f) + circle(7.2f, 16.8f, 4f) + circle(16.8f, 16.8f, 4f))
    }
    val Timer = icon("timer") { line(circle(12f, 12f, 8.6f) + "M12 7.2V12L15.2 14.2", 2.4f) }
    val Eye = icon("eye") {
        line(circle(12f, 12f, 8.6f), 2.4f)
        solid(circle(12f, 12f, 3.9f))
    }

    val Lock = icon("lock") {
        line("M8 11V8.2a4 4 0 0 1 8 0V11", 2.2f)
        solid("M7.2 10.4h9.6a2.4 2.4 0 0 1 2.4 2.4v5.4a2.4 2.4 0 0 1 -2.4 2.4h-9.6a2.4 2.4 0 0 1 -2.4 -2.4v-5.4a2.4 2.4 0 0 1 2.4 -2.4z")
    }
    val Moon = icon("moon") { solid("M20.4 14.6A8.8 8.8 0 1 1 9.4 3.6a7.2 7.2 0 0 0 11 11z") }
    val Phone = icon("phone") {
        line("M8.6 3h6.8a2.4 2.4 0 0 1 2.4 2.4v13.2a2.4 2.4 0 0 1 -2.4 2.4h-6.8a2.4 2.4 0 0 1 -2.4 -2.4V5.4A2.4 2.4 0 0 1 8.6 3zM10.8 17.8h2.4", 2f)
    }
    val Cloud = icon("cloud") {
        line("M7.4 18.4a4.4 4.4 0 0 1 -0.5 -8.77a5.6 5.6 0 0 1 10.75 1.2a3.8 3.8 0 0 1 -0.45 7.57z", 2f)
    }
    val Bars = icon("bars") { line("M5.5 19V13M12 19V5M18.5 19V9.5", 3f) }
    val Bell = icon("bell") {
        solid("M12 3.2a5.8 5.8 0 0 0 -5.8 5.8v3.6l-1.5 2.9a1 1 0 0 0 0.9 1.5h12.8a1 1 0 0 0 0.9 -1.5l-1.5 -2.9V9A5.8 5.8 0 0 0 12 3.2z")
        solid("M9.6 18.4a2.5 2.5 0 0 0 4.8 0z")
    }
    val Shield = icon("shield") {
        line("M12 3.4l7 2.5v5.4c0 4.4 -2.9 7.5 -7 9.3c-4.1 -1.8 -7 -4.9 -7 -9.3V5.9z", 2f)
        line("M9 11.9l2.2 2.2l3.9 -4.2", 2f)
    }
    val Globe = icon("globe") {
        line(circle(12f, 12f, 8.8f) + "M3.4 12H20.6", 2f)
        line("M12 3.2c2.9 2.6 4.1 5.6 4.1 8.8s-1.2 6.2 -4.1 8.8c-2.9 -2.6 -4.1 -5.6 -4.1 -8.8s1.2 -6.2 4.1 -8.8z", 2f)
    }
    val Download = icon("download") { line("M12 4V14.6M7.2 10.2L12 15L16.8 10.2M5 19.6H19", 2.3f) }
    val Colours = icon("colours") { line(circle(12f, 8.6f, 5.2f) + circle(8.4f, 14.8f, 5.2f) + circle(15.6f, 14.8f, 5.2f), 2.1f) }
    val Info = icon("info") { line(circle(12f, 12f, 8.8f) + "M12 11.4V16.2M12 7.9V7.95", 2.2f) }
}
