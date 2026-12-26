package com.example.calcstudiopro.complex

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.example.calcstudiopro.domain.ComplexNumber
import kotlin.math.*

internal val planColors = listOf(Color(0xff167ac6), Color(0xffd45735), Color(0xff29946c),
    Color(0xff9556bd), Color(0xffc28a17), Color(0xff008c99))

@Composable
internal fun ComplexPlanCanvas(scene: ComplexScene, selected: String?, onView: (ComplexViewport) -> Unit,
    onSelect: (List<Pair<ComplexSeries, ScenePoint>>) -> Unit, onMove: (String, String, ComplexNumber) -> Unit,
    modifier: Modifier = Modifier, onSize: (IntSize) -> Unit = {}) {
    val current by rememberUpdatedState(scene)
    val selection by rememberUpdatedState(selected)
    val viewAction by rememberUpdatedState(onView)
    val selectAction by rememberUpdatedState(onSelect)
    val moveAction by rememberUpdatedState(onMove)
    Canvas(modifier.fillMaxWidth().height(320.dp).onSizeChanged(onSize).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = down.position
            val hit = current.hits(start.x.toDouble(), start.y.toDouble(), size.width.toDouble(), size.height.toDouble(), 24.0)
            val movable = hit.firstOrNull { it.second.id == selection && it.first.source.kind == "manuel" }
            var moved = false
            do {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break
                val pan = event.calculatePan()
                val zoom = event.calculateZoom()
                val centroid = event.calculateCentroid(useCurrent = false)
                if (pan.getDistance() > 0.1f || abs(zoom - 1f) > 0.001f) {
                    moved = true
                    runCatching {
                        if (pressed.size == 1 && movable != null) {
                            val pos = pressed.first().position
                            moveAction(movable.first.id, movable.second.id, current.view.world(pos.x.toDouble(), pos.y.toDouble(),
                                size.width.toDouble(), size.height.toDouble()))
                        } else {
                            val v = if (zoom.isFinite() && zoom > 0 && centroid.x.isFinite() && centroid.y.isFinite())
                                current.view.zoom(zoom.toDouble(), centroid.x.toDouble(), centroid.y.toDouble(),
                                    size.width.toDouble(), size.height.toDouble()) else current.view
                            viewAction(v.pan(pan.x.toDouble(), pan.y.toDouble()))
                        }
                    }
                    event.changes.forEach { it.consume() }
                }
            } while (true)
            if (!moved) selectAction(hit)
        }
    }) {
        val w = size.width.toDouble(); val h = size.height.toDouble()
        val view = scene.view
        drawRect(Color(0xfff8fafc))
        fun point(z: ComplexNumber): Offset {
            val (x, y) = view.screen(z, w, h)
            return Offset(x.toFloat(), y.toFloat())
        }
        val raw = view.unitsPerPixel * 65
        val power = 10.0.pow(floor(log10(raw)))
        val step = (when { raw / power < 2 -> 2.0; raw / power < 5 -> 5.0; else -> 10.0 }) * power
        val left = view.re - w / 2 * view.unitsPerPixel
        val bottom = view.im - h / 2 * view.unitsPerPixel
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; textSize = 11.dp.toPx() }
        var x = ceil(left / step) * step
        repeat(150) {
            val px = (w / 2 + (x - view.re) / view.unitsPerPixel).toFloat()
            if (px in 0f..size.width) {
                drawLine(Color(0xffdce3e9), Offset(px, 0f), Offset(px, size.height))
                drawContext.canvas.nativeCanvas.drawText("%.3g".format(java.util.Locale.US, x), px + 2, size.height - 4, paint)
            }
            x += step
        }
        var y = ceil(bottom / step) * step
        repeat(150) {
            val py = (h / 2 - (y - view.im) / view.unitsPerPixel).toFloat()
            if (py in 0f..size.height) {
                drawLine(Color(0xffdce3e9), Offset(0f, py), Offset(size.width, py))
                drawContext.canvas.nativeCanvas.drawText("%.3g".format(java.util.Locale.US, y), 3f, py - 2, paint)
            }
            y += step
        }
        val origin = point(ComplexNumber(0.0, 0.0))
        if (origin.x.isFinite() && origin.y.isFinite()) {
            if (origin.x in 0f..size.width) drawLine(Color.DarkGray, Offset(origin.x, 0f), Offset(origin.x, size.height), 2f)
            if (origin.y in 0f..size.height) drawLine(Color.DarkGray, Offset(0f, origin.y), Offset(size.width, origin.y), 2f)
        }
        scene.series.filter { it.visible }.forEach { s ->
            val color = planColors[s.color.coerceIn(0, 5)]
            var previous: Offset? = null
            s.points.forEach { p ->
                val pos = p.value?.let(::point)?.takeIf {
                    it.x.isFinite() && it.y.isFinite() && abs(it.x) < 1_000_000 && abs(it.y) < 1_000_000
                }
                if (pos != null) {
                    if (s.style == SeriesStyle.LINE && previous != null) drawLine(color, previous!!, pos, 2f)
                    if (s.style == SeriesStyle.VECTORS && origin.x.isFinite() && origin.y.isFinite()) drawLine(color, origin, pos, 2f)
                    drawCircle(color, if (p.id == selected) 8f else 4f, pos)
                    if (p.id == selected && p.value != null && !p.value.isZero && origin.x.isFinite() && origin.y.isFinite()) {
                        val radius = runCatching { p.value.magnitude() / view.unitsPerPixel }.getOrNull() ?: Double.POSITIVE_INFINITY
                        if (radius.isFinite() && radius < 100000) drawCircle(color.copy(alpha = .45f), radius.toFloat(), origin,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                        val arc = (radius * .35).coerceIn(0.0, 45.0).toFloat()
                        if (arc > 0) drawArc(color, 0f, -Math.toDegrees(p.value.argument()).toFloat(), false,
                            topLeft = Offset(origin.x - arc, origin.y - arc), size = Size(2 * arc, 2 * arc),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                        drawLine(color, origin, pos, 2f)
                    }
                }
                previous = pos
            }
        }
    }
}
