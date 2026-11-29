package com.example.calcstudiopro.functions.graph.render

import com.example.calcstudiopro.domain.functions.analysis.LineAvailability
import com.example.calcstudiopro.domain.functions.analysis.LineEquation
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudyId
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisReference
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisType
import com.example.calcstudiopro.functions.graph.FunctionGraphMode
import com.example.calcstudiopro.functions.graph.FunctionGraphNavigationViewModel
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory
import com.example.calcstudiopro.statistics.graph.model.AxisRange
import com.example.calcstudiopro.statistics.graph.model.GraphViewport
import com.example.calcstudiopro.statistics.graph.model.PlotRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FunctionGraphAnalysisOverlaysTest {
    private val reference = FunctionGraphAnalysisReference(1, "math-id", FunctionGraphAnalysisType.FUNCTION_STUDY, partial = true)
    private val viewport = GraphViewport(AxisRange(-2.0, 2.0), AxisRange(-2.0, 2.0))
    private val plot = PlotRect(10.0, 20.0, 400.0, 200.0)

    @Test fun onlyEnabledCategoriesAreProjectedAndEveryPointKeepsItsStatusAndPartialFlag() {
        val root = point("r", FunctionGraphOverlayCategory.ROOTS, 0.0, 0.0, FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY)
        val uncertain = point("u", FunctionGraphOverlayCategory.ROOTS, 1.0, 1.0, FunctionGraphOverlayPointStatus.UNCERTAIN)
            .copy(searchPartial = true, confidence = FunctionGraphOverlayConfidence.INDETERMINATE)
        val crossing = point("i", FunctionGraphOverlayCategory.INTERSECTIONS, 0.0, 1.5, FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY)
        val overlays = FunctionGraphAnalysisOverlays(reference, listOf(root, uncertain, crossing))

        val hidden = FunctionGraphAnalysisOverlayGeometryBuilder.build(overlays, emptySet(), viewport, plot)
        val rootsOnly = FunctionGraphAnalysisOverlayGeometryBuilder.build(overlays, setOf(FunctionGraphOverlayCategory.ROOTS), viewport, plot)

        assertTrue(hidden.points.isEmpty())
        assertEquals(listOf("r", "u"), rootsOnly.points.map { it.point.id })
        assertEquals(FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY, rootsOnly.points[0].point.status)
        assertTrue(rootsOnly.points[1].point.searchPartial)
        assertEquals(FunctionGraphOverlayConfidence.INDETERMINATE, rootsOnly.points[1].point.confidence)
    }

    @Test fun overlayPaletteIsIndependentAndPartialSearchDoesNotHollowValidatedPoints() {
        val partialValidated = point("partial", FunctionGraphOverlayCategory.ROOTS, 0.0, 0.0)
            .copy(searchPartial = true)
        val sampledCandidate = point("sampled", FunctionGraphOverlayCategory.EXTREMA, 1.0, 1.0,
            FunctionGraphOverlayPointStatus.DETECTED_NUMERICALLY)
        assertFalse(partialValidated.isUncertainMarker())
        assertTrue(sampledCandidate.isUncertainMarker())
        val expected = mapOf(
            FunctionGraphOverlayCategory.ROOTS to (0xFF4ADE80L to FunctionGraphOverlayMarkerShape.CIRCLE),
            FunctionGraphOverlayCategory.INTERSECTIONS to (0xFFFACC15L to FunctionGraphOverlayMarkerShape.DIAMOND),
            FunctionGraphOverlayCategory.EXTREMA to (0xFF60A5FAL to FunctionGraphOverlayMarkerShape.SQUARE),
            FunctionGraphOverlayCategory.INFLECTIONS to (0xFFE879F9L to FunctionGraphOverlayMarkerShape.TRIANGLE),
            FunctionGraphOverlayCategory.TANGENT to (0xFF22D3EEL to FunctionGraphOverlayMarkerShape.NONE),
            FunctionGraphOverlayCategory.NORMAL to (0xFFF472B6L to FunctionGraphOverlayMarkerShape.NONE)
        )
        expected.forEach { (category, style) ->
            assertEquals(style.first, FunctionGraphOverlayStyles.forCategory(category).colorArgb)
            assertEquals(style.second, FunctionGraphOverlayStyles.forCategory(category).markerShape)
        }
        assertEquals(FunctionGraphOverlayLineStyle.SOLID, FunctionGraphOverlayStyles.forCategory(FunctionGraphOverlayCategory.TANGENT).lineStyle)
        assertEquals(FunctionGraphOverlayLineStyle.DASHED, FunctionGraphOverlayStyles.forCategory(FunctionGraphOverlayCategory.NORMAL).lineStyle)
    }

    @Test fun lineFormsAreClippedToTheVisibleWindowAndUnavailableLinesAreOmitted() {
        val lines = listOf(
            line("h", FunctionGraphOverlayCategory.TANGENT, LineEquation.Horizontal(1.0)),
            line("v", FunctionGraphOverlayCategory.NORMAL, LineEquation.Vertical(0.5)),
            line("s", FunctionGraphOverlayCategory.TANGENT, LineEquation.SlopeIntercept(1.0, 0.0)),
            line("pd", FunctionGraphOverlayCategory.NORMAL, LineEquation.PointDirection(
                com.example.calcstudiopro.domain.functions.analysis.ContactPoint(0.0, 0.0), 0.0, 1.0
            )),
            line("no", FunctionGraphOverlayCategory.NORMAL, LineEquation.Horizontal(0.0), LineAvailability.NOT_DEFINED)
        )
        val enabled = setOf(FunctionGraphOverlayCategory.TANGENT, FunctionGraphOverlayCategory.NORMAL)
        val rendered = FunctionGraphAnalysisOverlayGeometryBuilder.build(
            FunctionGraphAnalysisOverlays(reference, lines = lines), enabled, viewport, plot
        )

        assertEquals(setOf("h", "v", "s", "pd"), rendered.lines.map { it.line.id }.toSet())
        rendered.lines.forEach {
            val xRange = plot.left..(plot.left + plot.width)
            val yRange = plot.top..(plot.top + plot.height)
            assertTrue(it.x1 in xRange && it.x2 in xRange)
            assertTrue(it.y1 in yRange && it.y2 in yRange)
        }
        assertEquals(70.0, rendered.lines.first { it.line.id == "h" }.y1, 1e-9)
        assertEquals(260.0, rendered.lines.first { it.line.id == "v" }.x1, 1e-9)
    }

    @Test fun viewportChangesOnlyProjectionAndHitTesterReturnsAllOverlappingPoints() {
        val points = listOf(
            point("b", FunctionGraphOverlayCategory.EXTREMA, 0.5, 0.5),
            point("a", FunctionGraphOverlayCategory.INFLECTIONS, 0.5, 0.5)
        )
        val overlays = FunctionGraphAnalysisOverlays(reference, points)
        val first = FunctionGraphAnalysisOverlayGeometryBuilder.build(overlays, points.map { it.category }.toSet(), viewport, plot)
        val zoomed = FunctionGraphAnalysisOverlayGeometryBuilder.build(overlays, points.map { it.category }.toSet(),
            GraphViewport(AxisRange(-1.0, 1.0), AxisRange(-1.0, 1.0)), plot)
        assertEquals(points.map { it.x to it.y }, first.points.map { it.point.x to it.point.y })
        assertTrue(first.points.first().x != zoomed.points.first().x || first.points.first().y != zoomed.points.first().y)
        val overlaps = FunctionGraphOverlayHitTester.candidatesNear(first.points, first.points.first().x, first.points.first().y, 1.0)
        assertEquals(listOf("a", "b"), overlaps.map { it.point.id })
        assertTrue(FunctionGraphOverlayHitTester.candidatesNear(first.points, Double.NaN, 0.0, 10.0).isEmpty())
        val placements = FunctionGraphOverlayMarkerLayout.place(first.points)
        assertEquals(placements[0].markerX, placements[1].markerX, 0.0)
        assertEquals(placements[0].markerY, placements[1].markerY, 0.0)
        assertEquals(setOf(0, 1), placements.map { it.concentricIndex }.toSet())
        assertTrue(placements.all { it.concentricCount == 2 })
        assertEquals(first.points.map { it.point.x }, placements.map { it.projected.point.x })
        assertEquals(first.points.map { it.point.y }, placements.map { it.projected.point.y })
    }

    @Test fun hitResolutionChoosesNearestUnlessCandidatesAreGenuinelyAmbiguous() {
        val points = listOf(
            FunctionGraphOverlayScreenPoint(point("near", FunctionGraphOverlayCategory.ROOTS, 0.0, 0.0), 100.0, 100.0),
            FunctionGraphOverlayScreenPoint(point("far", FunctionGraphOverlayCategory.EXTREMA, 1.0, 1.0), 118.0, 100.0),
            FunctionGraphOverlayScreenPoint(point("outside", FunctionGraphOverlayCategory.INFLECTIONS, 2.0, 2.0), 140.0, 100.0)
        )
        val near = FunctionGraphOverlayHitTester.resolveNear(points, 102.0, 100.0, 24.0, 6.0)
        assertTrue(near is FunctionGraphOverlayHitTester.Resolution.Selected)
        assertEquals("near", (near as FunctionGraphOverlayHitTester.Resolution.Selected).candidate.point.id)
        val ambiguous = FunctionGraphOverlayHitTester.resolveNear(points.take(2), 109.0, 100.0, 24.0, 6.0)
        assertTrue(ambiguous is FunctionGraphOverlayHitTester.Resolution.Ambiguous)
        assertEquals(listOf("far", "near"), (ambiguous as FunctionGraphOverlayHitTester.Resolution.Ambiguous).candidates.map { it.point.id })
        assertTrue(FunctionGraphOverlayHitTester.resolveNear(points, 141.0, 100.0, 24.0, 6.0) is FunctionGraphOverlayHitTester.Resolution.Selected)
        assertEquals(72.0, FunctionGraphOverlayHitTester.radiusPixels(24.0, 3.0), 0.0)
        assertEquals(24.0, FunctionGraphOverlayHitTester.radiusPixels(24.0, 1.0), 0.0)
        assertEquals(FunctionGraphOverlayHitTester.Resolution.None,
            FunctionGraphOverlayHitTester.resolveNear(points, 200.0, 200.0, 24.0, 6.0))
    }

    @Test fun overlayCategoriesStartDisabledAndStaleContextClearsSelections() {
        val navigation = FunctionGraphNavigationViewModel()
        val context = com.example.calcstudiopro.functions.graph.FunctionGraphOpenContext.analysis(
            FunctionStudyId("overlays"), listOf(FunctionSlotId.F1), reference, "math-id",
            interval = com.example.calcstudiopro.domain.functions.analysis.SearchInterval(-1.0, 1.0)
        )
        navigation.openAnalysis(context)
        assertTrue(navigation.overlayState.value.enabled.isEmpty())
        navigation.updateOverlayAvailability(reference,
            FunctionGraphOverlayCategory.entries.associateWith { FunctionGraphOverlayAvailability.NO_USABLE_RESULT }
                .toMutableMap().apply { this[FunctionGraphOverlayCategory.EXTREMA] = FunctionGraphOverlayAvailability.PARTIAL }, true)
        navigation.setOverlayEnabled(FunctionGraphOverlayCategory.EXTREMA, true)
        assertEquals(setOf(FunctionGraphOverlayCategory.EXTREMA), navigation.overlayState.value.enabled)

        navigation.updateOverlayAvailability(reference, navigation.overlayState.value.availability, compatible = false)
        assertTrue(navigation.overlayState.value.enabled.isEmpty())
        assertTrue(navigation.overlayState.value.availability.values.all { it == FunctionGraphOverlayAvailability.INCOMPATIBLE_CONTEXT })
        navigation.openGeneral()
        assertEquals(FunctionGraphMode.GENERAL, navigation.context.value.mode)
        assertTrue(navigation.overlayState.value.enabled.isEmpty())
        assertFalse(navigation.overlayState.value.availability.values.any { it == FunctionGraphOverlayAvailability.AVAILABLE })
    }

    private fun point(
        id: String,
        category: FunctionGraphOverlayCategory,
        x: Double,
        y: Double,
        status: FunctionGraphOverlayPointStatus = FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY
    ) = FunctionGraphAnalysisPoint(id, category, listOf(FunctionSlotId.F1), x, y, status,
        if (status == FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY) FunctionGraphOverlayConfidence.NUMERICALLY_VALIDATED
        else FunctionGraphOverlayConfidence.SAMPLED_EVIDENCE)

    private fun line(
        id: String,
        category: FunctionGraphOverlayCategory,
        equation: LineEquation,
        availability: LineAvailability = LineAvailability.AVAILABLE
    ) = FunctionGraphAnalysisLine(id, category, FunctionSlotId.F1, equation, availability)
}
