package com.example.calcstudiopro

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test

class ComplexKeyboardUiTest {
    @get:Rule val rule = createComposeRule()
    private fun tap(tag: String) = rule.onNodeWithTag("calculator-$tag").performClick()
    private fun shift() {
        rule.onAllNodesWithTag("calculator-shift-inactive").onFirst().performClick()
    }
    @Test fun powersAndGuidedPolar() {
        val store = TestCalculatorMemoryStore()
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = store) } }
        if (rule.onAllNodesWithText("REAL").fetchSemanticsNodes().isNotEmpty()) tap("complex-mode")
        tap("key-π")
        tap("key-x²")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("π^2")
        tap("key-AC")
        shift()
        tap("key-π")
        tap("key-xʸ")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("e^")
        tap("key-AC")
        tap("key-CPLX")
        tap("complex-insert-ⅈ")
        tap("key-x²")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("ⅈ^2")
        tap("key-AC")
        tap("key-CPLX")
        tap("complex-insert-POLAR")
        tap("key-2")
        shift()
        tap("key-.")
        tap("key-9")
        tap("key-0")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("POLAR(2,90)")
        tap("key-=")
        tap("result")
        rule.onNodeWithText("Détail du résultat").assertExists()
        rule.onNodeWithText("Fermer").performClick()
        tap("key-AC")
        tap("key-(")
        tap("key-2")
        tap("key-)")
        tap("key-x²")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("(2)^2")
        tap("key-AC")
        tap("shift-inactive")
        tap("key-STO/RCL")
        tap("memory-x")
        tap("memory-recall")
        tap("key-xʸ")
        rule.onNodeWithTag("calculator-expression").assertTextEquals("(0)^")
    }
}
