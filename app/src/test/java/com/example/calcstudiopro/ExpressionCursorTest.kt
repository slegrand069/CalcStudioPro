package com.example.calcstudiopro

import org.junit.Assert.*
import org.junit.Test

class ExpressionCursorTest {
    @Test fun requiredExamples() {
        fun insert(text: String, at: Int, token: String, expected: String, position: Int) {
            val result = ExpressionCursor(text, at).insert(token)
            assertEquals(expected, result.text)
            assertEquals(position, result.offset)
        }
        fun delete(text: String, at: Int, expected: String, position: Int) {
            val result = ExpressionCursor(text, at).backspace()
            assertEquals(expected, result.text)
            assertEquals(position, result.offset)
        }
        insert("1234", 2, "9", "12934", 3)
        delete("1234", 2, "134", 1)
        delete("1234", 0, "1234", 0)
        insert("1234", 4, "5", "12345", 5)
        insert("12+34", 3, "5", "12+534", 4)
        delete("12+34", 4, "12+4", 3)
        insert("2×(3+4)", 5, "5", "2×(3+54)", 6)
    }

    @Test fun functionsAreAtomicAndNumbersRemainEditable() {
        val source = ExpressionCursor("sin(123)+sqrt(4)", 4)
        assertEquals(0, source.left().offset)
        assertEquals(4, source.at(3).offset)
        assertEquals("123)+sqrt(4)", source.backspace().text)
        assertEquals(5, source.right().offset)
        assertEquals(source.text, source.left().right().text)
        for (requested in -3..source.text.length + 3) {
            assertTrue(source.at(requested).offset in source.boundaries)
        }
    }

    @Test fun nestedExpressionsOperatorsAndLongTextKeepTheirSuffix() {
        val text = "pow(2,3)×(17⊘5)+" + "123456789+".repeat(30) + "1"
        val cursor = ExpressionCursor(text, 6)
        val inserted = cursor.insert("9")
        assertEquals(text.substring(6), inserted.text.substring(inserted.offset))
        val removed = inserted.backspace()
        assertEquals(cursor, removed)
        assertEquals(0, cursor.start().offset)
        assertEquals(text.length, cursor.end().offset)
    }
}
