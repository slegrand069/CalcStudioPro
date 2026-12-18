package com.example.calcstudiopro.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calcstudiopro.CalculatorScreen
import com.example.calcstudiopro.TestCalculatorMemoryStore
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test
import java.io.File

class PersonalFunctionUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun functionKeyIsAvailableOnlyInDecimal() {
        rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = TestCalculatorMemoryStore()) } }
        rule.onNodeWithTag("calculator-key-FUNC").assertIsEnabled().performClick()
        rule.onNodeWithText("Fonctions personnelles").assertIsDisplayed()
        rule.onNodeWithContentDescription("Fermer").performClick()
        rule.onNodeWithTag("calculator-base-toggle").performClick()
        rule.onNodeWithTag("calculator-key-FUNC").assertIsNotEnabled()
    }

    @Test fun createPreviewDuplicateCancelAndDelete() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("personal-test-", ".json", context.cacheDir)
        check(file.delete())
        val store = PersonalFunctionStore(file)
        try {
            var dark by mutableStateOf(false)
            rule.setContent { CalcStudioProTheme(darkTheme = dark) { PersonalFunctionLibrary(onClose = {}, testStore = store) } }
            rule.waitUntil(10_000) { rule.onAllNodesWithText("Aucune fonction").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("Aucune fonction").assertIsDisplayed()
            rule.onNodeWithText("Ajouter une fonction").performClick()
            rule.onNodeWithTag("personal-field-Nom").performTextInput("TTC")
            rule.onNodeWithTag("personal-field-Paramètres").performTextInput("HT, TVA")
            rule.onNodeWithTag("personal-definition").performScrollTo().performTextInput("HT*(1+TVA/100)\n(")
            rule.onNodeWithText("Enregistrer").performClick()
            rule.waitUntil(10_000) { runCatching { store.load().findByName("TTC") != null }.getOrDefault(false) }
            rule.runOnIdle { dark = true }
            rule.onNodeWithContentDescription("Informations sur TTC").performClick()
            rule.onNodeWithText("HT*(1+TVA/100)\n(").assertExists()
            rule.onNodeWithContentDescription("Retour").performClick()
            rule.onNodeWithContentDescription("Modifier TTC").performClick()
            rule.onNodeWithText("Dupliquer").performClick()
            rule.onNodeWithText("Enregistrer").performClick()
            rule.waitUntil(10_000) { runCatching { store.load().findByName("TTC_copie") != null }.getOrDefault(false) }
            rule.onNodeWithContentDescription("Modifier TTC").performClick()
            rule.onNodeWithTag("personal-field-Nom").performTextClearance()
            rule.onNodeWithText("Annuler").performClick()
            rule.onNodeWithContentDescription("Supprimer TTC").performClick()
            rule.onNodeWithText("Annuler").performClick()
            rule.onNodeWithContentDescription("Supprimer TTC").performClick()
            rule.onNodeWithText("Supprimer").performClick()
            rule.waitUntil(10_000) { runCatching { store.load().findByName("TTC") == null }.getOrDefault(false) }
            check(store.load().findByName("TTC_copie") != null)
        } finally {
            file.delete()
        }
    }
}
