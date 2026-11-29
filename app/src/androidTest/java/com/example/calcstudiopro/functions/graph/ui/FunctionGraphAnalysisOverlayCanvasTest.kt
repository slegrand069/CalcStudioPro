package com.example.calcstudiopro.functions.graph.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisReference
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisType
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory
import com.example.calcstudiopro.functions.graph.render.FunctionGraphAnalysisOverlays
import com.example.calcstudiopro.functions.graph.render.FunctionGraphAnalysisPoint
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayConfidence
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus
import com.example.calcstudiopro.functions.graph.render.FunctionGraphRenderModel
import com.example.calcstudiopro.statistics.graph.model.AxisRange
import com.example.calcstudiopro.statistics.graph.model.GraphViewport
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertTrue

class FunctionGraphAnalysisOverlayCanvasTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun canvasExposesOnlyExplicitlyEnabledAnalysisMarkersToAccessibility() {
        val reference = FunctionGraphAnalysisReference(1, "identity", FunctionGraphAnalysisType.ROOTS, partial = false)
        val point = FunctionGraphAnalysisPoint("root-0", FunctionGraphOverlayCategory.ROOTS,
            listOf(FunctionSlotId.F1), 0.0, 0.0, FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY,
            FunctionGraphOverlayConfidence.NUMERICALLY_VALIDATED)
        val overlays = FunctionGraphAnalysisOverlays(reference, listOf(point))
        val study = FunctionStudy.newWorkingSession()
        val model = FunctionGraphRenderModel.from(study, null, setOf(FunctionSlotId.F1))

        composeRule.setContent {
            CalcStudioProTheme(darkTheme = true) {
                FunctionGraphCanvas(
                    model = model,
                    viewport = GraphViewport(AxisRange(-2.0, 2.0), AxisRange(-2.0, 2.0)),
                    analysisOverlays = overlays,
                    enabledAnalysisOverlays = setOf(FunctionGraphOverlayCategory.ROOTS),
                    modifier = Modifier.fillMaxWidth().height(300.dp),
                    testTag = "overlay-canvas"
                )
            }
        }

        val canvas = composeRule.onNodeWithTag("overlay-canvas")
        canvas.assertIsDisplayed()
        composeRule.runOnIdle {
            val description = canvas.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString(" ")
            assertTrue(description.contains("Résultats d’analyse affichés : roots : 1 point(s)"))
        }
    }
}
