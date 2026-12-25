package com.example.calcstudiopro.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calcstudiopro.*
import com.example.calcstudiopro.history.HistoryScreen
import com.example.calcstudiopro.history.HistoryUiState
import com.example.calcstudiopro.history.domain.*
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test
import java.io.File

class PersonalListsWhileUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun listResultOpensAndLeavesAnsAndMemoriesUnchanged() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("func-list-", ".json", context.cacheDir)
        val store = PersonalFunctionStore(file)
        store.save(FunctionLibrary(listOf(PersonalFunction("seq", "SEQ", emptyList(), "", "WHILE(LIST(),SIZE(ACC)<21,APPEND(ACC,SIZE(ACC)+1))"))))
        val memories = TestCalculatorMemoryStore()
        val original = CalculatorMemories(ans = CalculatorValue.Integer(7))
        memories.save(original)
        var saved: List<Double>? = null
        try {
            rule.setContent {
                CalcStudioProTheme {
                    CalculatorScreen(memoryStore = memories, personalStore = store,
                        onListValidated = { _, _, values -> saved = values.toList() })
                }
            }
            rule.onNodeWithTag("calculator-key-FUNC").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithText("SEQ()").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("SEQ()").performClick()
            rule.onNodeWithTag("calculator-key-=").performClick()
            rule.waitUntil(10_000) { saved?.size == 21 }
            check(memories.load() == original)
            rule.onNodeWithTag("calculator-result").performClick()
            rule.onNodeWithTag("numeric-list-values").performScrollToIndex(20)
            rule.onAllNodesWithText("21").assertCountEquals(2)
            rule.onNodeWithText("Fermer").performClick()
            rule.onNodeWithTag("calculator-base-toggle").assertIsNotEnabled()
            rule.onNodeWithTag("calculator-result-presentation-toggle").assertIsNotEnabled()
            rule.onNodeWithTag("calculator-key-STO/RCL").assertIsNotEnabled()
            rule.onNodeWithTag("calculator-key-3").performClick()
            rule.onNodeWithTag("calculator-expression").assertTextEquals("3")
            check(memories.load() == original)
        } finally { file.delete() }
    }

    @Test fun historicalEmptyListOpensWithoutReuse() {
        val data = HistoryStructuredData("Calculatrice · Liste", numericList = emptyList())
        val entry = HistoryEntry(1,"scientific_calculator","ROOTS(1,0,1)","LIST() · 0 élément",null,null,0,
            HistoryStructuredDataCodec.encode(data))
        rule.setContent {
            CalcStudioProTheme {
                HistoryScreen(HistoryUiState(listOf(entry), false), {}, {}, {}, { error("Une liste ne se réutilise pas") })
            }
        }
        rule.onNodeWithTag("history-reuse-1").assertDoesNotExist()
        rule.onNodeWithTag("history-result-1").performClick()
        rule.onNodeWithTag("numeric-list-empty").assertExists()
    }

    @Test fun listArgumentCanBeEnteredInDraftTester() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("func-list-", ".json", context.cacheDir)
        val store = PersonalFunctionStore(file)
        store.save(FunctionLibrary(listOf(PersonalFunction("size", "COUNT", listOf("L"), "", "SIZE(L)"))))
        try {
            rule.setContent { CalcStudioProTheme { PersonalFunctionLibrary(onClose = {}, testStore = store) } }
            rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription("Modifier COUNT").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("Modifier COUNT").performClick()
            rule.onNodeWithText("Tester").performClick()
            rule.onNodeWithTag("personal-test-argument-0").performTextInput("LIST(10,20)")
            rule.onNodeWithTag("personal-test-calculate").performClick()
            rule.waitUntil(10_000) { rule.onAllNodesWithTag("personal-test-result").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("personal-test-result").assertTextEquals("2")
        } finally { file.delete() }
    }
}
