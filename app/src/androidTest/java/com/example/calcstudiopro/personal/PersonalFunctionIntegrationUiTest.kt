package com.example.calcstudiopro.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calcstudiopro.CalculatorScreen
import com.example.calcstudiopro.TestCalculatorMemoryStore
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test
import java.io.File

class PersonalFunctionIntegrationUiTest {
    @get:Rule val rule = createComposeRule()

    private fun store(): Pair<File, PersonalFunctionStore> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("func02-", ".json", context.cacheDir)
        val store = PersonalFunctionStore(file)
        store.save(FunctionLibrary(listOf(
            PersonalFunction("ttc", "TTC", listOf("HT", "TVA"), "Taxe", "HT*(1+TVA/100)"),
            PersonalFunction("total", "TOTAL", listOf("N"), "", "TTC(N,20)")
        )))
        return file to store
    }

    @Test fun insertShowSignatureAndRemove() {
        val (file, store) = store()
        try {
            rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = TestCalculatorMemoryStore(), personalStore = store) } }
            rule.onNodeWithTag("calculator-key-FUNC").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithText("TTC(HT, TVA)").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("TTC(HT, TVA)").performClick()
            rule.onNodeWithTag("calculator-expression").assertTextEquals("TTC(,)")
            rule.onNodeWithTag("calculator-signature").assertTextEquals("TTC(HT, TVA)")
            rule.onNodeWithTag("calculator-key-⌫").performClick()
            rule.onNodeWithTag("calculator-expression").assertTextEquals("0")
            rule.onNodeWithTag("calculator-signature").assertDoesNotExist()
        } finally { file.delete() }
    }

    @Test fun testDraftAndRenameReferences() {
        val (file, store) = store()
        try {
            rule.setContent { CalcStudioProTheme { PersonalFunctionLibrary(onClose = {}, testStore = store) } }
            rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription("Modifier TTC").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("Modifier TTC").performClick()
            rule.onNodeWithTag("personal-definition").performScrollTo().performTextReplacement("HT+TVA")
            rule.onNodeWithText("Tester").performClick()
            rule.onNodeWithTag("personal-test-argument-0").performTextInput("50+50")
            rule.onNodeWithTag("personal-test-argument-1").performTextInput("20")
            rule.onNodeWithTag("personal-test-calculate").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("personal-test-result").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("personal-test-result").assertTextEquals("120")
            check(store.load().findByName("TTC")!!.definition == "HT*(1+TVA/100)")
            rule.onNodeWithTag("personal-back-Tester la fonction").performClick()
            rule.onNodeWithTag("personal-field-Nom").performTextReplacement("TVAOK")
            rule.onNodeWithText("Enregistrer").performClick()
            rule.onNodeWithText("Mettre à jour les références").performClick()
            rule.waitUntil(10_000) { store.load().findByName("TVAOK") != null }
            check(store.load().findByName("TOTAL")!!.definition == "TVAOK(N,20)")
        } finally { file.delete() }
    }
}
