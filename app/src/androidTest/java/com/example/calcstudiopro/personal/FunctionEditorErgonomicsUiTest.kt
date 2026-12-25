package com.example.calcstudiopro.personal

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextRange
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Rule
import org.junit.Test
import java.io.File

class FunctionEditorErgonomicsUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun nextArgumentPreservesTextAndSelection() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("editor-", ".json", context.cacheDir)
        val store = PersonalFunctionStore(file)
        val source = "IF(1 // ignored ,\n, 2,3)"
        store.save(FunctionLibrary(listOf(PersonalFunction("f", "F", emptyList(), "", source))))
        try {
            rule.setContent { CalcStudioProTheme { PersonalFunctionLibrary(onClose = {}, testStore = store) } }
            rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription("Modifier F").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("Modifier F").performClick()
            val field = rule.onNodeWithTag("personal-definition")
            field.performClick().performTextInputSelection(TextRange(0))
            rule.onNodeWithTag("personal-next-argument").performClick()
            field.assertTextEquals(source)
            field.assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.TextSelectionRange,
                TextRange(source.indexOf('2'))))
        } finally { file.delete() }
    }
}
