package com.example.calcstudiopro.finance.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.statistics.graph.domain.GraphRange
import com.example.calcstudiopro.statistics.graph.model.GraphPoint
import com.example.calcstudiopro.statistics.graph.model.GraphSelection
import com.example.calcstudiopro.statistics.graph.model.GraphSelectionDetails
import com.example.calcstudiopro.statistics.graph.model.GraphSnapshot
import com.example.calcstudiopro.statistics.graph.ui.InteractiveGraphCanvas
import com.example.calcstudiopro.statistics.graph.ui.GraphCursor
import com.example.calcstudiopro.statistics.graph.model.GraphSeries
import com.example.calcstudiopro.statistics.graph.model.GraphSeriesKind

internal data class FinanceGraphReading(
    val cursor: GraphCursor,
    val onSelectTime: (Double) -> Unit,
    val fraction: Float,
    val onSelectFraction: (Float) -> Unit,
    val hasDuration: Boolean,
    val xTickLabel: (Double) -> String,
    val yTickLabel: (Double) -> String
)

@Composable
internal fun FinanceGraphScreen(
    snapshot: GraphSnapshot,
    onMode: () -> Unit,
    palette: List<androidx.compose.ui.graphics.Color>? = null,
    controls: @Composable () -> Unit = {},
    conventions: @Composable () -> Unit = {},
    reading: FinanceGraphReading? = null,
    readingPanel: @Composable () -> Unit = {},
    finalPanel: @Composable () -> Unit = {},
    onBack: () -> Unit
) {
    val home = remember(snapshot) { GraphRange.autoFit(snapshot) }
    var viewport by remember(snapshot) { mutableStateOf(home) }
    var selected by remember(snapshot) { mutableStateOf<GraphSelectionDetails?>(null) }
    var navigate by rememberSaveable { mutableStateOf(false) }
    val selectable = remember(snapshot, reading != null) {
        if (reading != null) emptyList() else snapshot.series.flatMap { series ->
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
        Column(modifier.verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            controls()
            conventions()
            if (reading != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!navigate, { navigate = false }, { Text("Lecture") })
                    FilterChip(navigate, { navigate = true }, { Text("Navigation") })
                }
            }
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
                testTag = "finance-graph",
                seriesPalette = palette,
                showDetailsPanel = reading == null,
                cursor = reading?.cursor,
                onCursorChange = if (navigate) null else reading?.onSelectTime,
                xTickLabel = reading?.xTickLabel,
                yTickLabel = reading?.yTickLabel
            )
            val colors = MaterialTheme.colorScheme
            val seriesColors = palette ?: listOf(colors.primary, colors.tertiary, colors.secondary, colors.error)
            FinanceGraphLegend(snapshot.series, seriesColors)
            if (reading != null) {
                if (reading.hasDuration) {
                    Text(if (navigate) "Pincez pour zoomer et glissez pour déplacer le tracé."
                    else "Touchez le tracé ou glissez horizontalement pour choisir la durée.",
                        style = MaterialTheme.typography.bodySmall)
                    Slider(reading.fraction, reading.onSelectFraction, modifier = Modifier.testTag("finance-graph-time"))
                }
                readingPanel()
            }
            finalPanel()
            TextButton(onClick = reset) { Text("Réinitialiser le cadrage") }
        }
    }
}

@Composable
private fun FinanceGraphLegend(series: List<GraphSeries>, palette: List<Color>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (curve in series) {
            val color = palette[curve.colorIndex.mod(palette.size)]
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(28.dp, 10.dp)) {
                    if (curve.kind == GraphSeriesKind.POINTS) drawCircle(color, 3.dp.toPx())
                    else drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(),
                        pathEffect = if (curve.dashed) PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())) else null)
                }
                Text(curve.label, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
