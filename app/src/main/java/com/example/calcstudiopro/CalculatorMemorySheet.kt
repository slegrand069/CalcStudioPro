package com.example.calcstudiopro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalculatorMemorySheet(
    panel: MemoryPanel,
    memories: CalculatorMemories,
    current: CalculatorValue?,
    onDismiss: () -> Unit,
    onStore: (Char) -> Unit,
    onRecall: (Char) -> Boolean,
    onChange: (CalculatorMemories) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var selected by remember(panel) { mutableStateOf<Char?>(null) }
    var newDialog by remember(panel) { mutableStateOf(false) }
    var confirmation by remember(panel) { mutableStateOf<String?>(null) }
    var recallError by remember(panel) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.testTag("calculator-memory-sheet-${panel.name}")
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.88f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().background(colors.primaryContainer, RoundedCornerShape(14.dp))
                    .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mémoires – ${panel.name}", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer)
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("calculator-memory-close")) {
                    Icon(Icons.Default.Close, "Fermer")
                }
            }
            Text(
                when (panel) {
                    MemoryPanel.STO -> "Sélectionnez une mémoire pour y stocker la valeur courante"
                    MemoryPanel.RCL -> "Sélectionnez une mémoire pour insérer sa valeur"
                    MemoryPanel.CLM -> "Gérez les mémoires par remise à zéro ou suppression"
                },
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
            )
            if (panel == MemoryPanel.STO) {
                Row(
                    Modifier.fillMaxWidth().background(colors.secondaryContainer, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Valeur à mémoriser", Modifier.weight(1f), color = colors.onSecondaryContainer)
                    Text(current?.let(::memoryDisplay) ?: "Aucun résultat valide",
                        Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        color = colors.onSecondaryContainer, fontWeight = FontWeight.Bold)
                }
            }
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(memories.letters, key = { it.toString() }) { letter ->
                    val permanent = letter in CalculatorMemories.permanent
                    val isSelected = selected == letter
                    Row(
                        Modifier.fillMaxWidth().background(
                            if (isSelected && panel != MemoryPanel.CLM) colors.secondaryContainer else colors.surfaceVariant,
                            RoundedCornerShape(10.dp)
                        ).then(if (panel != MemoryPanel.CLM) Modifier.clickable { selected = letter } else Modifier)
                            .testTag("calculator-memory-$letter").padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (permanent) Text("★", Modifier.semantics { contentDescription = "Mémoire permanente" },
                            color = colors.primary)
                        else Spacer(Modifier.width(20.dp))
                        Text(letter.toString(), Modifier.padding(horizontal = 8.dp)
                            .background(colors.primaryContainer, RoundedCornerShape(8.dp)).padding(8.dp),
                            color = colors.onPrimaryContainer, fontWeight = FontWeight.Bold)
                        Text(memoryDisplay(memories.values.getValue(letter)),
                            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            color = colors.onSurfaceVariant)
                        if (panel == MemoryPanel.CLM) {
                            TextButton(onClick = { onChange(memories.reset(letter)) },
                                modifier = Modifier.testTag("calculator-memory-reset-$letter")
                                    .semantics { contentDescription = "RAZ $letter" }) { Text("↺") }
                            if (!permanent) TextButton(onClick = { onChange(memories.delete(letter)) },
                                modifier = Modifier.testTag("calculator-memory-delete-$letter")
                                    .semantics { contentDescription = "Supprimer $letter" }) {
                                Text("×", color = colors.error)
                            }
                        } else {
                            RadioButton(selected = isSelected, onClick = { selected = letter })
                        }
                    }
                }
            }
            when (panel) {
                MemoryPanel.STO -> {
                    OutlinedButton(onClick = { newDialog = true }, modifier = Modifier.fillMaxWidth().testTag("calculator-memory-new"),
                        enabled = memories.available.isNotEmpty()) { Text("+ Nouvelle mémoire…") }
                    Button(onClick = { selected?.let(onStore) }, modifier = Modifier.fillMaxWidth().testTag("calculator-memory-store"),
                        enabled = selected != null && current != null) { Text("STO → ${selected ?: "…"}") }
                }
                MemoryPanel.RCL -> Button(onClick = { selected?.let { recallError = !onRecall(it) } }, modifier = Modifier.fillMaxWidth().testTag("calculator-memory-recall"),
                    enabled = selected != null) { Text("RCL → insérer") }
                MemoryPanel.CLM -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { confirmation = "reset" }, modifier = Modifier.weight(1f).testTag("calculator-memory-reset-all")) {
                        Text("RAZ toutes")
                    }
                    OutlinedButton(onClick = { confirmation = "delete" }, modifier = Modifier.weight(1f)) {
                        Text("Supprimer toutes (facultatives)", color = colors.error)
                    }
                }
            }
            if (recallError) Text("Valeur incompatible avec cette base", color = colors.error)
            Spacer(Modifier.height(8.dp))
        }
    }
    if (newDialog) {
        AlertDialog(
            onDismissRequest = { newDialog = false },
            title = { Text("Nouvelle mémoire") },
            text = {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(memories.available) { letter ->
                        Text(letter.toString(), Modifier.fillMaxWidth().testTag("calculator-memory-new-$letter").clickable {
                            selected = letter
                            newDialog = false
                        }.padding(12.dp))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { newDialog = false }) { Text("Annuler") } }
        )
    }
    confirmation?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(if (action == "reset") "RAZ toutes ?" else "Supprimer toutes les facultatives ?") },
            text = { Text(if (action == "reset") "Toutes les valeurs seront remises à zéro."
                else "Les mémoires a à w existantes seront supprimées.") },
            confirmButton = {
                TextButton(onClick = {
                    onChange(if (action == "reset") memories.resetAll() else memories.deleteOptional())
                    selected = null
                    confirmation = null
                }, modifier = Modifier.testTag("calculator-memory-confirm")) { Text("Confirmer") }
            },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text("Annuler") } }
        )
    }
}
