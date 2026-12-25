package com.example.calcstudiopro.personal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun FunctionHelpPage(initial: ToolCategory, onBack: () -> Unit) {
    var section by remember(initial) { mutableStateOf(initial) }
    val tabs = rememberScrollState()
    val positions = remember { mutableStateMapOf<ToolCategory, Pair<Int, Int>>() }
    LaunchedEffect(section, positions[section], tabs.viewportSize) {
        val (start, width) = positions[section] ?: return@LaunchedEffect
        if (tabs.viewportSize > 0) {
            if (start < tabs.value) tabs.animateScrollTo(start)
            else if (start + width > tabs.value + tabs.viewportSize)
                tabs.animateScrollTo((start + width - tabs.viewportSize).coerceAtLeast(0))
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour à l’éditeur") }
            Text("Aide des fonctions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(tabs), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolCategory.entries.forEach { item ->
                FilterChip(selected = section == item, onClick = { section = item }, label = { Text(item.label) },
                    modifier = Modifier.onGloballyPositioned {
                        positions[item] = it.positionInParent().x.toInt() to it.size.width
                    })
            }
        }
        key(section) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(functionHelpSections[section.ordinal].entries) { item ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(item.syntax, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                            Text(item.explanation, style = MaterialTheme.typography.bodyMedium)
                            Text("Exemple", style = MaterialTheme.typography.labelMedium)
                            Text(item.example, fontFamily = FontFamily.Monospace)
                            Text("Résultat attendu · ${item.result}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
