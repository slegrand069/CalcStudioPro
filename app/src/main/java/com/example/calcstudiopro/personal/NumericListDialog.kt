package com.example.calcstudiopro.personal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.formatResult

@Composable
internal fun NumericListDialog(values: List<Double>, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Liste · ${values.size} élément${if (values.size > 1) "s" else ""}") },
        text = {
            if (values.isEmpty()) Text("LIST() — Liste vide", Modifier.testTag("numeric-list-empty"))
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp).testTag("numeric-list-values")) {
                itemsIndexed(values) { index, value ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("${index + 1}", Modifier.width(48.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatResult(value), fontFamily = FontFamily.Monospace)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Fermer") } }
    )
}
