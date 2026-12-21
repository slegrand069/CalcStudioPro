package com.example.calcstudiopro.converter

import org.junit.Assert.*
import org.junit.Test

class ConverterPersistenceTest {
    private class MemoryStore : ConverterStore {
        var saved: String? = null
        override fun load() = ConverterStateCodec.decode(saved)
        override fun save(state: ConverterState) { saved = ConverterStateCodec.encode(state) }
    }

    @Test fun restoresEveryChangeAcrossNewViewModels() {
        val store = MemoryStore()
        var vm = ConverterViewModel(store = store)
        assertEquals(ConverterState(), vm.state.value)
        fun restart() {
            val before = vm.state.value
            vm = ConverterViewModel(store = store)
            assertEquals(before, vm.state.value)
        }
        vm.selectCategory(UnitCategory.TEMPERATURE)
        vm.selectUnit(true, "kelvin")
        vm.selectUnit(false, "fahrenheit")
        vm.editSource("298,12345678901234500")
        restart()
        assertEquals("298,12345678901234500", vm.state.value.sourceText)
        assertTrue(vm.state.value.canSave)
        vm.invert()
        restart()
        vm.editTarget("77.000000000000001")
        restart()
        vm.editTarget("")
        restart()
        assertEquals("", vm.state.value.targetText)
        assertFalse(vm.state.value.canSave)
        vm.editSource("-")
        restart()
        vm.selectCategory(UnitCategory.MASS)
        restart()
    }

    @Test fun restoresErrorsAndIntermediateText() {
        val vm = ConverterViewModel()
        for (text in listOf("", "-", "1,", "abc", "-500", "1e999")) {
            vm.selectCategory(UnitCategory.TEMPERATURE)
            vm.editSource(text)
            assertEquals(vm.state.value, ConverterStateCodec.decode(ConverterStateCodec.encode(vm.state.value)))
        }
    }

    @Test fun malformedOrIncompatibleRecordsFallBackSafely() {
        val valid = ConverterStateCodec.encode(ConverterState())
        for (raw in listOf(null, "", "{", "{}", valid.replace("\"mm\"", "\"kg\""),
            valid.replace("\"SOURCE\"", "\"UNKNOWN\""), valid.replace("\"version\":1", "\"version\":9"))) {
            assertEquals(ConverterState(), ConverterStateCodec.decode(raw))
        }
    }
}
