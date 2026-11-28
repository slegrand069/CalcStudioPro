package com.example.calcstudiopro.functions.analysis.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.domain.StudyValidationResult
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test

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
        composeRule.onNodeWithText("Abscisse valide · prêt pour l'actualisation automatique").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-help").performClick()
        composeRule.onNodeWithText("À propos des analyses").assertIsDisplayed()
    }

    @Test fun debugExamplesAreExplicitlyMarkedAndPartialListsAreVirtualized() {
        val draft = FunctionStudy.newWorkingSession().withDraft(FunctionSlotId.F1, "x^2-4")
        val study = (draft.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        composeRule.setContent {
            CalcStudioProTheme {
                FunctionAnalysisScreen(study, onBack = {})
            }
        }
        composeRule.onNodeWithTag("analysis-demo-example").performClick()
        composeRule.onNodeWithText("Données de démonstration — aucun moteur n’a calculé ces valeurs.").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-demo-partial").performClick()
        composeRule.onNodeWithText("Recherche partielle · 320 exemples illustratifs").assertIsDisplayed()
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

    @Test fun intersectionDemoShowsBothCoordinatesNotOnlyAbscissas() {
        var study = FunctionStudy.newWorkingSession()
        listOf(FunctionSlotId.F1 to "x^2", FunctionSlotId.F2 to "2").forEach { (id, expression) ->
            val draft = study.withDraft(id, expression)
            study = (draft.validateFunction(id, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        }
        composeRule.setContent { CalcStudioProTheme { FunctionAnalysisScreen(study, onBack = {}) } }
        composeRule.onNodeWithTag("analysis-mode-intersections").performClick()
        composeRule.onNodeWithTag("analysis-demo-example").performScrollTo().performClick()
        composeRule.onNodeWithText("Intersections — exemples de x² et 2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-content").performScrollToNode(hasText("P₁ ≈", substring = true))
        composeRule.onNodeWithText("P₁ ≈", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-content").performScrollToNode(hasText("P₂ ≈", substring = true))
        composeRule.onNodeWithText("P₂ ≈", substring = true).assertIsDisplayed()
    }

    @Test fun variationAndCurvatureExamplesUseAlignedTraditionalTables() {
        val draft = FunctionStudy.newWorkingSession().withDraft(FunctionSlotId.F1, "x^3-3x")
        val study = (draft.validateFunction(FunctionSlotId.F1, MathExpressionEngine()) as StudyValidationResult.Accepted).study
        composeRule.setContent { CalcStudioProTheme { FunctionAnalysisScreen(study, onBack = {}) } }
        composeRule.onNodeWithTag("analysis-family-${FunctionAnalysisFamily.FUNCTION_STUDY.name}").performClick()
        composeRule.onNodeWithTag("analysis-demo-example").performScrollTo().performClick()
        composeRule.onNodeWithTag("analysis-expand-Tableau de variations").performScrollTo().performClick()
        composeRule.onNodeWithTag("analysis-variation-table").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("−110").assertIsDisplayed()
        composeRule.onNodeWithText("−1").assertIsDisplayed()
        composeRule.onAllNodesWithText("↗").assertCountEquals(2)
        composeRule.onNodeWithTag("analysis-expand-Convexité et concavité").performScrollTo().performClick()
        composeRule.onNodeWithTag("analysis-curvature-table").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Concave").assertIsDisplayed()
        composeRule.onNodeWithText("Convexe").assertIsDisplayed()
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
        composeRule.onNodeWithText("Formulaire valide. Le calcul réel sera raccordé en F4.5b.").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-mode-intersections").performClick()
        composeRule.onNodeWithTag("analysis-function-second").assertIsNotEnabled()
        composeRule.onNodeWithTag("analysis-search").assertIsNotEnabled()
        composeRule.onNodeWithTag("analysis-selection-error").assertIsDisplayed()
        composeRule.onAllNodesWithText("Formulaire valide. Le calcul réel sera raccordé en F4.5b.").assertCountEquals(0)
    }
}
