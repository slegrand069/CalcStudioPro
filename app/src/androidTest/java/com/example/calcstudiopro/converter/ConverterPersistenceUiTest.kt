package com.example.calcstudiopro.converter

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calcstudiopro.MainActivity
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConverterPersistenceUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun changesSurviveNavigationAndNewStoreInstances() {
        fun tag(name: String) = rule.onNodeWithTag(name)
        tag("calculator-key-MODE").performClick()
        tag("mode-option-converter").performClick()
        tag("converter-category").performClick()
        rule.onNodeWithText("Température").performClick()
        tag("converter-source-unit").performClick()
        rule.onNodeWithText("Kelvin (K)").performClick()
        tag("converter-source").performTextClearance()
        tag("converter-source").performTextInput("298,123456789")
        val saved = PreferencesConverterStore(context).load()
        assertEquals(UnitCategory.TEMPERATURE, saved.category)
        assertEquals("kelvin", saved.sourceUnitId)
        assertEquals("298,123456789", saved.sourceText)
        assertTrue(saved.canSave)
        tag("converter-mode").performClick()
        tag("mode-option-calculator").performClick()
        tag("calculator-key-MODE").performClick()
        tag("mode-option-converter").performClick()
        tag("converter-source").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("298,123456789"))
        )
        tag("converter-invert").performClick()
        val inverted = PreferencesConverterStore(context).load()
        assertEquals("kelvin", inverted.targetUnitId)
        assertEquals(ActiveConverterField.TARGET, inverted.activeField)
        tag("converter-target").performTextClearance()
        val cleared = PreferencesConverterStore(context).load()
        assertEquals("", cleared.targetText)
        assertFalse(cleared.canSave)
        assertEquals(cleared, ConverterViewModel(store = PreferencesConverterStore(context)).state.value)
        context.getSharedPreferences("converter_state", Context.MODE_PRIVATE).edit().clear().commit()
    }
}
