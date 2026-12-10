package com.example.calcstudiopro.finance

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import com.example.calcstudiopro.MainActivity
import com.example.calcstudiopro.navigation.availableModes
import org.junit.Rule
import org.junit.Test

class FinanceNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun allEightModesAreSelectableAndFinanceShowsEveryFamilyWithModeAccess() {
        compose.onNodeWithTag("calculator-key-MODE").performClick()
        compose.onNodeWithText("MODES").assertIsDisplayed()
        compose.onNodeWithTag("mode-option-calculator").assertIsSelected()
        compose.onNodeWithText("Calculatrice").assertIsDisplayed()
        availableModes.forEach { mode ->
            compose.onNodeWithTag("mode-grid").performScrollToKey(mode.route)
            compose.onNodeWithTag("mode-option-${mode.route}").assertIsDisplayed().assertHasClickAction()
        }
        chooseMode("finance")
        assertOnFinancePage("Finances")

        FinanceFamily.entries.forEach { family ->
            compose.onNodeWithTag("finance-family-${family.id}").performScrollTo().performClick()
            assertOnFinancePage(family.label)
            if (family == FinanceFamily.INTEREST) compose.onNodeWithTag("interest-compound").assertIsSelected()
            else compose.onNodeWithText("Les outils de cette famille seront disponibles dans un prochain lot.").assertIsDisplayed()
            compose.onNodeWithTag("finance-mode").performClick()
            compose.onNodeWithTag("mode-grid").performScrollToKey("finance")
            compose.onNodeWithTag("mode-option-finance").assertIsSelected()
            compose.onNodeWithText("Fermer").performClick()
            compose.onNodeWithContentDescription("Retour").performClick()
        }
    }

    @Test fun functionsHomeOpensSharedModesAndInterestRetainsItsMechanism() {
        compose.onNodeWithTag("calculator-key-MODE").performClick()
        chooseMode("functions")
        compose.onNodeWithTag("functions-back").assertDoesNotExist()
        compose.onNodeWithTag("functions-mode").performClick()
        chooseMode("finance")
        compose.onNodeWithTag("finance-family-interest").performScrollTo().performClick()
        compose.onNodeWithTag("interest-simple").performClick().assertIsSelected()
        compose.onNodeWithTag("finance-unknown-rate").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("finance-mode").performClick()
        chooseMode("calculator")
        compose.onNodeWithTag("calculator-key-MODE").performClick()
        chooseMode("finance")
        if (compose.onAllNodesWithTag("finance-family-interest").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("finance-family-interest").performScrollTo().performClick()
        }
        compose.onNodeWithTag("interest-simple").assertIsSelected()
        compose.onNodeWithTag("finance-unknown-rate").performScrollTo().assertIsSelected()
    }

    @Test fun historyAndSettingsOpenWithModeAccessAndReturnToCalculator() {
        compose.onNodeWithTag("calculator-key-MODE").performClick()
        chooseMode("finance")
        compose.onNodeWithTag("finance-history").performScrollTo().performClick()
        assertOnFinancePage("Historique financier")
        compose.onNodeWithContentDescription("Retour").performClick()
        compose.onNodeWithTag("finance-settings").performScrollTo().performClick()
        assertOnFinancePage("Paramètres financiers")
        compose.onNodeWithTag("finance-mode").performClick()
        chooseMode("calculator")
        compose.onNodeWithTag("calculator-key-MODE").assertIsDisplayed()
    }

    private fun chooseMode(route: String) {
        compose.onNodeWithTag("mode-grid").performScrollToKey(route)
        compose.onNodeWithTag("mode-option-$route").performClick()
    }

    private fun assertOnFinancePage(title: String) {
        compose.onNodeWithTag("finance-title").assertTextEquals(title)
        compose.onNodeWithTag("finance-mode").assertIsDisplayed()
    }
}
