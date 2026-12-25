package com.example.calcstudiopro

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CalculatorMemoriesUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun shiftedEnterAfterLegacyMemoryLoadKeepsAnsAvailable() {
        val store = TestCalculatorMemoryStore()
        val initial = CalculatorMemories().store('a', CalculatorValue.Decimal(0.125))
        store.save(CalculatorMemoryCodec.decode(CalculatorMemoryCodec.encode(initial) + "\n    "))
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = store) } }
        tap("key-1")
        tap("key-+")
        tap("key-1")
        tap("shift-inactive")
        tap("key-=")
        rule.onNodeWithTag("calculator-error").assertDoesNotExist()
        rule.runOnIdle {
            assertEquals(CalculatorValue.Decimal(2.0), store.load().ans)
            assertEquals(CalculatorValue.Decimal(0.125), store.load().values['a'])
        }
    }

    @Test fun storeRecallAndManageInBothThemes() {
        val store = TestCalculatorMemoryStore()
        var dark by androidx.compose.runtime.mutableStateOf(false)
        rule.setContent { CalcStudioProTheme(darkTheme = dark) { CalculatorScreen(memoryStore = store) } }
        for (theme in listOf(false, true)) {
            rule.runOnIdle { dark = theme }
            tap("key-AC")
            tap("key-3")
            tap("key-STO/RCL")
            tap("memory-new")
            tap("memory-new-a")
            tap("memory-store")
            rule.runOnIdle { assertEquals(CalculatorValue.Decimal(3.0), store.load().values['a']) }
            tap("key-AC")
            tap("shift-inactive")
            tap("key-STO/RCL")
            tap("memory-a")
            tap("memory-recall")
            tap("key-=")
            rule.onNodeWithTag("calculator-result").assertTextEquals("3")
            tap("shift-inactive")
            tap("key-STO/RCL")
            tap("memory-x")
            rule.onNodeWithTag("calculator-memory-delete").assertIsNotEnabled()
            tap("memory-a")
            tap("memory-reset")
            rule.runOnIdle { assertEquals(CalculatorValue.Integer(0), store.load().values['a']) }
            tap("memory-delete")
            rule.runOnIdle { assertFalse(store.load().values.containsKey('a')) }
            rule.onNodeWithTag("calculator-memory-sheet-RCL").assertExists()
            tap("memory-reset-all")
            tap("memory-confirm")
            tap("memory-close")
        }
    }

    @Test fun ansChangesOnlyAfterValidationOrExplicitPairSelection() {
        val store = TestCalculatorMemoryStore()
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = store) } }
        rule.onNodeWithTag("calculator-ans").assertIsNotEnabled()
        tap("key-6")
        tap("shift-inactive")
        tap("key-÷")
        tap("key-4")
        rule.runOnIdle { assertNull(store.load().ans) }
        tap("key-=")
        rule.runOnIdle { assertEquals(CalculatorValue.Integer(1), store.load().ans) }
        tap("pair-R")
        rule.runOnIdle { assertEquals(CalculatorValue.Integer(2), store.load().ans) }
        tap("key-AC")
        tap("key-1")
        tap("key-÷")
        tap("key-0")
        tap("key-=")
        rule.runOnIdle { assertEquals(CalculatorValue.Integer(2), store.load().ans) }
        tap("key-AC")
        tap("key-3")
        tap("key-+")
        rule.onNodeWithTag("calculator-ans").performClick()
        tap("key-=")
        rule.onNodeWithTag("calculator-result").assertTextEquals("5")
    }

    @Test fun continuationUsesInternalValueAfterDisplayRounding() {
        val store = TestCalculatorMemoryStore()
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = store) } }
        tap("key-1")
        tap("key-÷")
        tap("key-3")
        tap("key-=")
        tap("key-×")
        tap("key-3")
        tap("key-=")
        rule.runOnIdle { assertEquals(CalculatorValue.Decimal(1.0), store.load().ans) }
    }

    private fun tap(tag: String) = rule.onNodeWithTag("calculator-$tag").performClick()
}
