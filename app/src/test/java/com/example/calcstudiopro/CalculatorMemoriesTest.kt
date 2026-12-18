package com.example.calcstudiopro

import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.EuclideanComponent
import com.example.calcstudiopro.domain.NumberBase
import org.junit.Assert.*
import org.junit.Test

class CalculatorMemoriesTest {
    @Test fun legacyIndentedXmlStringIsReadAndCanonicalized() {
        val original = CalculatorMemories().store('a', CalculatorValue.Decimal(1.0 / 3.0))
            .store('x', CalculatorValue.Integer(-42)).withAns(CalculatorValue.Decimal(2.0))
        val canonical = CalculatorMemoryCodec.encode(original)
        val legacy = canonical.replace("\n", "\r\n") + "\r\n    "
        assertEquals(original, CalculatorMemoryCodec.decode(legacy))
        assertEquals(canonical, CalculatorMemoryCodec.encode(CalculatorMemoryCodec.decode(legacy)))
        assertFalse(canonical.endsWith("\n"))
        assertThrows(IllegalArgumentException::class.java) {
            CalculatorMemoryCodec.decode(canonical + "\ninvalid")
        }
    }

    @Test fun permanentAndAllOptionalMemories() {
        var state = CalculatorMemories()
        assertEquals(listOf('x', 'y', 'z'), state.letters)
        assertEquals(23, state.available.size)
        for (letter in 'a'..'w') state = state.store(letter, CalculatorValue.Integer(letter.code.toLong()))
        assertEquals(26, state.letters.size)
        assertTrue(state.available.isEmpty())
        state = state.store('a', CalculatorValue.Decimal(0.125))
        assertEquals(26, state.values.size)
        assertEquals(CalculatorValue.Decimal(0.125), state.values['a'])
        assertEquals(state, state.delete('x').delete('y').delete('z'))
    }

    @Test fun resetAndDeletionPreserveAnsAndPermanentEntries() {
        val state = CalculatorMemories().store('x', CalculatorValue.Integer(42))
            .store('a', CalculatorValue.Decimal(-1.25)).withAns(CalculatorValue.Integer(7))
        assertEquals(CalculatorValue.Integer(0), state.reset('a').values['a'])
        assertFalse(state.delete('a').values.containsKey('a'))
        val reset = state.resetAll()
        assertEquals(state.letters, reset.letters)
        assertTrue(reset.values.values.all { it == CalculatorValue.Integer(0) })
        val deleted = state.deleteOptional()
        assertEquals(listOf('x', 'y', 'z'), deleted.letters)
        assertEquals(CalculatorValue.Integer(42), deleted.values['x'])
        assertEquals(state.ans, deleted.ans)
    }

    @Test fun persistenceRoundTripKeepsRawValuesAndDefaults() {
        val state = CalculatorMemories().store('a', CalculatorValue.Decimal(1.0 / 3.0))
            .store('b', CalculatorValue.Integer(Long.MAX_VALUE))
            .store('x', CalculatorValue.Decimal(-0.0)).withAns(CalculatorValue.Decimal(1e-200))
        val restored = CalculatorMemoryCodec.decode(CalculatorMemoryCodec.encode(state))
        assertEquals(state, restored)
        assertEquals(java.lang.Double.doubleToRawLongBits(-0.0),
            java.lang.Double.doubleToRawLongBits((restored.values['x'] as CalculatorValue.Decimal).value))
        assertNull(CalculatorMemoryCodec.decode("1\n").ans)
        assertEquals(CalculatorMemories(), CalculatorMemoryCodec.decode("1\n"))
        assertThrows(IllegalArgumentException::class.java) { CalculatorMemoryCodec.decode("2\nx=i:1") }
        assertThrows(IllegalArgumentException::class.java) { CalculatorMemoryCodec.decode("1\nx=i:1\nx=i:2") }
    }

    @Test fun insertionsUseInternalValuesAndRejectLossyConversions() {
        val engine = CalculatorEngine()
        for (value in listOf(1.0 / 3.0, -3.75, 1e-200, 1e100)) {
            val input = memoryInsertion(CalculatorValue.Decimal(value), NumberBase.DEC)!!
            assertEquals(value, engine.evaluate(input), 0.0)
        }
        assertEquals("(-3.75)", memoryInsertion(CalculatorValue.Decimal(-3.75), NumberBase.DEC))
        val negativeZero = engine.evaluate(memoryInsertion(CalculatorValue.Decimal(-0.0), NumberBase.DEC)!!)
        assertEquals(java.lang.Double.doubleToRawLongBits(-0.0), java.lang.Double.doubleToRawLongBits(negativeZero))
        assertNull(memoryInsertion(CalculatorValue.Decimal(0.5), NumberBase.HEX))
        assertNull(memoryInsertion(CalculatorValue.Integer(9007199254740993L), NumberBase.DEC))
        assertEquals("(FFFFFFFFFFFFFFFF)", memoryInsertion(CalculatorValue.Integer(-1), NumberBase.HEX))
        assertEquals("(7FFFFFFFFFFFFFFF)", memoryInsertion(CalculatorValue.Integer(Long.MAX_VALUE), NumberBase.HEX))
    }

    @Test fun ansAndStoredEuclideanComponentsRemainIndependent() {
        val pair = CalculatorEngine().evaluateResult("6⊘4").pair!!
        var state = CalculatorMemories().withAns(CalculatorValue.Integer(pair.resolve()))
        state = state.store('a', CalculatorValue.Integer(pair.resolve()))
        state = state.withAns(CalculatorValue.Integer(pair.resolve(EuclideanComponent.REMAINDER)))
        assertEquals(CalculatorValue.Integer(1), state.values['a'])
        assertEquals(CalculatorValue.Integer(2), state.ans)
        assertEquals(state, CalculatorMemoryCodec.decode(CalculatorMemoryCodec.encode(state)))
    }
}
