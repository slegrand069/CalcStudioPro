package com.example.calcstudiopro.finance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.statistics.graph.domain.GraphRange
import com.example.calcstudiopro.statistics.graph.model.GraphPoint
import com.example.calcstudiopro.statistics.graph.model.GraphSelection
import com.example.calcstudiopro.statistics.graph.model.GraphSelectionDetails
import com.example.calcstudiopro.statistics.graph.model.GraphSnapshot
import com.example.calcstudiopro.statistics.graph.ui.InteractiveGraphCanvas

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun FinanceGraphScreen(snapshot: GraphSnapshot, onMode: () -> Unit, onBack: () -> Unit) {
    val home = remember(snapshot) { GraphRange.autoFit(snapshot) }
    var viewport by remember(snapshot) { mutableStateOf(home) }
    var selected by remember(snapshot) { mutableStateOf<GraphSelectionDetails?>(null) }
    val selectable = remember(snapshot) {
        snapshot.series.flatMap { series ->
            val bars = series.bars.map {
                GraphPoint(it.id, it.xMinimum / 2 + it.xMaximum / 2, it.yMinimum / 2 + it.yMaximum / 2, details = it.details)
            }
            val segments = series.segments.map {
                GraphPoint(it.id, it.x1 / 2 + it.x2 / 2, it.y1 / 2 + it.y2 / 2, details = it.details)
            }
            (series.points + bars + segments).filter { it.x.isFinite() && it.y.isFinite() }
                .map { GraphSelection(series.id, it) }
        }
    }
    val reset: () -> Unit = {
        viewport = home
        selected = null
    }
    FinanceScaffold(snapshot.title, onMode, onBack) { modifier ->
        Column(modifier.verticalScroll(rememberScrollState()).padding(12.dp)) {
            Text("Abscisses · ${snapshot.xAxisLabel}")
            Text("Ordonnées · ${snapshot.yAxisLabel}")
            InteractiveGraphCanvas(
                snapshot, viewport, selected,
                onViewportChange = { viewport = it },
                onSelectionChange = { selected = it },
                onCycleSelection = {
                    if (selectable.isNotEmpty()) {
                        val current = selected?.selection
                        val index = selectable.indexOfFirst { current != null && it.seriesId == current.seriesId && it.point.id == current.point.id }
                        selected = GraphSelectionDetails(selectable[(index + 1) % selectable.size])
                    }
                },
                onResetViewport = reset,
                modifier = Modifier.fillMaxWidth(),
                testTag = "finance-graph"
            )
            val colors = MaterialTheme.colorScheme
            val seriesColors = listOf(colors.primary, colors.tertiary, colors.secondary, colors.error)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                snapshot.series.forEach { series ->
                    Text(series.label, color = seriesColors[Math.floorMod(series.colorIndex, seriesColors.size)])
                }
            }
            TextButton(onClick = reset) { Text("Réinitialiser le cadrage") }
        }
    }
}
