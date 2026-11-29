package com.example.calcstudiopro.functions.graph.render

import com.example.calcstudiopro.domain.functions.analysis.LineAvailability
import com.example.calcstudiopro.domain.functions.analysis.LineEquation
import com.example.calcstudiopro.domain.functions.analysis.SearchInterval
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisReference
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory
import java.util.Collections

enum class FunctionGraphOverlayPointStatus { VALIDATED_NUMERICALLY, DETECTED_NUMERICALLY, UNCERTAIN, INDETERMINATE }
enum class FunctionGraphOverlayConfidence { NUMERICALLY_VALIDATED, STRUCTURALLY_ESTABLISHED, SAMPLED_EVIDENCE, INDETERMINATE }
enum class FunctionGraphOverlayMarkerShape { CIRCLE, DIAMOND, SQUARE, TRIANGLE, NONE }
enum class FunctionGraphOverlayLineStyle { SOLID, DASHED }

data class FunctionGraphOverlayStyle(val colorArgb: Long, val markerShape: FunctionGraphOverlayMarkerShape,
                                     val lineStyle: FunctionGraphOverlayLineStyle = FunctionGraphOverlayLineStyle.SOLID)

/** Dedicated overlay palette, deliberately independent from persisted function colors. */
object FunctionGraphOverlayStyles {
    fun forCategory(category: FunctionGraphOverlayCategory): FunctionGraphOverlayStyle = when (category) {
        FunctionGraphOverlayCategory.ROOTS -> FunctionGraphOverlayStyle(0xFF4ADE80, FunctionGraphOverlayMarkerShape.CIRCLE)
        FunctionGraphOverlayCategory.INTERSECTIONS -> FunctionGraphOverlayStyle(0xFFFACC15, FunctionGraphOverlayMarkerShape.DIAMOND)
        FunctionGraphOverlayCategory.EXTREMA -> FunctionGraphOverlayStyle(0xFF60A5FA, FunctionGraphOverlayMarkerShape.SQUARE)
        FunctionGraphOverlayCategory.INFLECTIONS -> FunctionGraphOverlayStyle(0xFFE879F9, FunctionGraphOverlayMarkerShape.TRIANGLE)
        FunctionGraphOverlayCategory.TANGENT -> FunctionGraphOverlayStyle(0xFF22D3EE, FunctionGraphOverlayMarkerShape.NONE)
        FunctionGraphOverlayCategory.NORMAL -> FunctionGraphOverlayStyle(0xFFF472B6, FunctionGraphOverlayMarkerShape.NONE, FunctionGraphOverlayLineStyle.DASHED)
    }
}

fun FunctionGraphAnalysisPoint.isUncertainMarker(): Boolean =
    status == FunctionGraphOverlayPointStatus.UNCERTAIN || status == FunctionGraphOverlayPointStatus.INDETERMINATE ||
        confidence == FunctionGraphOverlayConfidence.SAMPLED_EVIDENCE || confidence == FunctionGraphOverlayConfidence.INDETERMINATE

data class FunctionGraphAnalysisPoint(
    val id: String,
    val category: FunctionGraphOverlayCategory,
    val functionIds: List<FunctionSlotId>,
    val x: Double,
    val y: Double,
    val status: FunctionGraphOverlayPointStatus,
    val confidence: FunctionGraphOverlayConfidence,
    val diagnostic: String? = null,
    val searchPartial: Boolean = false,
    val detailLabel: String? = null,
    val analyzedInterval: SearchInterval? = null
) {
    init {
        require(id.isNotBlank() && functionIds.isNotEmpty())
        require(x.isFinite() && y.isFinite())
    }
}

data class FunctionGraphAnalysisLine(
    val id: String,
    val category: FunctionGraphOverlayCategory,
    val functionId: FunctionSlotId,
    val equation: LineEquation,
    val availability: LineAvailability,
    val diagnostic: String? = null
) {
    init { require(id.isNotBlank()) }
}

/** Render-only projection of one still-current analysis result. Coordinates remain mathematical. */
class FunctionGraphAnalysisOverlays(
    val reference: FunctionGraphAnalysisReference,
    points: List<FunctionGraphAnalysisPoint> = emptyList(),
    lines: List<FunctionGraphAnalysisLine> = emptyList()
) {
    val points: List<FunctionGraphAnalysisPoint> = Collections.unmodifiableList(ArrayList(points))
    val lines: List<FunctionGraphAnalysisLine> = Collections.unmodifiableList(ArrayList(lines))
}

data class FunctionGraphOverlayScreenPoint(val point: FunctionGraphAnalysisPoint, val x: Double, val y: Double)
data class FunctionGraphOverlayScreenLine(val line: FunctionGraphAnalysisLine, val x1: Double, val y1: Double, val x2: Double, val y2: Double)

class FunctionGraphAnalysisOverlayGeometry(
    points: List<FunctionGraphOverlayScreenPoint>,
    lines: List<FunctionGraphOverlayScreenLine>
) {
    val points: List<FunctionGraphOverlayScreenPoint> = Collections.unmodifiableList(ArrayList(points))
    val lines: List<FunctionGraphOverlayScreenLine> = Collections.unmodifiableList(ArrayList(lines))
}
