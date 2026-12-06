package com.example.calcstudiopro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ChangeHistory
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.calcstudiopro.navigation.ModeDestination

private fun modeIcon(route: String): ImageVector = when (route) {
    "calculator" -> Icons.Outlined.Calculate
    "history" -> Icons.Outlined.History
    "converter" -> Icons.Outlined.SwapHoriz
    "statistics" -> Icons.Outlined.QueryStats
    "geometry" -> Icons.Outlined.ChangeHistory
    "arithmetic" -> Icons.Outlined.Straighten
    "finance" -> Icons.Outlined.AccountBalance
    else -> Icons.Outlined.Functions
}

@Composable
fun ModeSelectorDialog(
    modes: List<ModeDestination>,
    selectedRoute: String,
    onSelect: (ModeDestination) -> Unit,
    onDismiss: () -> Unit
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.3f
    val textColor = if (dark) Color(0xFFDCEBE1) else Color(0xFF1F392A)
    val iconColor = if (dark) Color(0xFFB7E2C7) else Color(0xFF295C3D)
    val shape = RoundedCornerShape(14.dp)
    val labelStyle = MaterialTheme.typography.labelMedium
    val labelSpace = with(LocalDensity.current) { labelStyle.lineHeight.toDp() * 3 }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(0.94f),
            shape = RoundedCornerShape(24.dp),
            color = if (dark) Color(0xFF24282A) else Color(0xFFF4F8F4),
            contentColor = textColor
        ) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 4.dp)) {
                Text(
                    "MODES",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f, fill = false).testTag("mode-grid"),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(modes, key = { it.route }) { mode ->
                        val selected = mode.route == selectedRoute
                        val fill = when {
                            dark && selected -> Color(0xFF3D644E)
                            dark -> Color(0xFF32463D)
                            selected -> Color(0xFFC1E7C9)
                            else -> Color(0xFFE0F0E3)
                        }
                        val border = when {
                            dark && selected -> Color(0xFF9BD6AE)
                            dark -> Color(0xFF587464)
                            selected -> Color(0xFF4A885F)
                            else -> Color(0xFFA6C4AE)
                        }
                        Column(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (dark) Color(0xFF101A14) else Color(0xFFACC5B4))
                                .selectable(
                                    selected = selected, enabled = mode.enabled, role = Role.Button,
                                    onClick = { onSelect(mode) }
                                )
                                .testTag("mode-option-${mode.route}")
                                .padding(bottom = 4.dp)
                        ) {
                            Surface(
                                shape = shape,
                                color = fill,
                                border = BorderStroke(if (selected) 1.5.dp else 1.dp, border)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                        .heightIn(min = 44.dp + labelSpace)
                                        .padding(horizontal = 3.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
                                ) {
                                    Icon(modeIcon(mode.route), contentDescription = null, tint = iconColor)
                                    Text(mode.label, style = labelStyle, color = textColor, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Fermer", color = iconColor) }
                }
            }
        }
    }
}
