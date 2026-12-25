package com.example.calcstudiopro.personal

import org.junit.Assert.*
import org.junit.Test

class DefinitionNavigationTest {
    @Test fun skipsCommentsAndWhitespaceWithoutChangingSource() {
        val source = "F(1 // , ignored\n,  \n  2,3)"
        assertEquals(source.indexOf('2'), nextDefinitionArgument(source, 2))
        assertEquals(source.indexOf('2'), nextDefinitionArgument(source, source.indexOf("ignored") + 2))
        assertEquals(source.indexOf('3'), nextDefinitionArgument(source, source.indexOf('2')))
        assertNull(nextDefinitionArgument(source, source.length))
        assertNull(nextDefinitionArgument("// ,", 0))
    }

    @Test fun nestedAndUnmatchedParenthesesIgnoreComments() {
        val source = ")(a+(b)) // ( )\n("
        val pairs = definitionParentheses(source)
        assertEquals(6, pairs.size)
        assertNull(pairs.first().partner)
        assertEquals(7, pairs[1].partner)
        assertEquals(1, pairs[2].depth)
        assertEquals(4, pairs[3].partner)
        assertNull(pairs.last().partner)
        assertEquals(pairs[2], activeDefinitionParenthesis(pairs, 5))
        assertNull(activeDefinitionParenthesis(pairs, 12))
    }

    @Test fun helpHasOneSectionPerEditorCategory() {
        assertEquals(ToolCategory.entries.map { it.label }, functionHelpSections.map { it.title })
        assertTrue(functionHelpSections.all { section ->
            section.entries.isNotEmpty() && section.entries.all { it.syntax.isNotBlank() && it.result.isNotBlank() }
        })
    }
}
