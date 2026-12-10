package com.example.calcstudiopro.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import com.example.calcstudiopro.MainActivity
import org.junit.Rule
import org.junit.Test

class FinanceGraphReadingTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun tappingThePlotMovesTheReadingWithoutChangingTheTermSummary() {
        compose.onNodeWithTag("calculator-key-MODE").performClick()
        compose.onNodeWithTag("mode-grid").performScrollToKey("finance")
        compose.onNodeWithTag("mode-option-finance").performClick()
        compose.onNodeWithTag("finance-family-interest").performScrollTo().performClick()
        compose.onNodeWithText("Graphique").performScrollTo().performClick()
        compose.onNodeWithText("Lecture à 10 ans").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("finance-graph").performScrollTo().performTouchInput { click(center) }
        compose.onNodeWithText("Lecture à 10 ans").assertDoesNotExist()
        compose.onNodeWithText("Bilan à échéance").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("16\u202F288,95 €").performScrollTo().assertIsDisplayed()
    }
}
