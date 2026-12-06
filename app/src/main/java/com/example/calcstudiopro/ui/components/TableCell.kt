package com.example.calcstudiopro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun TableCell(
    text: String,
    modifier: Modifier = Modifier,
    numeric: Boolean = false,
    header: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    tag: String? = null,
    maxLines: Int = 1
) {
    Box(
        modifier = modifier.heightIn(min = 42.dp)
            .background(if (header) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = if (numeric) Alignment.CenterEnd else Alignment.Center
    ) {
        Text(
            text, color = tint, maxLines = maxLines,
            fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier
        )
    }
}
