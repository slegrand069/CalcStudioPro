package com.example.calcstudiopro.finance

import org.junit.Assert.*
import org.junit.Test

internal fun testTool(id: String = "fixture"): FinanceTool = FinanceTool(
    id, FinanceFamily.INTEREST, "Outil de test",
    listOf("a", "b", "c").map { FinanceVariable(it, it.uppercase(), FinanceUnit.AMOUNT, allowNegative = true) },
    initialInputs = FinanceInputs("c", options = mapOf("option" to "first")),
    optionValues = mapOf("option" to setOf("first", "second")),
    engine = FinanceEngine { inputs ->
        val numbers = inputs.values.mapValues { it.value.number }
        val value = when (inputs.unknownId) {
            "a" -> numbers.getValue("c") - numbers.getValue("b")
            "b" -> numbers.getValue("c") - numbers.getValue("a")
            else -> numbers.getValue("a") + numbers.getValue("b")
        }
        FinanceResult.Available(mapOf(inputs.unknownId!! to FinanceValue(value, FinanceUnit.AMOUNT)))
    }
)

class FinanceSessionsTest {
    private val tool = testTool()
    private val sessions = FinanceSessions()

    @Test fun anUnknownIsExclusiveReadOnlyAndReusesTheCurrentExactResult() {
        assertEquals("c", sessions.state(tool).unknownId)
        assertFalse(sessions.state(tool).isEditable("c"))
        assertTrue(sessions.state(tool).isEditable("a"))
        assertEquals(FinanceResult.Incomplete, sessions.edit(tool, "a", "1,23456789123456789").result)
        val solved = sessions.edit(tool, "b", "2.2")
        assertEquals("3,43 €", formatFinanceValue(solved.availableResult!!.values.getValue("c"), FinanceSettings()))
        assertSame(solved, sessions.edit(tool, "c", "100"))
        val changed = sessions.selectUnknown(tool, "a")
        assertFalse(changed.isEditable("a"))
        assertTrue(changed.isEditable("c"))
        assertEquals("3,43456789123456789", changed.drafts.getValue("c"))
        assertEquals("2.2", changed.drafts.getValue("b"))
        assertEquals("1.23456789123456789".toBigDecimal(), changed.availableResult!!.values.getValue("a").number)
    }

    @Test fun incompleteAndInvalidDraftsNeverReuseObsoleteResults() {
        sessions.edit(tool, "a", "7")
        sessions.edit(tool, "b", "2")
        sessions.selectUnknown(tool, "a")
        assertEquals("9", sessions.state(tool).drafts["c"])
        sessions.edit(tool, "c", "20")
        assertEquals("18".toBigDecimal(), sessions.state(tool).availableResult!!.values.getValue("a").number)
        assertEquals(FinanceResult.Incomplete, sessions.edit(tool, "b", "-").result)
        assertTrue(sessions.edit(tool, "b", "n/a").result is FinanceResult.Invalid)
        assertNull(sessions.validatedCalculation(tool))
        val changed = sessions.selectUnknown(tool, "b")
        assertEquals("7", changed.drafts["a"])
        assertEquals("n/a", changed.drafts["b"])
        assertEquals("20", changed.drafts["c"])
    }

    @Test fun unavailableUnsolvedAndMismatchedResultsCannotBeValidated() {
        for (result in listOf(
            FinanceResult.NoSolution, FinanceResult.MultipleSolutions,
            FinanceResult.Indeterminate, FinanceResult.NumericalLimit,
            FinanceResult.Available(mapOf("c" to FinanceValue("1".toBigDecimal(), FinanceUnit.PERCENT)))
        )) {
            val variant = tool.copy(engine = FinanceEngine { result })
            val session = FinanceSessions()
            session.edit(variant, "a", "1")
            session.edit(variant, "b", "2")
            assertNull(session.validatedCalculation(variant))
        }
        val withoutEngine = tool.copy(engine = null)
        sessions.edit(withoutEngine, "a", "1")
        sessions.edit(withoutEngine, "b", "2")
        assertNull(sessions.validatedCalculation(withoutEngine))
    }

    @Test fun anActivitySessionRetainsEachDraftAndResetOnlyTouchesItsOwnTool() {
        val other = testTool("fixture-two")
        sessions.edit(tool, "a", "3,14")
        sessions.edit(other, "a", "27")
        assertEquals("3,14", sessions.state(tool).drafts["a"])
        assertEquals("27", sessions.state(other).drafts["a"])
        assertTrue(sessions.reset(tool).drafts.isEmpty())
        assertEquals("27", sessions.state(other).drafts["a"])
        assertTrue(FinanceSessions().state(other).drafts.isEmpty())
    }

    @Test fun exampleLoadsInputsAndOptionsIntoOnlyItsTarget() {
        val inputs = FinanceInputs(
            "b", mapOf("a" to FinanceValue("-2.75".toBigDecimal(), FinanceUnit.AMOUNT)),
            mapOf("option" to "second")
        )
        val example = FinanceExample(tool.id, inputs)
        assertNull(example.load(testTool("different"), sessions))
        val loaded = example.load(tool, sessions)!!
        assertEquals("-2,75", loaded.drafts["a"])
        assertEquals("b", loaded.unknownId)
        assertEquals("second", loaded.options["option"])
        assertEquals(FinanceResult.Incomplete, loaded.result)
    }

    @Test fun aNonReversibleToolCanUseFlowsAndAnApproximateResult() {
        val tool = FinanceTool(
            "flows", FinanceFamily.RETURN, "Flux", emptyList(), reversible = false, acceptsFlows = true,
            engine = FinanceEngine { inputs ->
                if (inputs.flows.isEmpty()) FinanceResult.Incomplete else FinanceResult.Available(
                    mapOf("count" to FinanceValue(inputs.flows.size.toBigDecimal(), FinanceUnit.NUMBER)),
                    approximate = true
                )
            }
        )
        assertNull(sessions.state(tool).unknownId)
        val result = sessions.setFlows(tool, listOf(FinanceFlow("2".toBigDecimal(), "-4".toBigDecimal())))!!
        assertTrue(result.availableResult!!.approximate)
        assertEquals("1".toBigDecimal(), result.availableResult!!.values.getValue("count").number)
        assertNull(sessions.setOptions(tool, mapOf("unknown" to "option")))
    }
}
