package com.example.calcstudiopro.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calcstudiopro.*
import com.example.calcstudiopro.domain.*
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test
import java.io.File

class PersonalIterationUiTest {
    @get:Rule val rule = createComposeRule()

    private fun store(): Pair<File, PersonalFunctionStore> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("func04-", ".json", context.cacheDir)
        val store = PersonalFunctionStore(file)
        store.save(FunctionLibrary(listOf(PersonalFunction("long", "LONG", emptyList(), "", "SUM(i,1,1000000,SUM(j,1,1000,i+j))"))))
        return file to store
    }

    @Test fun draftToolbarAndResult() {
        val (file, store) = store()
        try {
            rule.setContent { CalcStudioProTheme { PersonalFunctionLibrary(onClose = {}, testStore = store) } }
            rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription("Modifier LONG").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("Modifier LONG").performClick()
            rule.onNodeWithTag("personal-definition").performScrollTo().performTextReplacement("SUM(i,1,10,i)")
            rule.onNodeWithText("Itérations").performScrollTo().performClick()
            rule.onNodeWithText("SUM(i,,,)").assertExists()
            rule.onNodeWithText("ITERATE(i,,,,)").assertExists()
            rule.onNodeWithText("Tester").performClick()
            rule.onNodeWithTag("personal-test-calculate").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("personal-test-result").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("personal-test-result").assertTextEquals("55")
            check(store.load().findByName("LONG")!!.definition != "SUM(i,1,10,i)")
        } finally { file.delete() }
    }

    @Test fun cancelLongCalculationPreservesAns() {
        val (file, store) = store()
        val memories = TestCalculatorMemoryStore()
        memories.save(CalculatorMemories(ans = CalculatorValue.Integer(7)))
        try {
            rule.setContent {
                CalcStudioProTheme {
                    CalculatorScreen(memoryStore = memories, personalStore = store,
                        calculationBudget = CalculationBudget(10_000_000, 100_000_000, 120),
                        recalledInput = CalculatorInputRequest(1, "LONG()"))
                }
            }
            rule.waitUntil(10_000) { rule.onNodeWithTag("calculator-expression").fetchSemanticsNode().config
                .toString().contains("LONG()") }
            rule.onNodeWithTag("calculator-key-=").performClick()
            rule.waitUntil(15_000) { rule.onAllNodesWithText("Calcul en cours").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("Annuler").performClick()
            rule.onNodeWithText("Calcul en cours").assertDoesNotExist()
            check(memories.load().ans == CalculatorValue.Integer(7))
            rule.onNodeWithTag("calculator-expression").assertTextEquals("LONG()")
        } finally { file.delete() }
    }
}
