package com.example.calcstudiopro

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals

class ProgrammerModeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun resetSettings() = resetSettingsToDefaults()

    @Test
    fun changingBaseConvertsTheExpressionAndDisplayedResult() {
        tap("1")
        tap("0")
        tap("=")
        assertResult("10")

        tapBase()

        assertBase("B2")
        assertExpression("1010")
        assertResult("1010")
    }

    @Test
    fun binaryModeDisablesDigitsOutsideTheBaseAndDecimalPoint() {
        tapBase()
        assertBase("B2")

        composeRule.onNodeWithTag("calculator-key-2").assertIsNotEnabled()
        composeRule.onNodeWithTag("calculator-key-9").assertIsNotEnabled()
        composeRule.onNodeWithTag("calculator-key-.").assertIsNotEnabled()
        composeRule.onNodeWithTag("calculator-key-1").assertExists()
        composeRule.onNodeWithTag("calculator-key-ln").assertIsNotEnabled()
        composeRule.onNodeWithTag("calculator-key-ln").assertTextContains("ln")
    }

    @Test
    fun shiftedHexDigitsEnterLettersAndAndMatchesTheDocumentedExample() {
        repeat(3) { tapBase() }
        assertBase("B16")

        tap("6")
        tapShift()
        tap("1") // A
        tap("AND")
        tap("3")
        tapShift()
        tap("2") // B
        assertExpression("6A AND 3B")
        tap("=")
        assertResult("2A")
    }

    @Test
    fun leftShiftChangesOnlyTheDisplayedResult() {
        tapBase()
        tap("1")
        tap("0")
        tap("1")
        assertExpression("101")
        assertResult("101")

        tap("LSh")

        assertExpression("101")
        assertResult("1010")
    }

    @Test
    fun parenthesesWorkInDecimalAndProgrammerExpressions() {
        tap("8")
        tap("−")
        tap("(")
        tap("8")
        tap("÷")
        tap("2")
        tap(")")
        tap("=")
        assertResult("4")

        repeat(3) { tapBase() }
        assertBase("B16")
        tapShiftedHex("1") // A
        tapShiftedHex("2") // B
        tap("AND")
        tap("(")
        tapShiftedHex("2") // B
        tapShiftedHex("3") // C
        tap("OR")
        tap("1")
        tap("2")
        tap(")")
        tap("=")
        assertResult("AA")
    }

    @Test
    fun storeAndRecallThroughMemoryPanels() {
        tap("5")
        tap("5")
        tap("STO/RCL")

        composeRule.onNodeWithTag("calculator-key-STO/RCL").assertTextContains("STO")
        composeRule.onNodeWithTag("calculator-key-STO/RCL").assertTextContains("RCL")
        assertResult("55")

        composeRule.onNodeWithTag("calculator-memory-x").performClick()
        composeRule.onNodeWithTag("calculator-memory-store").performClick()
        tap("AC")
        tapShift()
        tap("STO/RCL")
        composeRule.onNodeWithTag("calculator-memory-x").performClick()
        composeRule.onNodeWithTag("calculator-memory-recall").performClick()
        tap("=")
        assertResult("55")
    }

    @Test
    fun allIndicatorSlotsStayInPlaceAndOnlyBaseRespondsOutsideB10() {
        val selectors = listOf(
            "calculator-angle-toggle", "calculator-number-format-toggle",
            "calculator-result-presentation-toggle"
        ).map { composeRule.onNodeWithTag(it) }
        val base = composeRule.onNodeWithTag("calculator-base-toggle")
        val indicators = selectors + base
        val slots = indicators.map { it.fetchSemanticsNode().boundsInRoot }
        val preferences = listOf("RAD", "SCI", "FRAC")

        assertBase("B10")
        selectors.forEach { it.assertIsEnabled().performClick() }
        tap("1")
        tap("0")
        assertResult("10/1")

        for ((label, value) in listOf("B2" to "1010", "B8" to "12", "B16" to "A")) {
            tapBase()
            assertBase(label)
            assertResult(value)
            assertEquals(slots, indicators.map { it.fetchSemanticsNode().boundsInRoot })
            selectors.zip(preferences).forEach { (selector, preference) ->
                selector.assertIsNotEnabled().performTouchInput { click() }
                selector.assertTextEquals(preference)
            }
        }

        tapBase()
        assertBase("B10")
        assertResult("10/1")
        selectors.zip(preferences).forEach { (selector, preference) ->
            selector.assertIsEnabled().assertTextEquals(preference)
        }
    }

    private fun tapBase() {
        composeRule.onNodeWithTag("calculator-base-toggle").performClick()
    }

    private fun tapShift() {
        composeRule.onNodeWithTag("calculator-shift-inactive").performClick()
    }

    private fun tapShiftedHex(key: String) {
        tapShift()
        tap(key)
    }

    private fun tap(key: String) {
        composeRule.onNodeWithTag("calculator-key-$key").performClick()
    }

    private fun assertBase(expected: String) {
        composeRule.onNodeWithTag("calculator-base-toggle").assertTextEquals(expected)
    }

    private fun assertExpression(expected: String) {
        composeRule.onNodeWithTag("calculator-expression").assertTextEquals(expected)
    }

    private fun assertResult(expected: String) {
        composeRule.onNodeWithTag("calculator-result").assertTextEquals(expected)
    }
}
