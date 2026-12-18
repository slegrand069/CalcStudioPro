package com.example.calcstudiopro

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.calcstudiopro.settings.ContinuedFractionSettings
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsNavigationTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetSettings() = resetSettingsToDefaults()

    @After
    fun restoreSettings() = resetSettingsToDefaults()

    @Test
    fun opensSettingsShowsDefaultsAndBackPreservesExpression() {
        tap("2")
        tap("+")
        composeRule.onNodeWithTag("calculator-settings").performClick()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        assertEditableText("settings-tolerance", "1e-8")
        assertEditableText("settings-max-denominator", "10000")
        assertEditableText("settings-max-iterations", "64")
        composeRule.onNodeWithTag("settings-presentation-FRACTION").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-angle-DEGREES").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-notation-STANDARD").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-back").performClick()
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("2+")
    }

    @Test
    fun editsToleranceAndChangeSurvivesNavigation() {
        composeRule.onNodeWithTag("calculator-settings").performClick()
        composeRule.onNodeWithTag("settings-tolerance").performTextClearance()
        composeRule.onNodeWithTag("settings-tolerance").performTextInput("1e-8")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings-back").performClick()
        composeRule.onNodeWithTag("calculator-settings").performClick()
        assertEditableText("settings-tolerance", "1e-8")
    }

    @Test
    fun angleAndNotationChoicesPersistAndApplyToCalculator() {
        composeRule.onNodeWithTag("calculator-angle-toggle").performClick()
        composeRule.onNodeWithTag("calculator-number-format-toggle").performClick()

        composeRule.onNodeWithTag("calculator-angle-toggle").assertTextEquals("RAD")
        composeRule.onNodeWithTag("calculator-number-format-toggle").assertTextEquals("SCI")

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calculator-angle-toggle").assertTextEquals("RAD")
        composeRule.onNodeWithTag("calculator-number-format-toggle").assertTextEquals("SCI")

        composeRule.onNodeWithTag("calculator-settings").performClick()
        composeRule.onNodeWithTag("settings-angle-RADIANS").assertDoesNotExist()
        composeRule.onNodeWithTag("settings-notation-SCIENTIFIC").assertDoesNotExist()
    }

    @Test
    fun shiftEqualsTogglesFractionWithoutChangingTheExpressionEvenInScientificMode() {
        enterOneThirdAndEvaluate()
        assertResult("0.3333333333")

        composeRule.onNodeWithTag("calculator-number-format-toggle").performClick()
        composeRule.onNodeWithText("≈").assertIsDisplayed()

        tap("Shift")
        tap("=")
        assertResult("1/3")
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("1÷3")

        tap("Shift")
        tap("=")
        assertResult("0.3333333333")
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("1÷3")
    }

    @Test
    fun shiftEqualsIsTemporaryInBothPresentations() {
        enterOneThirdAndEvaluate()
        val presentation = composeRule.onNodeWithTag("calculator-result-presentation-toggle")
        presentation.assertTextEquals("DEC")
        shiftEquals()
        assertResult("1/3")
        presentation.assertTextEquals("DEC")

        presentation.performClick()
        assertResult("1/3")
        shiftEquals()
        assertResult("0.3333333333")
        presentation.assertTextEquals("FRAC")
        shiftEquals()
        assertResult("1/3")
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("1÷3")
    }

    @Test
    fun permanentPresentationFormatsLiveAndValidatedResultsWithoutChangingExpression() {
        listOf("1", "÷", "3", "+", "1", "÷", "4").forEach(::tap)
        val presentation = composeRule.onNodeWithTag("calculator-result-presentation-toggle")
        assertResult("0.5833333333")
        repeat(3) {
            presentation.performClick()
            assertResult("7/12")
            presentation.performClick()
            assertResult("0.5833333333")
        }
        presentation.performClick()
        tap("=")
        assertResult("7/12")
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("1÷3+1÷4")

        composeRule.activityRule.scenario.recreate()
        presentation.assertTextEquals("FRAC")
        assertResult("7/12")
        presentation.performClick()
        assertResult("0.5833333333")
    }

    @Test
    fun fractionHasPriorityOverSciAndFailureFallsBackToSci() {
        composeRule.onNodeWithTag("calculator-settings").performClick()
        composeRule.onNodeWithTag("settings-max-denominator").performTextClearance()
        composeRule.onNodeWithTag("settings-max-denominator").performTextInput("4")
        composeRule.onNodeWithTag("settings-back").performClick()
        composeRule.onNodeWithTag("calculator-result-presentation-toggle").performClick()
        val notation = composeRule.onNodeWithTag("calculator-number-format-toggle")
        notation.performClick()
        listOf("1", "0", "0", "0", "÷", "3").forEach(::tap)
        assertResult("1000/3")
        tap("AC")
        listOf("1", "0", "0", "0", "1", "÷", "8").forEach(::tap)
        assertResult("1,250125 × 10³")
        notation.assertTextEquals("SCI")
    }

    @Test
    fun newExpressionReleasesFractionAndTheNextCalculationUsesItsOwnValue() {
        enterOneThirdAndEvaluate()
        tap("Shift")
        tap("=")
        assertResult("1/3")

        tap("2")
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("2")
        assertResult("2")
        tap("=")
        tap("Shift")
        tap("=")
        assertResult("2/1")
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("2")
    }

    @Test
    fun approximationFailureAndMissingResultNeverReuseAnOldFraction() {
        composeRule.onNodeWithTag("calculator-settings").performClick()
        composeRule.onNodeWithTag("settings-max-denominator").performTextClearance()
        composeRule.onNodeWithTag("settings-max-denominator").performTextInput("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings-back").performClick()

        enterOneThirdAndEvaluate()
        tap("Shift")
        tap("=")
        assertResult("0.3333333333")
        composeRule.onNodeWithText("Aucune fraction conforme aux limites").assertIsDisplayed()

        tap("AC")
        tap("Shift")
        tap("=")
        composeRule.onNodeWithTag("calculator-result").assertDoesNotExist()
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals("0")
    }

    @Test
    fun divisionByZeroMessageRemainsFullyAvailableInTheCalculatorDisplay() {
        tap("2")
        tap("÷")
        tap("0")
        tap("=")
        composeRule.onNodeWithTag("calculator-error").assertIsDisplayed().assertTextEquals("Division par zéro impossible")
    }

    private fun tap(key: String) {
        val tag = if (key == "Shift") "calculator-shift-inactive" else "calculator-key-$key"
        composeRule.onNodeWithTag(tag).performClick()
    }

    private fun enterOneThirdAndEvaluate() {
        tap("1")
        tap("÷")
        tap("3")
        tap("=")
    }

    private fun shiftEquals() {
        tap("Shift")
        tap("=")
    }

    private fun assertResult(expected: String) =
        composeRule.onNodeWithTag("calculator-result").assertTextEquals(expected)

    private fun assertEditableText(tag: String, value: String) {
        composeRule.onNodeWithTag(tag).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(value))
        )
    }
}
