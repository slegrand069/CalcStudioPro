package com.example.calcstudiopro

import org.junit.Assert.*
import org.junit.Test

class ValidatedListEntryTest {
    @Test fun newEntryRemovesBothSidesOfCaret() {
        val source = "LIST(1,GET(LIST(2,3),1))"
        for (position in 0..source.length) {
            val fresh = ExpressionCursor(source, position).freshListEntry()
            assertEquals(ExpressionCursor("", 0), fresh)
            assertEquals("7", fresh.insert("7").text)
        }
    }

    @Test fun navigationAndScalarOperationsHaveExplicitActions() {
        assertEquals(ListEntryAction.NEW_ENTRY, validatedListAction("7"))
        assertEquals(ListEntryAction.NEW_ENTRY, validatedListAction("AC"))
        assertEquals(ListEntryAction.KEEP, validatedListAction("⌫"))
        assertEquals(ListEntryAction.KEEP, validatedListAction("="))
        assertEquals(ListEntryAction.SCALAR_REQUIRED, validatedListAction("+"))
    }
}
