package com.example.calcstudiopro

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ExpressionCursorUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun arrowsTouchAndBackspacePreserveSuffixAndAns() {
        val store = TestCalculatorMemoryStore()
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = store) } }
        for (digit in "1234") tap("key-$digit")
        tap("key-=")
        tap("cursor-left")
        tap("cursor-left")
        tap("key-9")
        expression("12934")
        tap("key-⌫")
        expression("1234")
        rule.runOnIdle { assertEquals(CalculatorValue.Decimal(1234.0), store.load().ans) }
        rule.onNodeWithTag("calculator-cursor-left").performTouchInput { longClick() }
        rule.onNodeWithTag("calculator-cursor-left").assertIsNotEnabled()
        tap("key-⌫")
        expression("1234")
        rule.onNodeWithTag("calculator-cursor-right").performTouchInput { longClick() }
        rule.onNodeWithTag("calculator-cursor-right").assertIsNotEnabled()

        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithTag("calculator-expression").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val rect = layouts.single().getCursorRect(2)
        rule.onNodeWithTag("calculator-expression").performTouchInput { click(Offset(rect.left, rect.center.y)) }
        tap("key-8")
        expression("12834")
        rule.runOnIdle { assertEquals(CalculatorValue.Decimal(1234.0), store.load().ans) }
    }

    @Test fun editingFunctionsAndInsertingAnsInTheMiddle() {
        val store = TestCalculatorMemoryStore()
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = store) } }
        tap("key-2")
        tap("key-=")
        tap("key-AC")
        tap("key-3")
        tap("key-+")
        tap("key-4")
        tap("cursor-left")
        tap("ans")
        expression("3+(2)×4")
        tap("key-AC")
        tap("key-Sin")
        tap("key-1")
        tap("key-)")
        tap("cursor-left")
        tap("key-9")
        expression("sin(19)")
        tap("key-⌫")
        expression("sin(1)")
        rule.runOnIdle { assertEquals(CalculatorValue.Decimal(2.0), store.load().ans) }
    }

    @Test fun touchPositionsOnWrappedLines() {
        val source = "1234567890+".repeat(10) + "1"
        rule.setContent {
            CalcStudioProTheme {
                CalculatorScreen(recalledInput = CalculatorInputRequest(1, source),
                    memoryStore = TestCalculatorMemoryStore())
            }
        }
        rule.onNodeWithTag("calculator-cursor-left").performTouchInput { longClick() }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithTag("calculator-expression").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertTrue(layout.lineCount >= 3)
        for (line in 0..2) {
            val offset = layout.getLineStart(line) + 1
            val rect = layout.getCursorRect(offset)
            rule.onNodeWithTag("calculator-expression").performTouchInput { click(Offset(rect.left, rect.center.y)) }
            tap("key-9")
            expression(source.substring(0, offset) + "9" + source.substring(offset))
            tap("key-⌫")
            expression(source)
        }
    }

    private fun tap(tag: String) = rule.onNodeWithTag("calculator-$tag").performClick()
    private fun expression(text: String) = rule.onNodeWithTag("calculator-expression").assertTextEquals(text)
}
