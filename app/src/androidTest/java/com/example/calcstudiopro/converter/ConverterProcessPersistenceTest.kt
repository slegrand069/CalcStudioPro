package com.example.calcstudiopro.converter

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Run writeState and readState in separate instrumentation invocations with a force-stop between them. */
@RunWith(AndroidJUnit4::class)
class ConverterProcessPersistenceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun writeState() {
        val vm = ConverterViewModel(store = PreferencesConverterStore(context))
        vm.selectCategory(UnitCategory.MASS)
        vm.selectUnit(true, "lb")
        vm.selectUnit(false, "kg")
        vm.editSource("12,345678901234500")
        vm.invert()
        assertTrue(vm.state.value.canSave)
    }

    @Test fun readState() {
        val state = ConverterViewModel(store = PreferencesConverterStore(context)).state.value
        assertEquals(UnitCategory.MASS, state.category)
        assertEquals("kg", state.sourceUnitId)
        assertEquals("lb", state.targetUnitId)
        assertEquals("12,345678901234500", state.targetText)
        assertEquals(ActiveConverterField.TARGET, state.activeField)
        assertTrue(state.canSave)
        val vm = ConverterViewModel(store = PreferencesConverterStore(context))
        vm.editTarget("")
    }

    @Test fun readClearedState() {
        val state = ConverterViewModel(store = PreferencesConverterStore(context)).state.value
        assertEquals("kg", state.sourceUnitId)
        assertEquals("lb", state.targetUnitId)
        assertEquals("", state.targetText)
        assertFalse(state.canSave)
        context.getSharedPreferences("converter_state", Context.MODE_PRIVATE).edit().clear().commit()
    }
}
