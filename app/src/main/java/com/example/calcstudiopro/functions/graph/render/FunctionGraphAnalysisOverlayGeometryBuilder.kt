package com.example.calcstudiopro.functions.graph.render

import com.example.calcstudiopro.domain.functions.analysis.LineAvailability
import com.example.calcstudiopro.domain.functions.analysis.LineEquation
import com.example.calcstudiopro.statistics.graph.domain.GraphTransform
import com.example.calcstudiopro.statistics.graph.model.DataPoint
import com.example.calcstudiopro.statistics.graph.model.GraphViewport
import com.example.calcstudiopro.statistics.graph.model.PlotRect
import kotlin.math.hypot

/** Projects only enabled analysis decorations; it never evaluates an expression or changes viewport data. */
object FunctionGraphAnalysisOverlayGeometryBuilder {
    fun build(
        overlays: FunctionGraphAnalysisOverlays?,
        enabled: Set<com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory>,
        viewport: GraphViewport,
        plot: PlotRect
    ): FunctionGraphAnalysisOverlayGeometry {
        if (overlays == null || enabled.isEmpty()) return FunctionGraphAnalysisOverlayGeometry(emptyList(), emptyList())
        val transform = GraphTransform(viewport, plot)
        val points = overlays.points.asSequence()
            .filter { it.category in enabled && it.x in viewport.x.minimum..viewport.x.maximum && it.y in viewport.y.minimum..viewport.y.maximum }
            .mapNotNull { point ->
                val screen = transform.dataToScreen(DataPoint(point.x, point.y))
                if (screen.x.isFinite() && screen.y.isFinite()) FunctionGraphOverlayScreenPoint(point, screen.x, screen.y) else null
            }.toList()
        val lines = overlays.lines.asSequence()
            .filter { it.category in enabled && it.availability == LineAvailability.AVAILABLE }
            .mapNotNull { line -> clippedEndpoints(line.equation, viewport)?.let { (first, second) ->
                val a = transform.dataToScreen(first)
                val b = transform.dataToScreen(second)
                if (a.x.isFinite() && a.y.isFinite() && b.x.isFinite() && b.y.isFinite())
                    FunctionGraphOverlayScreenLine(line, a.x, a.y, b.x, b.y) else null
            } }.toList()
        return FunctionGraphAnalysisOverlayGeometry(points, lines)
    }

    private fun clippedEndpoints(equation: LineEquation, viewport: GraphViewport): Pair<DataPoint, DataPoint>? {
        val (px, py, dx, dy) = when (equation) {
            is LineEquation.Horizontal -> listOf(0.0, equation.y, 1.0, 0.0)
            is LineEquation.Vertical -> listOf(equation.x, 0.0, 0.0, 1.0)
            is LineEquation.SlopeIntercept -> {
                val norm = hypot(1.0, equation.slope)
                if (!norm.isFinite() || norm == 0.0) return null
                listOf(0.0, equation.intercept, 1.0 / norm, equation.slope / norm)
            }
            is LineEquation.PointDirection -> {
                val norm = hypot(equation.dx, equation.dy)
                if (!norm.isFinite() || norm == 0.0) return null
                listOf(equation.point.x, equation.point.y, equation.dx / norm, equation.dy / norm)
            }
        }
        if (listOf(px, py, dx, dy).any { !it.isFinite() }) return null
        var low = Double.NEGATIVE_INFINITY
        var high = Double.POSITIVE_INFINITY
        fun constrain(origin: Double, direction: Double, minimum: Double, maximum: Double): Boolean {
            if (direction == 0.0) return origin in minimum..maximum
            val first = (minimum - origin) / direction
            val second = (maximum - origin) / direction
            if (first.isNaN() || second.isNaN()) return false
            low = maxOf(low, minOf(first, second))
            high = minOf(high, maxOf(first, second))
            return low <= high
        }
        if (!constrain(px, dx, viewport.x.minimum, viewport.x.maximum) ||
            !constrain(py, dy, viewport.y.minimum, viewport.y.maximum) ||
            !low.isFinite() || !high.isFinite()) return null
        val first = DataPoint(px + low * dx, py + low * dy)
        val second = DataPoint(px + high * dx, py + high * dy)
        if (listOf(first.x, first.y, second.x, second.y).any { !it.isFinite() }) return null
        return first to second
    }
}

/** Returns every nearby marker in distance order so the UI can resolve overlaps explicitly. */
object FunctionGraphOverlayHitTester {
    sealed interface Resolution {
        data object None : Resolution
        data class Selected(val candidate: FunctionGraphOverlayScreenPoint) : Resolution
        data class Ambiguous(val candidates: List<FunctionGraphOverlayScreenPoint>) : Resolution
    }

    fun radiusPixels(radiusDp: Double, density: Double): Double {
        require(radiusDp.isFinite() && radiusDp >= 0.0 && density.isFinite() && density > 0.0)
        return radiusDp * density
    }

    fun resolveNear(
        points: List<FunctionGraphOverlayScreenPoint>,
        touchX: Double,
        touchY: Double,
        radiusPixels: Double,
        ambiguityGapPixels: Double
    ): Resolution {
        if (!ambiguityGapPixels.isFinite() || ambiguityGapPixels < 0.0) return Resolution.None
        val ranked = candidatesNear(points, touchX, touchY, radiusPixels)
            .map { point -> hypot(point.x - touchX, point.y - touchY) to point }
        if (ranked.isEmpty()) return Resolution.None
        if (ranked.size == 1 || ranked[1].first - ranked[0].first > ambiguityGapPixels) {
            return Resolution.Selected(ranked.first().second)
        }
        val nearestDistance = ranked.first().first
        return Resolution.Ambiguous(ranked.takeWhile { it.first - nearestDistance <= ambiguityGapPixels }.map { it.second })
    }

    fun candidatesNear(
        points: List<FunctionGraphOverlayScreenPoint>,
        touchX: Double,
        touchY: Double,
        radiusPixels: Double
    ): List<FunctionGraphOverlayScreenPoint> {
        if (!touchX.isFinite() || !touchY.isFinite() || !radiusPixels.isFinite() || radiusPixels < 0.0) return emptyList()
        return points.mapNotNull { point ->
            val distance = hypot(point.x - touchX, point.y - touchY)
            if (distance <= radiusPixels) distance to point else null
        }.sortedWith(compareBy<Pair<Double, FunctionGraphOverlayScreenPoint>> { it.first }.thenBy { it.second.point.id })
            .map { it.second }
    }
}

data class FunctionGraphOverlayMarkerPlacement(
    val projected: FunctionGraphOverlayScreenPoint,
    val markerX: Double,
    val markerY: Double,
    val concentricIndex: Int = 0,
    val concentricCount: Int = 1
)

/** Assigns concentric layers to coincident markers while retaining their exact common screen center. */
object FunctionGraphOverlayMarkerLayout {
    fun place(points: List<FunctionGraphOverlayScreenPoint>): List<FunctionGraphOverlayMarkerPlacement> {
        fun coordinateBits(value: Double) = if (value == 0.0) 0L else value.toBits()
        return points.groupBy { coordinateBits(it.point.x) to coordinateBits(it.point.y) }.values.flatMap { group ->
            val ordered = group.sortedWith(compareBy<FunctionGraphOverlayScreenPoint> { it.point.category.ordinal }.thenBy { it.point.id })
            ordered.mapIndexed { index, point ->
                FunctionGraphOverlayMarkerPlacement(point, point.x, point.y, index, ordered.size)
            }
        }
    }
}
