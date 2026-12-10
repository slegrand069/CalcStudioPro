package com.example.calcstudiopro.finance.ui

import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.finance.*
import com.example.calcstudiopro.finance.interest.*
import com.example.calcstudiopro.statistics.graph.ui.GraphCursor
import com.example.calcstudiopro.statistics.graph.ui.GraphCursorMark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal

private val mechanismLabels = listOf(true to "Simples", false to "Composés")
private val rateKinds = listOf(false to "Nominal", true to "Effectif")
private val fractionKinds = listOf(false to "Exponentielle", true to "Prorata simple")
private val comparisonKinds = listOf(false to "Même taux annuel effectif", true to "Même taux annuel nominal")

@Composable
internal fun InterestToolScreen(
    viewModel: FinanceViewModel,
    onMode: () -> Unit,
    onBack: () -> Unit,
    onTable: () -> Unit,
    onGraph: () -> Unit,
    onUnderstand: () -> Unit
) {
    val sessions = viewModel.sessions
    val forms by sessions.states.collectAsState()
    val initial = remember { sessions.state(interestTool) }
    val form = forms[interestTool.id] ?: initial
    val option = InterestOptions.read(form.options)
    val state by viewModel.state.collectAsState()
    val settings = state.saved?.settings ?: FinanceSettings()
    val update: (InterestOptions) -> Unit = { changeInterestOptions(sessions, it) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    FinancePage("Intérêts", onMode, onBack) {
        FinanceMessage(state.message) { viewModel.notify(null) }
        InterestOptionsRow {
            mechanismLabels.forEach { (simple, title) ->
                FilterChip(option.simple == simple, { update(option.copy(simple = simple)) }, { Text(title) },
                    modifier = Modifier.testTag(if (simple) "interest-simple" else "interest-compound"))
            }
        }
        FinanceForm(
            interestTool, form, settings,
            onEdit = { id, raw -> sessions.edit(interestTool, id, raw) },
            onSelect = { sessions.selectUnknown(interestTool, it) },
            onReset = {
                expanded = false
                sessions.reset(interestTool)
                viewModel.notify(null)
            },
            onValidate = { viewModel.validate(interestTool) },
            onUnderstand = onUnderstand,
            validateLabel = "Enregistrer",
            resultLabel = { id ->
                when {
                    id == RETURN -> "Rendement global"
                    id == NOMINAL && option.effective -> if (option.frequency == Frequency.CONTINUOUS) "Taux continu" else "Taux nominal annuel"
                    id == EFFECTIVE && !option.effective -> "Taux effectif annuel"
                    else -> null
                }
            },
            onTable = onTable,
            onGraph = onGraph,
            additionalInputs = {
                InterestOptionsRow {
                    InterestSelect("Unité", option.duration, durationUnits.map { it to it.label }) {
                        update(option.copy(duration = it))
                    }
                    if (!option.simple) {
                        InterestSelect("Capitalisation", option.frequency, Frequency.entries.map { it to it.label }) {
                            update(option.copy(frequency = it, granularity = if (it == Frequency.CONTINUOUS &&
                                option.granularity == "CAPITALIZATION") "ANNUAL" else option.granularity))
                        }
                        val kinds = if (option.frequency == Frequency.CONTINUOUS) listOf(false to "Continu", true to "Effectif")
                        else rateKinds
                        InterestSelect("Nature du taux", option.effective, kinds) { update(option.copy(effective = it)) }
                    }
                }
                Text("Unité : ${option.duration.label} · Convention : ${option.days} j/an")
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (option.simple || option.frequency == Frequency.CONTINUOUS) "Options de calcul"
                    else "Options de calcul · ${if (option.prorata) "Prorata simple" else "Exponentielle"}")
                }
                if (expanded) InterestOptionsRow {
                    InterestSelect("Convention annuelle", option.days, listOf(365 to "365 jours", 360 to "360 jours")) {
                        update(option.copy(days = it))
                    }
                    if (!option.simple && option.frequency != Frequency.CONTINUOUS) {
                        InterestSelect("Périodes fractionnaires", option.prorata, fractionKinds) {
                            update(option.copy(prorata = it))
                        }
                    }
                }
                if (form.availableResult?.values?.get(INITIAL)?.number?.signum() == 0) {
                    Text("Le rendement global est indéfini lorsque le capital initial est nul.")
                }
            }
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun InterestOptionsRow(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun <T> InterestSelect(
    label: String,
    selected: T,
    entries: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text("$label · ${entries.firstOrNull { it.first == selected }?.second.orEmpty()}")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            entries.forEach { (value, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = {
                    open = false
                    onSelect(value)
                })
            }
        }
    }
}

@Composable
private fun interestCalculation(viewModel: FinanceViewModel): FinanceCalculation? {
    val forms by viewModel.sessions.states.collectAsState()
    val existing = forms[interestTool.id]
    return remember(existing) { viewModel.sessions.validatedCalculation(interestTool) }
}

@Composable
internal fun InterestTableRoute(viewModel: FinanceViewModel, onMode: () -> Unit, onBack: () -> Unit) {
    val calculation = interestCalculation(viewModel)
    val state by viewModel.state.collectAsState()
    if (calculation == null) {
        FinancePage("Tableau", onMode, onBack) { Text("Complétez le calcul pour afficher le tableau.") }
        return
    }
    val model = remember(calculation) { InterestEvolution.from(calculation) }
    val generated by produceState<Pair<InterestEvolution, InterestTable>?>(null, model) {
        value = model to withContext(Dispatchers.Default) { buildInterestTable(model) }
    }
    val result = generated?.takeIf { it.first == model }?.second
    val options = model.options
    val granularities = Frequency.entries.filterNot { it == Frequency.CONTINUOUS }.map { it.name to it.label } +
        if (!options.simple && options.frequency != Frequency.CONTINUOUS)
            listOf("CAPITALIZATION" to "Période de capitalisation") else emptyList()
    FinanceTableScreen("Évolution du capital", (result as? InterestTable.Data)?.table,
        state.saved?.settings ?: FinanceSettings(), onMode, onBack, options.csvNature) {
        InterestSelect("Granularité", options.granularity, granularities) { selected ->
            changeInterestOptions(viewModel.sessions, options.copy(granularity = selected))
        }
        when (result) {
            null -> CircularProgressIndicator()
            InterestTable.Limit -> Text("Ce tableau dépasserait 10 000 lignes. Choisissez une granularité plus large.")
            InterestTable.Range -> Text("Les données dépassent la plage numérique du tableau.")
            is InterestTable.Data -> Unit
        }
    }
}

@Composable
internal fun InterestGraphRoute(viewModel: FinanceViewModel, onMode: () -> Unit, onBack: () -> Unit) {
    val calculation = interestCalculation(viewModel)
    val state by viewModel.state.collectAsState()
    val settings = state.saved?.settings ?: FinanceSettings()
    val symbol = settings.currencySymbol
    val model = remember(calculation) { calculation?.let(InterestEvolution::from) }
    val graph = remember(model, symbol) {
        try { model?.let { buildInterestGraph(it, symbol) } }
        catch (_: ArithmeticException) { null }
    }
    if (model == null || graph == null) {
        FinancePage("Graphique", onMode, onBack) {
            Text(if (model == null) "Complétez le calcul pour afficher le graphique."
                else "Les valeurs dépassent la plage disponible pour le graphique.")
        }
        return
    }
    val palette = if (isSystemInDarkTheme()) listOf(Color(0xFF92C7FF), Color(0xFF80D9A5), Color(0xFFB6BCC2))
    else listOf(Color(0xFF155AB5), Color(0xFF14683E), Color(0xFF62686E))
    val option = model.options
    val term = graph.duration
    var position by rememberSaveable(term.number.toString(), term.unit.id) { mutableStateOf(term.number.toString()) }
    val selected = position.toBigDecimal().coerceIn(BigDecimal.ZERO, term.number)
    val readout = remember(graph, selected) {
        try { graph.readingAt(selected) } catch (_: ArithmeticException) { null }
    }
    val final = remember(graph) { graph.finalReading }
    val marks = buildList {
        for (outcome in listOfNotNull(readout?.primary, readout?.alternate)) {
            add(GraphCursorMark(outcome.capital.toDouble(), if (outcome.simple) 0 else 1))
        }
        add(GraphCursorMark(model.initial.toDouble(), 2))
    }
    val reading = FinanceGraphReading(
        cursor = GraphCursor(selected.toDouble(), marks),
        onSelectTime = { if (it.isFinite()) position = it.toBigDecimal().coerceIn(BigDecimal.ZERO, term.number).toString() },
        fraction = if (term.number.signum() == 0) 0f else selected.divide(term.number, interestPrecision).toFloat(),
        onSelectFraction = { position = term.number.multiply(it.toString().toBigDecimal(), interestPrecision).toString() },
        hasDuration = term.number.signum() > 0,
        xTickLabel = { presentFinanceNumber(FinanceValue(it.toBigDecimal(), term.unit), settings).label },
        yTickLabel = { presentFinanceNumber(FinanceValue(it.toBigDecimal(), FinanceUnit.AMOUNT), settings).label }
    )
    FinanceGraphScreen(graph.snapshot, onMode, palette, controls = {
        InterestOptionsRow {
            FilterChip(option.showComparison, {
                changeInterestOptions(viewModel.sessions, option.copy(showComparison = !option.showComparison))
            }, { Text("Comparer les mécanismes") })
            if (option.showComparison) {
                InterestSelect("Comparaison", option.nominalComparison, comparisonKinds) {
                    changeInterestOptions(viewModel.sessions, option.copy(nominalComparison = it))
                }
            }
        }
    }, conventions = {
        Text(option.graphConvention(), style = MaterialTheme.typography.bodySmall)
        graph.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }, reading = reading, readingPanel = {
        if (readout != null) InterestReadingPanel(readout, graph.comparisonRequested, settings)
        else FinanceSummaryPanel("Lecture à ${formatFinanceValue(FinanceValue(selected, term.unit), settings)}") {
            Text("Valeurs hors plage à la durée sélectionnée.")
        }
    }, finalPanel = {
        InterestFinalPanel(final, graph.comparisonRequested, settings)
    }, onBack = onBack)
}
