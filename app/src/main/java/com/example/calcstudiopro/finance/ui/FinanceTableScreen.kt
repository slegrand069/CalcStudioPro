package com.example.calcstudiopro.finance.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.finance.FinanceCell
import com.example.calcstudiopro.finance.FinanceSettings
import com.example.calcstudiopro.finance.FinanceTable
import com.example.calcstudiopro.finance.FinanceUnit
import com.example.calcstudiopro.finance.FinanceValue
import com.example.calcstudiopro.finance.presentFinanceNumber
import com.example.calcstudiopro.finance.financeCsvName
import com.example.calcstudiopro.ui.components.TableCell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
internal fun FinanceTableScreen(
    title: String,
    table: FinanceTable?,
    settings: FinanceSettings,
    onMode: () -> Unit,
    onBack: () -> Unit,
    exportNature: String,
    controls: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && table != null) scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException()
                    stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(0xFEFF)
                        table.writeCsv(writer, settings)
                    }
                }
                "Tableau exporté."
            } catch (_: IOException) {
                "Impossible d’exporter le tableau."
            } catch (_: SecurityException) {
                "Impossible d’accéder au document sélectionné."
            }
        }
    }
    FinanceScaffold(title, onMode, onBack) { modifier ->
        Column(modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            controls()
            TextButton(
                enabled = table != null, onClick = { export.launch(financeCsvName(exportNature)) }
            ) { Text("Exporter en CSV") }
            FinanceMessage(message) { message = null }
            if (table != null) FinanceTableBody(table, settings, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun FinanceTableBody(table: FinanceTable, settings: FinanceSettings, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).width(table.columns.sumOf { it.widthDp }.dp)) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            table.columns.forEach { column ->
                TableCell(
                    column.header(settings), Modifier.width(column.widthDp.dp).fillMaxHeight(),
                    header = true, numeric = column.unit != null, maxLines = Int.MAX_VALUE
                )
            }
        }
        HorizontalDivider()
        if (table.rows.isEmpty()) Text("Aucune ligne", Modifier.padding(8.dp))
        LazyColumn {
            itemsIndexed(table.rows) { index, row ->
                val rowColor = if (index % 2 == 0) MaterialTheme.colorScheme.surface
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                Row(Modifier.background(rowColor)) {
                    row.forEachIndexed { columnIndex, cell ->
                        val column = table.columns[columnIndex]
                        val value = when (cell) {
                            is FinanceCell.Label -> cell.text
                            is FinanceCell.Number -> presentFinanceNumber(
                                FinanceValue(cell.value, column.unit ?: FinanceUnit.NUMBER), settings
                            ).label
                            FinanceCell.Empty -> ""
                        }
                        TableCell(
                            value, Modifier.width(column.widthDp.dp), numeric = cell is FinanceCell.Number,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
