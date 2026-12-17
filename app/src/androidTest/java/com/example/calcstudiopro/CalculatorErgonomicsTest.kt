package com.example.calcstudiopro

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import com.example.calcstudiopro.settings.ResultPresentation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CalculatorErgonomicsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun themesBasesAndShiftKeepAvailabilityAndSelectionConsistent() {
        var dark by mutableStateOf(false)
        rule.setContent { CalcStudioProTheme(darkTheme = dark) { CalculatorScreen() } }
        for (theme in listOf(false, true)) {
            rule.runOnIdle { dark = theme }
            selected("ln", "ln")
            tap("shift-inactive")
            selected("ln", "eˣ")
            selected("STO/RCL", "RCL")
            selected("=", "≈")
            tap("shift-active")
            for (base in listOf("B2", "B8", "B16")) {
                rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals(base)
                rule.onNodeWithTag("calculator-key-ln").assertIsNotEnabled()
                rule.onNodeWithTag("calculator-key-1").assertIsEnabled()
                if (base == "B2") rule.onNodeWithTag("calculator-key-2").assertIsNotEnabled()
                if (base == "B8") rule.onNodeWithTag("calculator-key-8").assertIsNotEnabled()
                rule.onNodeWithTag("calculator-angle-toggle").assertIsNotEnabled()
            }
            rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B10")
            rule.onNodeWithTag("calculator-key-ln").assertIsEnabled()
        }
    }

    @Test
    fun displayViewportStaysAnchoredAcrossLongInputErrorAndReset() {
        var request by mutableStateOf<CalculatorInputRequest?>(null)
        rule.setContent {
            CalcStudioProTheme(darkTheme = false) {
                CalculatorScreen(recalledInput = request)
            }
        }
        val viewport = rule.onNodeWithTag("calculator-expression-viewport")
        val initial = viewport.fetchSemanticsNode().boundsInRoot.top
        val longExpression = "123456789+".repeat(30) + "÷0"
        rule.runOnIdle { request = CalculatorInputRequest(1, longExpression) }
        rule.onNodeWithTag("calculator-expression").assertTextEquals(longExpression)
        assertEquals(initial, viewport.fetchSemanticsNode().boundsInRoot.top, 0.1f)
        tap("calculator-key-=")
        rule.onNodeWithTag("calculator-error").assertTextEquals("Syntaxe incorrecte")
        assertEquals(initial, viewport.fetchSemanticsNode().boundsInRoot.top, 0.1f)
        tap("calculator-key-AC")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("0")
        assertEquals(initial, viewport.fetchSemanticsNode().boundsInRoot.top, 0.1f)
    }

    @Test
    fun overflowAndFractionAllowNewInputAndBaseCycle() {
        var request by mutableStateOf<CalculatorInputRequest?>(null)
        rule.setContent {
            CalcStudioProTheme { CalculatorScreen(recalledInput = request) }
        }
        rule.runOnIdle { request = CalculatorInputRequest(1, "11!") }
        for (base in listOf("B2", "B8", "B16", "B10")) {
            rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals(base)
        }
        rule.runOnIdle { request = CalculatorInputRequest(2, "30!") }
        rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B2")
        rule.onNodeWithTag("calculator-representation-error").assertTextEquals("Dépassement de capacité")
        rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B8")
        rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B16")
        rule.onNodeWithTag("calculator-representation-error").assertTextEquals("Dépassement de capacité")
        rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B10")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("30!")
        rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B2")
        tap("calculator-key-1")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("1")
        rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B8")
        repeat(2) { rule.onNodeWithTag("calculator-base-toggle").performClick() }
        rule.runOnIdle { request = CalculatorInputRequest(3, "1÷2") }
        rule.onNodeWithTag("calculator-base-toggle").performClick().assertTextEquals("B2")
        rule.onNodeWithTag("calculator-result").assertTextEquals("0")
        rule.onNodeWithTag("calculator-representation-partial").assertTextEquals("Partie entière affichée")
        tap("calculator-key-+")
        rule.onNodeWithTag("calculator-error").assertTextEquals("Revenez en B10 pour poursuivre le calcul")
        repeat(3) { rule.onNodeWithTag("calculator-base-toggle").performClick() }
        rule.onNodeWithTag("calculator-expression").assertTextEquals("1÷2")
    }

    @Test
    fun fractionalResultRemainsVisible() {
        rule.setContent {
            CalcStudioProTheme {
                CalculatorScreen(
                    recalledInput = CalculatorInputRequest(1, "127÷128"),
                    resultPresentation = ResultPresentation.FRACTION
                )
            }
        }
        rule.onNodeWithTag("calculator-result").assertTextEquals("127/128")
    }

    @Test
    fun presentationPreferencesSurviveBaseCycles() {
        var presentation by mutableStateOf(ResultPresentation.FRACTION)
        rule.setContent {
            CalcStudioProTheme {
                CalculatorScreen(
                    recalledInput = CalculatorInputRequest(1, "16÷7"),
                    resultPresentation = presentation,
                    onResultPresentationChange = { presentation = it }
                )
            }
        }
        rule.onNodeWithTag("calculator-number-format-toggle").performClick().assertTextEquals("SCI")
        repeat(4) { rule.onNodeWithTag("calculator-base-toggle").performClick() }
        rule.onNodeWithTag("calculator-result-presentation-toggle").assertTextEquals("FRAC")
        rule.onNodeWithTag("calculator-number-format-toggle").assertTextEquals("SCI")
        rule.onNodeWithTag("calculator-result").assertTextEquals("16/7")
        rule.onNodeWithTag("calculator-result-presentation-toggle").performClick().assertTextEquals("DEC")
    }

    private fun selected(key: String, label: String) {
        rule.onNodeWithTag("calculator-key-$key").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Fonction sélectionnée : $label")
        )
    }

    private fun tap(tag: String) = rule.onNodeWithTag("calculator-$tag").performClick()
}
