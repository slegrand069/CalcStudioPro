package com.example.calcstudiopro

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test

class CspEvo01KeyboardTest {
    @get:Rule val rule = createComposeRule()

    @Test fun shiftAndPairSelectionInBothThemes() {
        var dark by mutableStateOf(false)
        rule.setContent { CalcStudioProTheme(darkTheme = dark) { CalculatorScreen() } }
        for (theme in listOf(false, true)) {
            rule.runOnIdle { dark = theme }
            rule.onNodeWithTag("calculator-key-FUNC").assertIsEnabled().assertTextEquals("FUNC").performClick()
            rule.onNodeWithText("Fonctions personnelles").assertExists()
            rule.onNodeWithContentDescription("Fermer").performClick()
            tap("shift-inactive")
            for ((key, label) in listOf("×" to "x!", "÷" to "Q/R", "%" to "‰")) {
                rule.onNodeWithTag("calculator-key-$key").assert(
                    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Fonction sélectionnée : $label")
                )
            }
            tap("shift-active")
            tap("key-AC")
            tap("key-1")
            tap("key-7")
            tap("shift-inactive")
            tap("key-÷")
            tap("key-5")
            tap("key-=")
            rule.onNodeWithTag("calculator-pair-Q").assertTextEquals("Q = 3")
            rule.onNodeWithTag("calculator-pair-R").assertTextEquals("R = 2")
            rule.onNodeWithTag("calculator-pair-R").performClick()
            tap("key-×")
            tap("key-3")
            tap("key-=")
            rule.onNodeWithTag("calculator-result").assertTextEquals("6")
        }
    }

    @Test fun memoryUsesDefaultQuotientOrSelectedRemainder() {
        val store = TestCalculatorMemoryStore()
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = store) } }
        fun enterPair() {
            tap("key-AC")
            tap("key-6")
            tap("shift-inactive")
            tap("key-÷")
            tap("key-4")
            tap("key-=")
        }
        for (selectRemainder in listOf(false, true)) {
            enterPair()
            if (selectRemainder) rule.onNodeWithTag("calculator-pair-R").performClick()
            tap("key-STO/RCL")
            rule.onNodeWithTag("calculator-memory-x").performClick()
            rule.onNodeWithTag("calculator-memory-store").performClick()
            tap("key-AC")
            tap("shift-inactive")
            tap("key-STO/RCL")
            rule.onNodeWithTag("calculator-memory-x").performClick()
            rule.onNodeWithTag("calculator-memory-recall").performClick()
            tap("key-=")
            rule.onNodeWithTag("calculator-result").assertTextEquals(if (selectRemainder) "2" else "1")
        }
    }

    @Test fun reciprocalUsesDefaultQuotientOrSelectedRemainder() {
        rule.setContent { CalcStudioProTheme { CalculatorScreen() } }
        for (selectRemainder in listOf(false, true)) {
            tap("key-AC")
            tap("key-6")
            tap("shift-inactive")
            tap("key-÷")
            tap("key-4")
            tap("key-=")
            if (selectRemainder) rule.onNodeWithTag("calculator-pair-R").performClick()
            tap("key-1/x")
            tap("key-=")
            rule.onNodeWithTag("calculator-result").assertTextEquals(if (selectRemainder) "0.5" else "1")
        }
    }

    private fun tap(tag: String) = rule.onNodeWithTag("calculator-$tag").performClick()
}
