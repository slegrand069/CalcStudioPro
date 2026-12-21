package com.example.calcstudiopro.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calcstudiopro.CalculatorScreen
import com.example.calcstudiopro.TestCalculatorMemoryStore
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

class PersonalLogicUiTest {
    @get:Rule val rule = createComposeRule()

    private fun store(): Pair<File, PersonalFunctionStore> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("func03-", ".json", context.cacheDir)
        val store = PersonalFunctionStore(file)
        store.save(FunctionLibrary(listOf(PersonalFunction("positive", "POSITIF", listOf("N"), "", "N>0"))))
        return file to store
    }

    @Test fun draftLogicToolbarAndBooleanTest() {
        val (file, store) = store()
        try {
            rule.setContent { CalcStudioProTheme { PersonalFunctionLibrary(onClose = {}, testStore = store) } }
            rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription("Modifier POSITIF").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("Modifier POSITIF").performClick()
            rule.onNodeWithTag("personal-definition").performScrollTo().performTextReplacement("IF(N>0,TRUE,FALSE)")
            rule.onNodeWithText("Logique").performScrollTo().performClick()
            rule.onNodeWithText("IF(,,)").assertExists()
            rule.onNodeWithText("Tester").performClick()
            rule.onNodeWithTag("personal-test-argument-0").performTextInput("3")
            rule.onNodeWithTag("personal-test-calculate").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("personal-test-result").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("personal-test-result").assertTextEquals("TRUE")
            check(store.load().findByName("POSITIF")!!.definition == "N>0")
            rule.onNodeWithTag("personal-back-Tester la fonction").performClick()
            rule.onNodeWithTag("personal-definition").assertTextEquals("IF(N>0,TRUE,FALSE)")
        } finally { file.delete() }
    }

    @Test fun insertedCallDisplaysBoolean() {
        val (file, store) = store()
        try {
            rule.setContent { CalcStudioProTheme { CalculatorScreen(memoryStore = TestCalculatorMemoryStore(), personalStore = store) } }
            rule.onNodeWithTag("calculator-key-FUNC").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithText("POSITIF(N)").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("POSITIF(N)").performClick()
            rule.onNodeWithTag("calculator-signature").assertTextEquals("POSITIF(N)")
            rule.onNodeWithTag("calculator-key-3").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithText("TRUE").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("calculator-result").assertTextEquals("TRUE")
        } finally { file.delete() }
    }
}
