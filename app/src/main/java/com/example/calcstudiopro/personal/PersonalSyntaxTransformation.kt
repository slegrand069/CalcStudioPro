package com.example.calcstudiopro.personal

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight

internal class PersonalSyntaxTransformation(
    private val parameters: List<String>, private val colors: ColorScheme, private val cursor: Int = -1
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val result = AnnotatedString.Builder(text)
        personalSyntaxSpans(text.text, parameters).forEach { span ->
            val color = when (span.kind) {
                SyntaxKind.COMMENT -> colors.onSurfaceVariant
                SyntaxKind.NUMBER -> colors.tertiary
                SyntaxKind.KEYWORD -> colors.primary
                SyntaxKind.LOCAL -> colors.secondary
                SyntaxKind.CALL -> colors.tertiary
            }
            result.addStyle(SpanStyle(color = color), span.start, span.end)
        }
        val parentheses = definitionParentheses(text.text)
        val active = activeDefinitionParenthesis(parentheses, cursor)
        val palette = listOf(colors.primary, colors.secondary, colors.tertiary)
        parentheses.forEach { pair ->
            val selected = active != null && (pair.offset == active.offset || pair.offset == active.partner)
            result.addStyle(SpanStyle(
                color = if (pair.partner == null) colors.error else palette[pair.depth % palette.size],
                background = if (selected) colors.primaryContainer else androidx.compose.ui.graphics.Color.Unspecified,
                fontWeight = if (selected || pair.partner == null) FontWeight.Bold else null
            ), pair.offset, pair.offset + 1)
        }
        return TransformedText(result.toAnnotatedString(), OffsetMapping.Identity)
    }
}
