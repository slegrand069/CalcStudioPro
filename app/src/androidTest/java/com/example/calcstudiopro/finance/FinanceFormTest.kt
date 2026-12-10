package com.example.calcstudiopro.finance

import android.util.Log

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollTo
import com.example.calcstudiopro.finance.ui.FinanceForm
import com.example.calcstudiopro.finance.ui.FinancePage
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FinanceFormTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changingTheSelectedRadioUsesTheExactResultAndKeepsValidationExplicit() {
        val tool = FinanceTool(
            "ui-fixture", FinanceFamily.INTEREST, "Formulaire de test",
            listOf("a", "b", "c").map { FinanceVariable(it, it.uppercase(), FinanceUnit.AMOUNT) },
            FinanceInputs(
                "c",
                linkedMapOf(
                    "a" to FinanceValue("1.234567890123".toBigDecimal(), FinanceUnit.AMOUNT),
                    "b" to FinanceValue("2.2".toBigDecimal(), FinanceUnit.AMOUNT)
                )
            ),
            FinanceEngine { inputs ->
                val values = inputs.values.mapValues { it.value.number }
                val id = requireNotNull(inputs.unknownId)
                val result = if (id == "c") values.getValue("a") + values.getValue("b")
                else values.getValue("c") - values.getValue(if (id == "a") "b" else "a")
                FinanceResult.Available(mapOf(id to FinanceValue(result, FinanceUnit.AMOUNT)))
            }
        )
        val sessions = FinanceSessions()
        val initial = sessions.state(tool)
        var validations = 0
        Log.i("CalcTestStep", "Mounting finance form fixture")
        compose.setContent {
            val states by sessions.states.collectAsState()
            CalcStudioProTheme {
                FinancePage("Formulaire de test", {}, {}) {
                    FinanceForm(
                        tool, states[tool.id] ?: initial, FinanceSettings(),
                        onEdit = { id, raw -> sessions.edit(tool, id, raw) },
                        onSelect = { sessions.selectUnknown(tool, it) },
                        onReset = { sessions.reset(tool) },
                        onValidate = { validations++ }
                    )
                }
            }
        }
        Log.i("CalcTestStep", "Finance form mounted")
        compose.onNodeWithTag("finance-unknown-c").assertIsSelected()
        compose.onNodeWithTag("finance-value-c")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetText)).assertTextContains("3,43")
        compose.onNodeWithTag("finance-unknown-a").performClick().assertIsSelected()
        compose.onNodeWithTag("finance-unknown-c").assertIsNotSelected()
        val released = compose.onNodeWithTag("finance-value-c")
        released.assert(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText)).assertTextContains("3,43")
        released.performSemanticsAction(SemanticsActions.RequestFocus)
        released.assertTextContains("3,43")
        compose.runOnIdle {
            assertEquals("3.434567890123".toBigDecimal(),
                sessions.validatedCalculation(tool)!!.inputs.values.getValue("c").number)
        }
        released.performTextReplacement("4,25")
        compose.runOnIdle {
            assertEquals("4.25".toBigDecimal(), sessions.validatedCalculation(tool)!!.inputs.values.getValue("c").number)
        }
        Log.i("CalcTestStep", "Finance form selection verified")
        compose.runOnIdle { assertEquals(0, validations) }
        compose.onNodeWithText("Valider le calcul").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, validations) }
    }
}
