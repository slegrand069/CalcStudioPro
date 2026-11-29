package com.example.calcstudiopro.functions.analysis.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.domain.functions.analysis.NonIsolatedSolutions
import com.example.calcstudiopro.domain.functions.analysis.RootSearchResult
import com.example.calcstudiopro.domain.functions.analysis.RootSearchStatistics
import com.example.calcstudiopro.domain.functions.analysis.SearchInterval
import com.example.calcstudiopro.domain.functions.analysis.SearchStopReason
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryEntry
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryType
import com.example.calcstudiopro.functions.domain.StudyValidationResult
import com.example.calcstudiopro.functions.FunctionStudyViewModel
import com.example.calcstudiopro.functions.persistence.FunctionStudyStore
import com.example.calcstudiopro.functions.persistence.StudyStoreResult
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class FunctionAnalysisScreenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun exposesFourAnalysisFamiliesAndNoActionsWhenNoValidatedFunctionExists() {
        composeRule.setContent {
            CalcStudioProTheme {
                FunctionAnalysisScreen(FunctionStudy.newWorkingSession(), onBack = {})
            }
        }
        FunctionAnalysisFamily.entries.forEach { family ->
            composeRule.onNodeWithTag("analysis-family-${family.name}").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("analysis-search").assertIsNotEnabled()
        composeRule.onNodeWithText("Aucune fonction disponible").assertIsDisplayed()
    }

    @Test fun pointwiseFamilyCanBeSelectedAndUsesTheSharedFunctionSelection() {
        val initial = FunctionStudy.newWorkingSession()
        val draft = initial.withDraft(FunctionSlotId.F1, "x^2")
        val study = (draft.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        composeRule.setContent {
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, onBack = {})
            }
        }
        composeRule.onNodeWithTag("analysis-family-${FunctionAnalysisFamily.DERIVATIVES.name}").performClick()
        composeRule.onNodeWithTag("analysis-point").assertIsDisplayed()
        composeRule.onNodeWithText("Actualisation automatique").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-help").performClick()
        composeRule.onNodeWithText("À propos des analyses").assertIsDisplayed()
    }

    @Test fun normalAnalysisScreenDoesNotExposeDemonstrationControlsOrFakeResults() {
        val draft = FunctionStudy.newWorkingSession().withDraft(FunctionSlotId.F1, "x^2-4")
        val study = (draft.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        composeRule.setContent {
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, onBack = {})
            }
        }
        composeRule.onAllNodesWithTag("analysis-demo-example").assertCountEquals(0)
        composeRule.onAllNodesWithTag("analysis-demo-partial").assertCountEquals(0)
        composeRule.onNodeWithText("Aucun résultat pour le moment.").assertIsDisplayed()
    }

    @Test fun historyRecallPrefillsARequestWithoutAutomaticallyStartingLongSearch() {
        val draft = FunctionStudy.newWorkingSession().withDraft(FunctionSlotId.F1, "x^2-4")
        var study = (draft.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        val entry = FunctionAnalysisHistoryEntry(
            id = "history-recall", timestampEpochMillis = 1000L, type = FunctionAnalysisHistoryType.ROOTS,
            studyId = study.id, functionSlots = listOf(FunctionSlotId.F1), expressions = mapOf(FunctionSlotId.F1 to "x^2-4"),
            parameters = emptyMap(), angleMode = study.angleMode, minimumX = -3.0, maximumX = 4.0,
            level = com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel.STANDARD
        )
        study = study.withAnalysisHistory(listOf(entry))
        var launchCount = 0
        var clearCount = 0
        composeRule.setContent {
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, onRunSearch = { _, _, _, _, _, _ -> launchCount++ },
                    onClearHistory = { clearCount++ }, onBack = {})
            }
        }
        composeRule.onNodeWithTag("analysis-history-section").performScrollTo().performClick()
        composeRule.onNodeWithTag("analysis-history-recall-history-recall").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(0, launchCount) }
        composeRule.onNodeWithTag("analysis-x-min").assertTextEquals("X min", "−3")
        composeRule.onNodeWithTag("analysis-x-max").assertTextEquals("X max", "4")
        composeRule.onNodeWithTag("analysis-history-clear").performScrollTo().performClick()
        composeRule.onNodeWithText("Effacer", useUnmergedTree = true).performClick()
        composeRule.runOnIdle { assertEquals(1, clearCount) }
    }

    @Test fun intersectionFormRequiresTwoDistinctValidatedFunctionsAndUsesGraphRange() {
        var study = FunctionStudy.newWorkingSession()
        listOf(FunctionSlotId.F1 to "x^2", FunctionSlotId.F2 to "2").forEach { (id, expression) ->
            val draft = study.withDraft(id, expression)
            study = (draft.validateFunction(id, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        }
        composeRule.setContent {
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, initialGraphXMinimum = -10.0, initialGraphXMaximum = 10.0, onBack = {})
            }
        }
        composeRule.onNodeWithTag("analysis-x-min").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-mode-intersections").performClick()
        composeRule.onNodeWithTag("analysis-function-second").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("analysis-option-f2").assertIsDisplayed()
        composeRule.onAllNodesWithTag("analysis-option-f1").assertCountEquals(0)
    }

    @Test fun intersectionSearchShowsRealCoordinatesFromTheSelectedCompiledFunctions() {
        var study = FunctionStudy.newWorkingSession()
        listOf(FunctionSlotId.F1 to "x^2", FunctionSlotId.F2 to "2").forEach { (id, expression) ->
            val draft = study.withDraft(id, expression)
            study = (draft.validateFunction(id, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        }
        val analysisViewModel = FunctionAnalysisViewModel()
        composeRule.setContent {
            val state by analysisViewModel.state.collectAsStateWithLifecycle()
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, analysisState = state,
                    onRunSearch = { source, first, second, min, max, level -> analysisViewModel.search(source, first, second, min, max, level) },
                    onCancelAnalysis = analysisViewModel::cancel,
                    onBack = {})
            }
        }
        composeRule.onNodeWithTag("analysis-mode-intersections").performClick()
        composeRule.onNodeWithTag("analysis-search").performClick()
        composeRule.waitUntil(15_000) { composeRule.onAllNodesWithText("P₁ =", substring = true).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("P₁ =", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("P₂ =", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("; 2)", substring = true).assertCountEquals(2)
        composeRule.onAllNodesWithTag("analysis-demo-example").assertCountEquals(0)
    }

    @Test fun variationAndCurvatureExamplesUseAlignedTraditionalTables() {
        val draft = FunctionStudy.newWorkingSession().withDraft(FunctionSlotId.F1, "x^3-3x")
        val study = (draft.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        val analysisViewModel = FunctionAnalysisViewModel()
        composeRule.setContent {
            val state by analysisViewModel.state.collectAsStateWithLifecycle()
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, analysisState = state,
                    onRunStudy = { source, slot, min, max, level -> analysisViewModel.study(source, slot, min, max, level) },
                    onCancelAnalysis = analysisViewModel::cancel, onBack = {})
            }
        }
        composeRule.onNodeWithTag("analysis-family-${FunctionAnalysisFamily.FUNCTION_STUDY.name}").performClick()
        composeRule.onNodeWithTag("analysis-study").performClick()
        composeRule.waitUntil(15_000) { composeRule.onAllNodesWithText("Meilleure valeur minimale observée", substring = true).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag("analysis-expand-Tableau de variations").performScrollTo().performClick()
        composeRule.onNodeWithTag("analysis-variation-table-real").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-variation-table-real-cell-2-0").assertIsDisplayed().assertTextEquals("−110")
        composeRule.onNodeWithText("−1").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-expand-Convexité et concavité").performScrollTo().performClick()
        composeRule.onNodeWithTag("analysis-curvature-table-real").performScrollTo().assertIsDisplayed()
        val intervalLabels = composeRule.onAllNodesWithTag("analysis-curvature-interval-label").fetchSemanticsNodes().map { node ->
            node.config[SemanticsProperties.Text].joinToString("")
        }
        assert("Concave" in intervalLabels) { "Libellé Concave absent des colonnes d’intervalle : $intervalLabels" }
        assert("Convexe" in intervalLabels) { "Libellé Convexe absent des colonnes d’intervalle : $intervalLabels" }
    }

    @Test fun leavingAnalysisRouteCancelsActiveSearchAndRejectsLateResult() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "analysis-route-cancel-")
        val store = FunctionStudyStore(directory, MathExpressionEngine())
        val source = (FunctionStudy.newWorkingSession().withDraft(FunctionSlotId.F1, "x^2-4")
            .validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        assert(store.saveWorkingSession(source) is StudyStoreResult.Success)
        val studyViewModel = FunctionStudyViewModel(store)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val tokenRef = AtomicReference<java.util.concurrent.atomic.AtomicBoolean?>()
        val analysisViewModel = FunctionAnalysisViewModel(scopeOverride = scope, executorOverride = { _, token ->
            tokenRef.set(token)
            started.countDown()
            try {
                check(release.await(10, TimeUnit.SECONDS))
                FunctionAnalysisResultPayload.Search(
                    RootSearchResult(
                        interval = SearchInterval(-5.0, 5.0), solutions = emptyList(), uncertainCandidates = emptyList(),
                        unresolvedZones = emptyList(), stopReason = SearchStopReason.COMPLETED_NUMERICALLY,
                        nonIsolatedSolutions = NonIsolatedSolutions.NOT_SUSPECTED,
                        statistics = RootSearchStatistics(0, 0, 1, 0, 0, 0), message = "late test result"
                    )
                )
            } finally { finished.countDown() }
        })

        try {
            composeRule.setContent {
                var routeVisible by remember { mutableStateOf(true) }
                CalcStudioProTheme {
                    if (routeVisible) FunctionAnalysisRoute(
                        viewModel = studyViewModel,
                        analysisViewModel = analysisViewModel,
                        onBack = { routeVisible = false }
                    )
                }
            }
            composeRule.onNodeWithTag("analysis-search").performClick()
            composeRule.waitUntil(10_000) { started.count == 0L }
            composeRule.onNodeWithTag("analysis-back").performClick()
            composeRule.waitUntil(5_000) { tokenRef.get()?.get() == true }
            release.countDown()
            composeRule.waitUntil(10_000) { finished.count == 0L }
            composeRule.waitUntil(10_000) { analysisViewModel.state.value is FunctionAnalysisUiState.Cancelled }
            assert(analysisViewModel.state.value !is FunctionAnalysisUiState.Available)
            assert(analysisViewModel.state.value !is FunctionAnalysisUiState.Partial)
        } finally {
            release.countDown()
            scope.cancel()
        }
    }

    @Test fun oneAvailableFunctionCannotLeaveAValidStatusWhenSwitchingToIntersections() {
        val draft = FunctionStudy.newWorkingSession().withDraft(FunctionSlotId.F1, "x^2")
        val study = (draft.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        composeRule.setContent {
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, onBack = {})
            }
        }

        composeRule.onNodeWithTag("analysis-search").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("analysis-mode-intersections").performClick()
        composeRule.onNodeWithTag("analysis-function-second").assertIsNotEnabled()
        composeRule.onNodeWithTag("analysis-search").assertIsNotEnabled()
        composeRule.onNodeWithTag("analysis-selection-error").assertIsDisplayed()
        composeRule.onAllNodesWithText("Formulaire valide", substring = true).assertCountEquals(0)
    }
}
