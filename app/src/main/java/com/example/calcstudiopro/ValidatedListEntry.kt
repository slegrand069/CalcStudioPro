package com.example.calcstudiopro

internal enum class ListEntryAction { KEEP, NEW_ENTRY, SCALAR_REQUIRED }

internal fun validatedListAction(key: String): ListEntryAction = when (key) {
    "Shift", "MODE", "STO/RCL", "CPLX", "FUNC", "=", "LSh", "RSh", "⌫" -> ListEntryAction.KEEP
    "+", "−", "×", "÷", "Q/R", "1/x", "x!", "x²", "xʸ", "%", "‰" -> ListEntryAction.SCALAR_REQUIRED
    else -> ListEntryAction.NEW_ENTRY
}

/** Replaces the entire source, including any text after the caret. */
internal fun ExpressionCursor.freshListEntry(): ExpressionCursor = ExpressionCursor("", 0)
