package com.example.calcstudiopro.personal

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

internal class PersonalSyntaxTransformation(private val parameters: List<String>, private val colors: ColorScheme) : VisualTransformation {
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
        return TransformedText(result.toAnnotatedString(), OffsetMapping.Identity)
    }
}
