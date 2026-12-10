package com.example.calcstudiopro.finance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun FinanceFormActions(
    enabled: Boolean,
    onTable: (() -> Unit)?,
    onGraph: (() -> Unit)?,
    onUnderstand: (() -> Unit)?,
    saveLabel: String,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onTable != null || onGraph != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onTable?.let {
                    FilledTonalButton(it, Modifier.weight(1f), enabled = enabled) {
                        ActionLabel(Icons.Outlined.TableChart, "Tableau")
                    }
                }
                onGraph?.let {
                    FilledTonalButton(it, Modifier.weight(1f), enabled = enabled) {
                        ActionLabel(Icons.Outlined.ShowChart, "Graphique")
                    }
                }
            }
        }
        onUnderstand?.let {
            OutlinedButton(it, Modifier.fillMaxWidth()) { ActionLabel(Icons.Outlined.MenuBook, "Comprendre") }
        }
        if (onTable != null || onGraph != null || onUnderstand != null) HorizontalDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            UtilityAction(saveLabel, Icons.Outlined.History, enabled, Modifier.weight(1f), onSave)
            UtilityAction("Copier", Icons.Outlined.ContentCopy, enabled, Modifier.weight(1f), onCopy)
            UtilityAction("Réinitialiser", Icons.Outlined.RestartAlt, true, Modifier.weight(1f), onReset)
        }
    }
}

@Composable
private fun ActionLabel(icon: ImageVector, label: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
    Text(label, Modifier.padding(start = 7.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun UtilityAction(
    label: String, icon: ImageVector, enabled: Boolean, modifier: Modifier, action: () -> Unit
) {
    TextButton(
        action, modifier, enabled = enabled,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 7.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
