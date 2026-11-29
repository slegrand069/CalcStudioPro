package com.example.calcstudiopro.functions.graph.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory
import com.example.calcstudiopro.functions.graph.interaction.functionGraphGestures
import com.example.calcstudiopro.functions.graph.render.FunctionGraphAnalysisPoint
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayConfidence
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayHitTester
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayScreenPoint
import com.example.calcstudiopro.statistics.graph.model.AxisRange
import com.example.calcstudiopro.statistics.graph.model.GraphViewport
import com.example.calcstudiopro.statistics.graph.model.PlotRect
import com.example.calcstudiopro.statistics.graph.model.ScreenPoint
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FunctionGraphOverlayTapTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun tapsNearThreeMarkersChooseTheNearestAndUseDpScaledScreenCoordinates() {
        val density = composeRule.density.density.toDouble()
        val markers = listOf(50.0, 150.0, 250.0).mapIndexed { index, xDp ->
            FunctionGraphOverlayScreenPoint(
                FunctionGraphAnalysisPoint("root-$index", FunctionGraphOverlayCategory.ROOTS,
                    listOf(FunctionSlotId.F1), index.toDouble(), 0.0,
                    FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY,
                    FunctionGraphOverlayConfidence.NUMERICALLY_VALIDATED),
                xDp * density, 100.0 * density
            )
        } + FunctionGraphOverlayScreenPoint(
            FunctionGraphAnalysisPoint("extremum-center", FunctionGraphOverlayCategory.EXTREMA,
                listOf(FunctionSlotId.F1), 0.0, 0.0,
                FunctionGraphOverlayPointStatus.DETECTED_NUMERICALLY,
                FunctionGraphOverlayConfidence.SAMPLED_EVIDENCE),
            150.0 * density, 100.0 * density
        )
        var selected by mutableStateOf("")
        var pointsReady by mutableStateOf(false)
        composeRule.setContent {
            val availablePoints = if (pointsReady) markers else emptyList()
            Box(Modifier.size(300.dp, 200.dp).testTag("overlay-hit-area").functionGraphGestures(
                viewport = { GraphViewport(AxisRange(-1.0, 1.0), AxisRange(-1.0, 1.0)) },
                plot = PlotRect(0.0, 0.0, 300.0 * density, 200.0 * density),
                onViewportChange = {}, onGestureStart = {}, onGestureEnd = {}, onDoubleTap = {},
                onTap = { touch: ScreenPoint ->
                    when (val result = FunctionGraphOverlayHitTester.resolveNear(
                        availablePoints, touch.x, touch.y,
                        FunctionGraphOverlayHitTester.radiusPixels(24.0, density),
                        FunctionGraphOverlayHitTester.radiusPixels(6.0, density)
                    )) {
                        FunctionGraphOverlayHitTester.Resolution.None -> selected = "none"
                        is FunctionGraphOverlayHitTester.Resolution.Selected -> selected = result.candidate.point.id
                        is FunctionGraphOverlayHitTester.Resolution.Ambiguous -> selected = "ambiguous"
                    }
                }
            )) {
                markers.firstOrNull { it.point.id == selected }?.let { chosen ->
                    FunctionGraphOverlayInfoTooltip(chosen.point, listOf(FunctionSlotId.F1), onDismiss = { selected = "" },
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
                }
            }
            SideEffect { pointsReady = true }
        }
        val target = composeRule.onNodeWithTag("overlay-hit-area")
        target.performTouchInput { click(Offset(237.dp.toPx(), 100.dp.toPx())) }
        composeRule.runOnIdle { assertEquals("root-2", selected) }
        composeRule.onNodeWithTag("function-graph-overlay-tooltip").assertIsDisplayed()
        composeRule.onNodeWithTag("function-graph-overlay-tooltip-dismiss").performTouchInput { click() }
        composeRule.onAllNodesWithTag("function-graph-overlay-tooltip").assertCountEquals(0)
        target.performTouchInput { click(Offset(61.dp.toPx(), 108.dp.toPx())) }
        composeRule.runOnIdle { assertEquals("root-0", selected) }
        target.performTouchInput { click(Offset(150.dp.toPx(), 100.dp.toPx())) }
        composeRule.runOnIdle { assertEquals("ambiguous", selected) }
    }
}
