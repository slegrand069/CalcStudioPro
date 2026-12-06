package com.example.calcstudiopro.finance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.finance.FinanceExample
import com.example.calcstudiopro.finance.FinanceSettings
import com.example.calcstudiopro.finance.FinanceTable
import com.example.calcstudiopro.statistics.graph.model.GraphSnapshot
import com.example.calcstudiopro.statistics.graph.ui.GraphPreview

internal enum class FinanceEducationTopic(val title: String) {
    DEFINITION("Définition"),
    FORMULAS("Formules et variables"),
    EXAMPLE("Exemple concret"),
    INTERPRETATION("Interprétation des résultats"),
    LIMITS("Hypothèses et limites"),
    FACT("Le saviez-vous ?")
}

internal sealed interface FinanceEducationBlock {
    data class Paragraph(val text: String) : FinanceEducationBlock
    data class Formula(val expression: AnnotatedString, val variables: String) : FinanceEducationBlock
    data class Table(val table: FinanceTable) : FinanceEducationBlock
    data class Illustration(val resourceId: Int, val description: String) : FinanceEducationBlock
    data class Chart(val snapshot: GraphSnapshot) : FinanceEducationBlock
    data class Example(val example: FinanceExample) : FinanceEducationBlock
}

@Composable
internal fun FinanceEducationScreen(
    sections: Map<FinanceEducationTopic, List<FinanceEducationBlock>>,
    settings: FinanceSettings,
    onMode: () -> Unit,
    onBack: () -> Unit,
    onLoadExample: (FinanceExample) -> Boolean
) {
    val charts = FinanceEducationTopic.entries.flatMap { topic ->
        sections[topic].orEmpty().filterIsInstance<FinanceEducationBlock.Chart>()
    }
    var openChart by rememberSaveable { mutableIntStateOf(-1) }
    val chart = charts.getOrNull(openChart)
    if (chart != null) {
        BackHandler { openChart = -1 }
        FinanceGraphScreen(chart.snapshot, onMode) { openChart = -1 }
    } else {
        var loadFailed by rememberSaveable { mutableStateOf(false) }
        FinancePage("Comprendre", onMode, onBack) {
            FinanceMessage(
                if (loadFailed) "Cet exemple est incompatible avec le formulaire." else null,
                { loadFailed = false }
            )
            FinanceEducationTopic.entries.forEach { topic ->
                sections[topic]?.takeIf { it.isNotEmpty() }?.let { blocks ->
                    Text(topic.title, style = MaterialTheme.typography.titleMedium)
                    blocks.forEach { block ->
                        when (block) {
                            is FinanceEducationBlock.Paragraph -> Text(block.text)
                            is FinanceEducationBlock.Formula -> {
                                Text(block.expression, style = MaterialTheme.typography.titleSmall)
                                Text(block.variables)
                            }
                            is FinanceEducationBlock.Table -> FinanceTableBody(block.table, settings, Modifier.heightIn(max = 300.dp))
                            is FinanceEducationBlock.Illustration -> Image(
                                painterResource(block.resourceId), block.description, Modifier.fillMaxWidth()
                            )
                            is FinanceEducationBlock.Chart -> GraphPreview(
                                block.snapshot, { openChart = charts.indexOf(block) }, "Aucun point à afficher."
                            )
                            is FinanceEducationBlock.Example -> TextButton(onClick = {
                                if (onLoadExample(block.example)) onBack() else loadFailed = true
                            }) { Text("Charger cet exemple") }
                        }
                    }
                }
            }
        }
    }
}
