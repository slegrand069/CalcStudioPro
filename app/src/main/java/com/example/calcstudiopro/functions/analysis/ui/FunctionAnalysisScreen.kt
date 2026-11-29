package com.example.calcstudiopro.functions.analysis.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.CircularProgressIndicator
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import com.example.calcstudiopro.domain.functions.DerivativeEvaluation
import com.example.calcstudiopro.domain.functions.analysis.CurvatureKind
import com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind
import com.example.calcstudiopro.domain.functions.analysis.InflectionKind
import com.example.calcstudiopro.domain.functions.analysis.StudyPointKind
import com.example.calcstudiopro.domain.functions.analysis.VariationKind
import com.example.calcstudiopro.functions.FunctionStudyViewModel
import com.example.calcstudiopro.functions.domain.FunctionColor
import com.example.calcstudiopro.functions.domain.FunctionSlot
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.graph.FunctionGraphOpenContext
import com.example.calcstudiopro.functions.domain.FunctionAnalysisSettings
import com.example.calcstudiopro.functions.domain.FunctionAnalysisFormSettings
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryEntry
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryType
import com.example.calcstudiopro.functions.analysis.ui.analysisContextSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.sqrt

@Composable
fun FunctionAnalysisRoute(
    viewModel: FunctionStudyViewModel,
    analysisViewModel: FunctionAnalysisViewModel,
    initialGraphXMinimum: Double? = null,
    initialGraphXMaximum: Double? = null,
    onBack: () -> Unit,
    onOpenGraph: (FunctionGraphOpenContext) -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val analysisState by analysisViewModel.state.collectAsStateWithLifecycle()
    DisposableEffect(analysisViewModel) {
        onDispose { analysisViewModel.cancelForLeavingScreen() }
    }
    FunctionAnalysisScreen(
        study = state.study,
        loadError = state.loadError,
        initialGraphXMinimum = initialGraphXMinimum,
        initialGraphXMaximum = initialGraphXMaximum,
        analysisState = analysisState,
        onObserveAnalysis = analysisViewModel::observe,
        onInvalidateAnalysis = analysisViewModel::invalidate,
        onCancelAnalysis = analysisViewModel::cancel,
        onRunSearch = { study, first, second, min, max, level ->
            analysisViewModel.search(study, first, second, min, max, level)
            viewModel.addAnalysisHistoryEntry(historyEntry(study,
                if (second == null) FunctionAnalysisHistoryType.ROOTS else FunctionAnalysisHistoryType.INTERSECTIONS,
                listOfNotNull(first, second), min, max, null, level))
        },
        onRunStudy = { study, slot, min, max, level ->
            analysisViewModel.study(study, slot, min, max, level)
            viewModel.addAnalysisHistoryEntry(historyEntry(study, FunctionAnalysisHistoryType.FUNCTION_STUDY, listOf(slot), min, max, null, level))
        },
        onRunPoint = { study, slot, x, tangent -> analysisViewModel.point(study, slot, x, tangent) },
        onUpdateAnalysisSettings = viewModel::updateAnalysisSettings,
        onDeleteHistoryEntry = viewModel::deleteAnalysisHistoryEntry,
        onClearHistory = viewModel::clearAnalysisHistory,
        onAddPointHistory = { study, slot, x, tangent ->
            viewModel.addAnalysisHistoryEntry(historyEntry(study,
                if (tangent) FunctionAnalysisHistoryType.TANGENT_NORMAL else FunctionAnalysisHistoryType.DERIVATIVES,
                listOf(slot), null, null, x, null))
        },
        onBack = onBack,
        onOpenGraph = {
            state.study?.let(analysisViewModel::graphOpenContext)?.let(onOpenGraph)
        }
    )
}

private fun historyEntry(
    study: FunctionStudy,
    type: FunctionAnalysisHistoryType,
    slots: List<FunctionSlotId>,
    minimum: Double?,
    maximum: Double?,
    point: Double?,
    level: RootSearchLevel?
): FunctionAnalysisHistoryEntry {
    val context = study.analysisContextSnapshot(slots.toSet())
    return FunctionAnalysisHistoryEntry(
        timestampEpochMillis = System.currentTimeMillis(), type = type, studyId = study.id,
        functionSlots = context.functions.map { it.slotId },
        expressions = context.functions.associate { it.slotId to it.validatedExpression },
        parameters = context.parameters, angleMode = context.angleMode,
        minimumX = minimum, maximumX = maximum, pointX = point, level = level
    )
}

@Composable
private fun AnalysisHistorySection(
    entries: List<FunctionAnalysisHistoryEntry>,
    onRecall: (FunctionAnalysisHistoryEntry) -> Unit,
    onDelete: (String) -> Unit,
    onClear: () -> Unit,
    notice: String?,
    onDismissNotice: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().testTag("analysis-history-section")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
                Text("Historique", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("${entries.size} / 30", style = MaterialTheme.typography.bodySmall)
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (expanded) "Replier l’historique" else "Déplier l’historique")
            }
            if (expanded) {
                if (notice != null) {
                    Text(notice, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp).clickable(onClick = onDismissNotice).testTag("analysis-history-context-warning"))
                }
                if (entries.isEmpty()) Text("Aucune analyse mémorisée.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                entries.forEach { entry ->
                    HorizontalDivider(Modifier.padding(vertical = 5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.type.historyLabel() + " · " + entry.functionSlots.joinToString(", ") { it.code }, fontWeight = FontWeight.Medium)
                            Text(entry.functionSlots.joinToString(" ; ") { slot -> "${slot.code}(x) = ${entry.expressions[slot].orEmpty()}" },
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            val context = buildList {
                                add(entry.angleMode.name)
                                entry.parameters.forEach { (name, value) -> add("$name = ${value.toUiNumber()}") }
                            }.joinToString(" · ")
                            Text(context, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                            val coordinates = if (entry.minimumX != null) "[${entry.minimumX.toUiNumber()} ; ${entry.maximumX?.toUiNumber()}] · ${entry.level?.name.orEmpty()}"
                                else "x = ${entry.pointX?.toUiNumber()}"
                            Text("$coordinates · ${SimpleDateFormat("dd/MM/yy HH:mm", Locale.FRANCE).format(Date(entry.timestampEpochMillis))}", style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = { onRecall(entry) }, modifier = Modifier.testTag("analysis-history-recall-${entry.id}")) { Text("Rappeler") }
                        }
                        IconButton(onClick = { onDelete(entry.id) }, modifier = Modifier.testTag("analysis-history-delete-${entry.id}")) {
                            Icon(Icons.Default.Delete, contentDescription = "Supprimer cette entrée")
                        }
                    }
                }
                if (entries.isNotEmpty()) TextButton(onClick = onClear, modifier = Modifier.testTag("analysis-history-clear")) { Text("Effacer l’historique") }
            }
        }
    }
}

private fun FunctionAnalysisHistoryType.historyLabel(): String = when (this) {
    FunctionAnalysisHistoryType.ROOTS -> "Racines"
    FunctionAnalysisHistoryType.INTERSECTIONS -> "Intersections"
    FunctionAnalysisHistoryType.FUNCTION_STUDY -> "Étude de fonction"
    FunctionAnalysisHistoryType.DERIVATIVES -> "Dérivées"
    FunctionAnalysisHistoryType.TANGENT_NORMAL -> "Tangente et normale"
}

@Composable
fun FunctionAnalysisScreen(
    study: FunctionStudy?,
    loadError: String? = null,
    initialGraphXMinimum: Double? = null,
    initialGraphXMaximum: Double? = null,
    analysisState: FunctionAnalysisUiState = FunctionAnalysisUiState.NoResult,
    onObserveAnalysis: (FunctionStudy, String) -> Unit = { _, _ -> },
    onInvalidateAnalysis: () -> Unit = {},
    onCancelAnalysis: () -> Unit = {},
    onRunSearch: (FunctionStudy, FunctionSlotId, FunctionSlotId?, Double, Double, RootSearchLevel) -> Unit = { _, _, _, _, _, _ -> },
    onRunStudy: (FunctionStudy, FunctionSlotId, Double, Double, RootSearchLevel) -> Unit = { _, _, _, _, _ -> },
    onRunPoint: (FunctionStudy, FunctionSlotId, Double, Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateAnalysisSettings: (FunctionAnalysisSettings) -> Unit = {},
    onDeleteHistoryEntry: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onAddPointHistory: (FunctionStudy, FunctionSlotId, Double, Boolean) -> Unit = { _, _, _, _ -> },
    onBack: () -> Unit,
    onOpenGraph: () -> Unit = {}
) {
    val studyKey = study?.id.toString()
    val available = study?.slots?.filter { !it.validatedExpression.isNullOrBlank() }.orEmpty()
    val storedSettings = study?.analysisSettings ?: FunctionAnalysisSettings()
    var family by rememberSaveable(studyKey) { mutableStateOf(FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS) }
    var selectedCode by rememberSaveable(studyKey) { mutableStateOf(storedSettings.roots.selectedSlot.code) }
    var secondCode by rememberSaveable(studyKey) { mutableStateOf(storedSettings.intersections.secondSlot.code) }
    val defaultMin = initialGraphXMinimum?.takeIf { it.isFinite() } ?: -5.0
    val defaultMax = initialGraphXMaximum?.takeIf { it.isFinite() && it > defaultMin } ?: 5.0
    var minimumText by rememberSaveable(studyKey) { mutableStateOf(storedSettings.roots.minimumX.toUiNumber()) }
    var maximumText by rememberSaveable(studyKey) { mutableStateOf(storedSettings.roots.maximumX.toUiNumber()) }
    var pointText by rememberSaveable(studyKey) { mutableStateOf(storedSettings.derivatives.pointX.toUiNumber()) }
    var levelName by rememberSaveable(studyKey) { mutableStateOf(storedSettings.roots.level.name) }
    var intersectionMode by rememberSaveable(studyKey) { mutableStateOf(false) }
    var minimumError by rememberSaveable(studyKey) { mutableStateOf<String?>(null) }
    var maximumError by rememberSaveable(studyKey) { mutableStateOf<String?>(null) }
    var pointError by rememberSaveable(studyKey) { mutableStateOf<String?>(null) }
    var showHelp by remember { mutableStateOf(false) }
    var showHistoryClearConfirmation by remember { mutableStateOf(false) }
    var pendingHistoryDelete by remember { mutableStateOf<String?>(null) }
    var recallNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(studyKey, family, intersectionMode, storedSettings) {
        val form = when (family) {
            FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> if (intersectionMode) storedSettings.intersections else storedSettings.roots
            FunctionAnalysisFamily.FUNCTION_STUDY -> storedSettings.functionStudy
            FunctionAnalysisFamily.DERIVATIVES -> storedSettings.derivatives
            FunctionAnalysisFamily.TANGENT_NORMAL -> storedSettings.tangentNormal
        }
        selectedCode = form.selectedSlot.code
        secondCode = form.secondSlot.code
        minimumText = form.minimumX.toUiNumber()
        maximumText = form.maximumX.toUiNumber()
        pointText = form.pointX.toUiNumber()
        levelName = form.level.name
    }

    fun persistFormSettings() {
        val current = study ?: return
        val old = current.analysisSettings
        val min = FunctionAnalysisFormValidation.point(minimumText)
        val max = FunctionAnalysisFormValidation.point(maximumText)
        val point = FunctionAnalysisFormValidation.point(pointText)
        val selected = FunctionSlotId.entries.firstOrNull { it.code == selectedCode } ?: return
        val second = FunctionSlotId.entries.firstOrNull { it.code == secondCode } ?: FunctionSlotId.F2
        val levelValue = RootSearchLevel.entries.firstOrNull { it.name == levelName } ?: RootSearchLevel.STANDARD
        val oldForm = when (family) {
            FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> if (intersectionMode) old.intersections else old.roots
            FunctionAnalysisFamily.FUNCTION_STUDY -> old.functionStudy
            FunctionAnalysisFamily.DERIVATIVES -> old.derivatives
            FunctionAnalysisFamily.TANGENT_NORMAL -> old.tangentNormal
        }
        val updated = oldForm.copy(
            selectedSlot = selected, secondSlot = second,
            minimumX = min?.takeIf { max != null && it < max } ?: oldForm.minimumX,
            maximumX = max?.takeIf { min != null && it > min } ?: oldForm.maximumX,
            pointX = point ?: oldForm.pointX, level = levelValue
        )
        val next = when (family) {
            FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> if (intersectionMode) old.copy(intersections = updated) else old.copy(roots = updated)
            FunctionAnalysisFamily.FUNCTION_STUDY -> old.copy(functionStudy = updated)
            FunctionAnalysisFamily.DERIVATIVES -> old.copy(derivatives = updated)
            FunctionAnalysisFamily.TANGENT_NORMAL -> old.copy(tangentNormal = updated)
        }
        onUpdateAnalysisSettings(next)
    }

    val selectedId = FunctionSlotId.entries.firstOrNull { it.code == selectedCode }
    val selectedSecondId = FunctionSlotId.entries.firstOrNull { it.code == secondCode }
    val selectedSlot = selectedId?.let { id -> study?.slot(id)?.takeIf { it.validatedExpression != null } }
    val parameterNames = remember(study?.id, selectedCode, secondCode, family, intersectionMode) {
        val ids = if (family == FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS && intersectionMode) listOfNotNull(selectedId, selectedSecondId)
            else listOfNotNull(selectedId)
        ids.flatMap { id -> study?.slot(id)?.usedParameters.orEmpty() }.toSortedSet()
    }
    val level = RootSearchLevel.entries.firstOrNull { it.name == levelName } ?: RootSearchLevel.STANDARD
    val searchValidation = remember(minimumText, maximumText, available, selectedCode, secondCode, intersectionMode) {
        FunctionAnalysisFormValidation.search(
            minimumText, maximumText, available.map { it.id.code }.toSet(), selectedCode,
            secondCode.takeIf { it.isNotBlank() }, intersectionMode
        )
    }
    val currentIdentityKey = when (family) {
        FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> {
            val parsed = searchValidation.interval
            val validSelection = selectedId != null && (!intersectionMode || (selectedSecondId != null && selectedSecondId != selectedId))
            if (study != null && parsed != null && searchValidation.selectionError == null && validSelection) {
                val ids = if (intersectionMode) setOf(selectedId!!, selectedSecondId!!) else setOf(selectedId!!)
                FunctionAnalysisIdentity.search(study.analysisContextSnapshot(ids), selectedId, selectedSecondId.takeIf { intersectionMode }, parsed.minimum, parsed.maximum, level)
            } else listOf("invalid-search", studyKey, selectedCode, secondCode, intersectionMode, minimumText, maximumText, levelName).joinToString("|")
        }
        FunctionAnalysisFamily.FUNCTION_STUDY -> {
            val parsed = FunctionAnalysisFormValidation.interval(minimumText, maximumText).value
            if (study != null && parsed != null && selectedSlot != null && selectedId != null)
                FunctionAnalysisIdentity.study(study.analysisContextSnapshot(setOf(selectedId)), selectedId, parsed.minimum, parsed.maximum, level)
            else listOf("invalid-study", studyKey, selectedCode, minimumText, maximumText, levelName).joinToString("|")
        }
        FunctionAnalysisFamily.DERIVATIVES, FunctionAnalysisFamily.TANGENT_NORMAL -> {
            val x = FunctionAnalysisFormValidation.point(pointText)
            if (study != null && x != null && selectedSlot != null && selectedId != null)
                FunctionAnalysisIdentity.point(study.analysisContextSnapshot(setOf(selectedId)), selectedId, x, family == FunctionAnalysisFamily.TANGENT_NORMAL)
            else listOf("invalid-point", studyKey, family.name, selectedCode, pointText).joinToString("|")
        }
    }
    val pointIdentity = currentIdentityKey
    LaunchedEffect(studyKey, currentIdentityKey) { study?.let { onObserveAnalysis(it, currentIdentityKey) } }
    LaunchedEffect(studyKey, family, selectedId, pointIdentity) {
        if (study != null && (family == FunctionAnalysisFamily.DERIVATIVES || family == FunctionAnalysisFamily.TANGENT_NORMAL)) {
            val x = FunctionAnalysisFormValidation.point(pointText)
            if (x != null && selectedSlot != null && selectedId != null) onRunPoint(study, selectedId, x, family == FunctionAnalysisFamily.TANGENT_NORMAL)
            else onInvalidateAnalysis()
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { scaffoldPadding ->
        Column(Modifier.fillMaxSize().padding(scaffoldPadding)) {
            Row(
                Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(44.dp).testTag("analysis-back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour aux fonctions")
                }
                Text("Analyse", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showHelp = true }, modifier = Modifier.size(44.dp).testTag("analysis-help")) {
                    Icon(Icons.Default.HelpOutline, contentDescription = "Aide sur les analyses")
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().imePadding().testTag("analysis-content"),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FunctionAnalysisFamily.entries.chunked(2).forEach { rowFamilies ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowFamilies.forEach { option ->
                                    val active = family == option
                                    FamilyButton(option, active, Modifier.weight(1f).testTag("analysis-family-${option.name}")) {
                                        family = option
                                        onInvalidateAnalysis()
                                        minimumError = null
                                        maximumError = null
                                        pointError = null
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    if (study == null) {
                        InfoCard(loadError ?: "Aucune étude de fonctions active.")
                    } else {
                        ContextSummary(study, parameterNames)
                    }
                }

                if (study != null) {
                    item {
                        when (family) {
                            FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> SearchForm(
                                available, selectedCode, secondCode, intersectionMode,
                                minimumText, maximumText, minimumError, maximumError, level,
                                onSelectFirst = { selectedCode = it; onInvalidateAnalysis(); persistFormSettings() },
                                onSelectSecond = { secondCode = it; onInvalidateAnalysis(); persistFormSettings() },
                                onMode = { intersectionMode = it; onInvalidateAnalysis(); minimumError = null; maximumError = null },
                                onMinimum = { minimumText = it; minimumError = null; maximumError = null; onInvalidateAnalysis(); persistFormSettings() },
                                onMaximum = { maximumText = it; minimumError = null; maximumError = null; onInvalidateAnalysis(); persistFormSettings() },
                                onLevel = { levelName = it.name; onInvalidateAnalysis(); persistFormSettings() },
                                onSearch = {
                                    minimumError = searchValidation.intervalErrors["x-min"]
                                    maximumError = searchValidation.intervalErrors["x-max"]
                                    if (searchValidation.isValid) {
                                        val parsed = searchValidation.interval!!
                                        val first = selectedId
                                        if (first != null) onRunSearch(study, first, selectedSecondId.takeIf { intersectionMode }, parsed.minimum, parsed.maximum, level)
                                    }
                                },
                                validationMessage = searchValidation.selectionError,
                                ready = searchValidation.isValid
                            )
                            FunctionAnalysisFamily.FUNCTION_STUDY -> FunctionStudyForm(
                                available, selectedCode, minimumText, maximumText, minimumError, maximumError, level,
                                onSelect = { selectedCode = it; onInvalidateAnalysis(); persistFormSettings() },
                                onMinimum = { minimumText = it; minimumError = null; maximumError = null; onInvalidateAnalysis(); persistFormSettings() },
                                onMaximum = { maximumText = it; minimumError = null; maximumError = null; onInvalidateAnalysis(); persistFormSettings() },
                                onLevel = { levelName = it.name; onInvalidateAnalysis(); persistFormSettings() },
                                onAnalyze = {
                                    val validation = FunctionAnalysisFormValidation.interval(minimumText, maximumText)
                                    minimumError = validation.errors["x-min"]; maximumError = validation.errors["x-max"]
                                    if (validation.value != null && selectedSlot != null) {
                                        selectedId?.let { onRunStudy(study, it, validation.value.minimum, validation.value.maximum, level) }
                                    }
                                }, ready = selectedSlot != null
                            )
                            FunctionAnalysisFamily.DERIVATIVES -> PointForm(
                                available, selectedCode, pointText, pointError, selectedSlot != null,
                                tangent = false,
                                onSelect = { selectedCode = it; onInvalidateAnalysis(); persistFormSettings() },
                                onPoint = { pointText = it; pointError = if (FunctionAnalysisFormValidation.point(it) == null) "Saisissez un nombre fini." else null; persistFormSettings() }
                            )
                            FunctionAnalysisFamily.TANGENT_NORMAL -> PointForm(
                                available, selectedCode, pointText, pointError, selectedSlot != null,
                                tangent = true,
                                onSelect = { selectedCode = it; onInvalidateAnalysis(); persistFormSettings() },
                                onPoint = { pointText = it; pointError = if (FunctionAnalysisFormValidation.point(it) == null) "Saisissez un nombre fini." else null; persistFormSettings() }
                            )
                        }
                    }
                }

                item { AnalysisExecutionContent(analysisState, family, currentIdentityKey, onCancelAnalysis, onOpenGraph) }

                if (study != null && (family == FunctionAnalysisFamily.DERIVATIVES || family == FunctionAnalysisFamily.TANGENT_NORMAL)) {
                    item {
                        val point = FunctionAnalysisFormValidation.point(pointText)
                        if (selectedSlot != null && point != null) {
                            TextButton(onClick = { onAddPointHistory(study, selectedSlot.id, point, family == FunctionAnalysisFamily.TANGENT_NORMAL) },
                                modifier = Modifier.fillMaxWidth().testTag("analysis-history-add-point")) {
                                Text("Ajouter à l’historique")
                            }
                        }
                    }
                }

                if (study != null) {
                    item {
                        AnalysisHistorySection(
                            entries = study.analysisHistory,
                            onRecall = { entry ->
                                if (entry.studyId != study.id) {
                                    recallNotice = "Cette analyse appartient à une autre étude."
                                } else {
                                    val unavailable = entry.functionSlots.any { slot ->
                                        study.slot(slot).validatedExpression == null
                                    }
                                    val changedFunctions = entry.expressions.any { (slot, expression) -> study.slot(slot).validatedExpression != expression }
                                    val changedParameters = entry.parameters.any { (name, value) -> study.parameters.value(name) != value }
                                    val changedAngle = entry.angleMode != study.angleMode
                                    recallNotice = when {
                                        unavailable -> "Une fonction d’origine n’est plus disponible. Choisissez explicitement une fonction actuelle avant de lancer l’analyse."
                                        changedFunctions || changedParameters || changedAngle -> "Le contexte a changé. Le formulaire utilisera les fonctions et paramètres actuels."
                                        else -> null
                                    }
                                    val restoredFamily = when (entry.type) {
                                        FunctionAnalysisHistoryType.ROOTS, FunctionAnalysisHistoryType.INTERSECTIONS -> FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS
                                        FunctionAnalysisHistoryType.FUNCTION_STUDY -> FunctionAnalysisFamily.FUNCTION_STUDY
                                        FunctionAnalysisHistoryType.DERIVATIVES -> FunctionAnalysisFamily.DERIVATIVES
                                        FunctionAnalysisHistoryType.TANGENT_NORMAL -> FunctionAnalysisFamily.TANGENT_NORMAL
                                    }
                                    family = restoredFamily
                                    intersectionMode = entry.type == FunctionAnalysisHistoryType.INTERSECTIONS
                                    selectedCode = entry.functionSlots.first().code
                                    secondCode = entry.functionSlots.getOrNull(1)?.code ?: secondCode
                                    entry.minimumX?.let { minimumText = it.toUiNumber() }
                                    entry.maximumX?.let { maximumText = it.toUiNumber() }
                                    entry.pointX?.let { pointText = it.toUiNumber() }
                                    entry.level?.let { levelName = it.name }
                                    val priorSettings = study.analysisSettings
                                    val oldForm = when (restoredFamily) {
                                        FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> if (entry.type == FunctionAnalysisHistoryType.INTERSECTIONS) priorSettings.intersections else priorSettings.roots
                                        FunctionAnalysisFamily.FUNCTION_STUDY -> priorSettings.functionStudy
                                        FunctionAnalysisFamily.DERIVATIVES -> priorSettings.derivatives
                                        FunctionAnalysisFamily.TANGENT_NORMAL -> priorSettings.tangentNormal
                                    }
                                    val recalled = oldForm.copy(
                                        selectedSlot = entry.functionSlots.first(),
                                        secondSlot = entry.functionSlots.getOrNull(1) ?: oldForm.secondSlot,
                                        minimumX = entry.minimumX ?: oldForm.minimumX,
                                        maximumX = entry.maximumX ?: oldForm.maximumX,
                                        pointX = entry.pointX ?: oldForm.pointX,
                                        level = entry.level ?: oldForm.level
                                    )
                                    val recalledSettings = when (restoredFamily) {
                                        FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> if (entry.type == FunctionAnalysisHistoryType.INTERSECTIONS) priorSettings.copy(intersections = recalled) else priorSettings.copy(roots = recalled)
                                        FunctionAnalysisFamily.FUNCTION_STUDY -> priorSettings.copy(functionStudy = recalled)
                                        FunctionAnalysisFamily.DERIVATIVES -> priorSettings.copy(derivatives = recalled)
                                        FunctionAnalysisFamily.TANGENT_NORMAL -> priorSettings.copy(tangentNormal = recalled)
                                    }
                                    onUpdateAnalysisSettings(recalledSettings)
                                    onInvalidateAnalysis()
                                }
                            },
                            onDelete = { pendingHistoryDelete = it },
                            onClear = { showHistoryClearConfirmation = true },
                            notice = recallNotice,
                            onDismissNotice = { recallNotice = null }
                        )
                    }
                }
            }
        }
    }
    if (showHistoryClearConfirmation) AlertDialog(
        onDismissRequest = { showHistoryClearConfirmation = false },
        title = { Text("Effacer l’historique ?") },
        text = { Text("Les demandes mémorisées pour cette étude seront supprimées.") },
        confirmButton = { TextButton(onClick = { onClearHistory(); showHistoryClearConfirmation = false }) { Text("Effacer") } },
        dismissButton = { TextButton(onClick = { showHistoryClearConfirmation = false }) { Text("Annuler") } }
    )
    pendingHistoryDelete?.let { entryId -> AlertDialog(
        onDismissRequest = { pendingHistoryDelete = null },
        title = { Text("Supprimer cette entrée ?") },
        confirmButton = { TextButton(onClick = { onDeleteHistoryEntry(entryId); pendingHistoryDelete = null }) { Text("Supprimer") } },
        dismissButton = { TextButton(onClick = { pendingHistoryDelete = null }) { Text("Annuler") } }
    ) }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("À propos des analyses") },
            text = { Text("Choisissez une famille d’analyse, une fonction validée et les paramètres de l’étude. Les recherches sur intervalle sont lancées à la demande ; les dérivées et tangentes sont actualisées automatiquement.") },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("Compris") } }
        )
    }
}

@Composable
private fun ContextSummary(study: FunctionStudy, parameters: Set<Char>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(study.angleMode.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            if (parameters.isNotEmpty()) {
                Text("  •  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(parameters.joinToString("   ") { name -> "$name = ${(study.parameters.values[name] ?: 1.0).toUiNumber()}" },
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Text("  •  Aucun paramètre utilisé", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AnalysisExecutionContent(
    state: FunctionAnalysisUiState,
    family: FunctionAnalysisFamily,
    currentIdentityKey: String,
    onCancel: () -> Unit,
    onOpenGraph: () -> Unit
) {
    val request = when (state) {
        is FunctionAnalysisUiState.Running -> state.request
        is FunctionAnalysisUiState.Available -> state.request
        is FunctionAnalysisUiState.Partial -> state.request
        is FunctionAnalysisUiState.Stale -> state.request
        else -> null
    }
    if (request != null && request.family() != family) return
    val mismatched = request != null && request.identityKey != currentIdentityKey
    if (mismatched) {
        val previous = when (state) {
            is FunctionAnalysisUiState.Available -> state.result
            is FunctionAnalysisUiState.Partial -> state.result
            is FunctionAnalysisUiState.Stale -> state.previousResult
            else -> null
        }
        if (previous != null) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoCard("Résultat obsolète : la demande ou le contexte de l’étude a changé. Relancez l’analyse.")
            AnalysisPayloadContent(previous, request!!, partial = state is FunctionAnalysisUiState.Partial, stale = true, onOpenGraph = null)
        } else InfoCard("Calcul précédent invalidé. Lancez l’analyse avec les paramètres courants.")
        return
    }
    when (state) {
        FunctionAnalysisUiState.NoResult, FunctionAnalysisUiState.Ready -> InfoCard("Aucun résultat pour le moment.")
        is FunctionAnalysisUiState.InvalidForm -> InfoCard(state.fieldErrors.values.joinToString(" "))
        is FunctionAnalysisUiState.Running -> SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                Text(if (state.cancellationRequested) "Annulation demandée…" else "Calcul en cours…", modifier = Modifier.weight(1f))
                TextButton(onClick = onCancel, enabled = !state.cancellationRequested) { Text("Annuler") }
            }
        }
        FunctionAnalysisUiState.Cancelled -> InfoCard("Calcul annulé. Aucun résultat complet n’a été publié.")
        is FunctionAnalysisUiState.TechnicalError -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoCard(state.message)
            state.diagnostic?.let { ExpandableSection("Détails") {
                Text("Une erreur technique a interrompu le calcul. Vous pouvez réessayer ; aucun résultat n’a été publié comme actuel.", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            } }
        }
        is FunctionAnalysisUiState.Stale -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoCard("Résultat obsolète : les paramètres de l’étude ou la demande ont changé. Relancez l’analyse.")
            AnalysisPayloadContent(state.previousResult, state.request, partial = false, stale = true, onOpenGraph = null)
        }
        is FunctionAnalysisUiState.Available -> AnalysisPayloadContent(state.result, state.request, partial = false, stale = false, onOpenGraph = onOpenGraph)
        is FunctionAnalysisUiState.Partial -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoCard("Résultat partiel : l’analyse n’a pas été menée à son terme.")
            AnalysisPayloadContent(state.result, state.request, partial = true, stale = false, onOpenGraph = onOpenGraph)
            if (state.diagnostics.isNotEmpty()) ExpandableSection("Diagnostics") { state.diagnostics.forEach { Text(it, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall) } }
        }
    }
}

private fun FunctionAnalysisRequest.family(): FunctionAnalysisFamily = when (this) {
    is FunctionAnalysisRequest.Search -> FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS
    is FunctionAnalysisRequest.FunctionStudy -> FunctionAnalysisFamily.FUNCTION_STUDY
    is FunctionAnalysisRequest.DerivativesAt -> FunctionAnalysisFamily.DERIVATIVES
    is FunctionAnalysisRequest.TangentNormalAt -> FunctionAnalysisFamily.TANGENT_NORMAL
}

@Composable
private fun AnalysisPayloadContent(payload: FunctionAnalysisResultPayload, request: FunctionAnalysisRequest, partial: Boolean, stale: Boolean, onOpenGraph: (() -> Unit)?) {
    when (payload) {
        is FunctionAnalysisResultPayload.Search -> SearchPayload(payload.result, null, partial, onOpenGraph = onOpenGraph)
        is FunctionAnalysisResultPayload.Intersections -> SearchPayload(payload.result, payload.points, partial, payload.supplementalScalarEvaluations, onOpenGraph)
        is FunctionAnalysisResultPayload.Study -> StudyPayload(payload.result, onOpenGraph)
        is FunctionAnalysisResultPayload.Derivatives -> {
            val x = (request as? FunctionAnalysisRequest.DerivativesAt)?.x ?: return
            DerivativePayload(payload.result, x, onOpenGraph)
        }
        is FunctionAnalysisResultPayload.TangentNormal -> TangentPayload(payload.result, onOpenGraph)
    }
}

@Composable
private fun SearchPayload(result: com.example.calcstudiopro.domain.functions.analysis.RootSearchResult,
                          intersections: List<FunctionAnalysisIntersectionResult>?, partial: Boolean,
                          supplementalScalarEvaluations: Int = 0,
                          onOpenGraph: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        GraphAction(onOpenGraph)
        SectionCard {
            Text(if (intersections == null) "Racines détectées" else "Intersections détectées", fontWeight = FontWeight.SemiBold)
            Text("${result.solutions.size} solution(s) validée(s) numériquement · ${result.interval.minimum.toUiNumber()} à ${result.interval.maximum.toUiNumber()}")
            Text(if (partial || result.isPartial) "Recherche partielle · ${result.message}" else result.message,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Aucune solution détectée ne constitue une preuve d’exhaustivité.", style = MaterialTheme.typography.labelSmall)
            when (result.nonIsolatedSolutions) {
                com.example.calcstudiopro.domain.functions.analysis.NonIsolatedSolutions.IDENTICALLY_ZERO_PROVEN -> Text("La fonction recherchée est identiquement nulle sur le domaine vérifié : les solutions ne sont pas isolées.", style = MaterialTheme.typography.bodySmall)
                com.example.calcstudiopro.domain.functions.analysis.NonIsolatedSolutions.SUSPECTED -> Text("Des solutions non isolées sont suspectées. Les points échantillonnés ne sont pas présentés comme une liste d’intersections distinctes.", style = MaterialTheme.typography.bodySmall)
                com.example.calcstudiopro.domain.functions.analysis.NonIsolatedSolutions.NOT_SUSPECTED -> Unit
            }
        }
        if (result.solutions.isNotEmpty() && result.nonIsolatedSolutions == com.example.calcstudiopro.domain.functions.analysis.NonIsolatedSolutions.NOT_SUSPECTED) SectionCard {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(result.solutions.size) { index ->
                    val solution = result.solutions[index]
                    val point = intersections?.firstOrNull { it.x.toBits() == solution.x.toBits() }
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(if (point == null) "x = ${solution.x.toUiNumber()}" else "P${(index + 1).subscript()} = (${point.x.toUiNumber()} ; ${point.y?.toUiNumber() ?: "ordonnée indisponible"})",
                            fontWeight = FontWeight.SemiBold)
                        Text(if (point?.diagnostic != null) point.diagnostic else "Résidu : ${solution.residual.toUiNumber(8)} · validée numériquement",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (index < result.solutions.lastIndex) HorizontalDivider()
                }
            }
        }
        if (result.uncertainCandidates.isNotEmpty() || result.unresolvedZones.isNotEmpty()) ExpandableSection("Candidats incertains et zones non résolues") {
            result.uncertainCandidates.forEach { Text("Candidat x ≈ ${it.x.toUiNumber()} · résidu ${it.residual.toUiNumber(8)}", Modifier.padding(10.dp)) }
            result.unresolvedZones.forEach { Text("[${it.interval.minimum.toUiNumber()} ; ${it.interval.maximum.toUiNumber()}] · ${it.reason}", Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall) }
        }
        ExpandableSection("Diagnostics numériques") {
            Text("${result.statistics.scalarEvaluations} évaluations · ${result.statistics.workUnitsConsumed}/${result.statistics.workBudget} unités · arrêt : ${result.stopReason.searchLabel()}", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
            if (supplementalScalarEvaluations > 0) Text("${supplementalScalarEvaluations} évaluations scalaires complémentaires pour vérifier les ordonnées des intersections.", Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
            result.rejectedCandidates.take(40).forEach { Text("Candidat rejeté sur [${it.interval.minimum.toUiNumber()} ; ${it.interval.maximum.toUiNumber()}] : ${it.reason}", Modifier.padding(horizontal = 12.dp, vertical = 3.dp), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun StudyPayload(result: com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyResult, onOpenGraph: (() -> Unit)?) {
    val points = result.points.sortedBy { it.x }
    val tables = FunctionAnalysisStudyTableBuilder.build(result, Double::toUiNumber)
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        GraphAction(onOpenGraph)
        SectionCard {
            Text("Synthèse", fontWeight = FontWeight.SemiBold)
            Text("Étude numérique sur [${result.interval.minimum.toUiNumber()} ; ${result.interval.maximum.toUiNumber()}] · ${result.stopReason.userLabel()}")
            Text("Meilleure valeur minimale observée : ${result.globalMinimum.value?.toUiNumber() ?: "indisponible"} ${result.globalMinimum.x?.let { "en x=${it.toUiNumber()}" }.orEmpty()}")
            Text("Meilleure valeur maximale observée : ${result.globalMaximum.value?.toUiNumber() ?: "indisponible"} ${result.globalMaximum.x?.let { "en x=${it.toUiNumber()}" }.orEmpty()}")
            if (result.globalMinimum.kind == com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind.ESTABLISHED_GLOBAL) Text("Minimum global établi sur l’intervalle étudié : ${result.globalMinimum.value?.toUiNumber()}")
            if (result.globalMaximum.kind == com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind.ESTABLISHED_GLOBAL) Text("Maximum global établi sur l’intervalle étudié : ${result.globalMaximum.value?.toUiNumber()}")
            Text("Les classifications sont numériques et limitées à l’intervalle étudié.", style = MaterialTheme.typography.labelSmall)
        }
        ExpandableSection("Extrema locaux") { points.filter { it.kind != com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.INTERVAL_ENDPOINT }.forEach { Text("${it.kind.userLabel()} · (${it.x.toUiNumber()} ; ${it.functionValue.value?.toUiNumber() ?: it.functionValue.status.userLabel()}) · ${it.position.userLabel()} · ${it.confidence.userLabel()}", Modifier.padding(8.dp)) } }
        ExpandableSection("Extrema globaux et meilleures valeurs observées") {
            Text("Minimum : ${result.globalMinimum.kind.userLabel()} · ${result.globalMinimum.value?.toUiNumber() ?: "indisponible"} ${result.globalMinimum.x?.let { "en x=${it.toUiNumber()}" }.orEmpty()}", Modifier.padding(8.dp))
            Text("Maximum : ${result.globalMaximum.kind.userLabel()} · ${result.globalMaximum.value?.toUiNumber() ?: "indisponible"} ${result.globalMaximum.x?.let { "en x=${it.toUiNumber()}" }.orEmpty()}", Modifier.padding(8.dp))
        }
        ExpandableSection("Tableau de variations") { MathStudyTable("f′(x)", tables.variation, "Classements issus de l’étude numérique.", "analysis-variation-table-real") }
        ExpandableSection("Convexité et concavité") { MathStudyTable("f″(x)", tables.curvature, "Inflexion* : détectée numériquement à partir d’indices échantillonnés.", "analysis-curvature-table-real") }
        ExpandableSection("Points d’inflexion") { if (result.inflections.isEmpty()) Text("Aucun point d’inflexion détecté.", Modifier.padding(10.dp)) else result.inflections.forEach { Text("x=${it.x.toUiNumber()} · ${it.kind.userLabel()} · ${it.confidence.userLabel()}", Modifier.padding(8.dp)) } }
        ExpandableSection("Domaine et singularités") {
            Text("Composantes observées :", Modifier.padding(8.dp), fontWeight = FontWeight.SemiBold)
            result.domainComponentsObserved.forEach { Text("[${it.minimum.toUiNumber()} ; ${it.maximum.toUiNumber()}]", Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) }
            result.domainBoundaries.forEach { Text("x=${it.x.toUiNumber()} · ${it.kind.userLabel()} · ${it.diagnostic}", Modifier.padding(8.dp)) }
            result.uncertainDomainZones.forEach { Text("Domaine incertain sur [${it.interval.minimum.toUiNumber()} ; ${it.interval.maximum.toUiNumber()}]", Modifier.padding(8.dp)) }
        }
        ExpandableSection("Diagnostics numériques") {
            Text("${result.statistics.totalWorkUnits}/${result.statistics.budget} unités · ${result.statistics.directEvaluations} évaluations directes", Modifier.padding(8.dp))
            result.diagnostics.forEach { Text(it, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), style = MaterialTheme.typography.bodySmall) }
            result.unresolvedAnalysisZones.forEach { Text("Zone indéterminée [${it.interval.minimum.toUiNumber()} ; ${it.interval.maximum.toUiNumber()}] · ${it.reason}", Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall) }
            result.derivativeZeroRegions.forEach { Text("Plateau de f${if (it.order == com.example.calcstudiopro.domain.functions.analysis.DifferentiatedOrder.FIRST) "′" else "″"} observé sur [${it.interval.minimum.toUiNumber()} ; ${it.interval.maximum.toUiNumber()}] · ${it.confidence.userLabel()}", Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

private fun Int.subscript(): String = toString().map { "₀₁₂₃₄₅₆₇₈₉"[it.digitToInt()] }.joinToString("")

@Composable
private fun DerivativePayload(result: com.example.calcstudiopro.domain.functions.DifferentiatedExpressionEvaluation, x: Double, onOpenGraph: (() -> Unit)?) {
    val values = listOf(
        FunctionAnalysisDisplayedValue("f(${x.toUiNumber()})", (result.value as? com.example.calcstudiopro.domain.functions.ExpressionEvaluation.Success)?.value?.toUiNumber(), result.value.toUiStatus(), (result.value as? com.example.calcstudiopro.domain.functions.ExpressionEvaluation.Failure)?.error?.let { it.userLabel() }),
        FunctionAnalysisDisplayedValue("f′(${x.toUiNumber()})", (result.firstDerivative as? DerivativeEvaluation.Value)?.value?.toUiNumber(), result.firstDerivative.toUiStatus(), (result.firstDerivative as? DerivativeEvaluation.Failure)?.reason?.userLabel()),
        FunctionAnalysisDisplayedValue("f″(${x.toUiNumber()})", (result.secondDerivative as? DerivativeEvaluation.Value)?.value?.toUiNumber(), result.secondDerivative.toUiStatus(), (result.secondDerivative as? DerivativeEvaluation.Failure)?.reason?.userLabel())
    )
    SectionCard {
        Text("Résultats en x = ${x.toUiNumber()}", fontWeight = FontWeight.SemiBold)
        GraphAction(onOpenGraph)
        values.forEach { DerivativeDemoValueRow(it) }
        ExpandableSection("Diagnostics et statuts détaillés") {
            values.filter { it.diagnostic != null }.forEach { Text("${it.label} : ${it.diagnostic}", Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall) }
            result.valueDiagnostic?.let { Text("Valeur : ${it.userLabel()}", Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

private fun com.example.calcstudiopro.domain.functions.ExpressionEvaluation.toUiStatus() = when (this) {
    is com.example.calcstudiopro.domain.functions.ExpressionEvaluation.Success -> FunctionAnalysisValueStatus.VALID
    is com.example.calcstudiopro.domain.functions.ExpressionEvaluation.Failure -> when (error) {
        is com.example.calcstudiopro.domain.functions.MathExpressionError.Domain -> FunctionAnalysisValueStatus.UNDEFINED
        is com.example.calcstudiopro.domain.functions.MathExpressionError.NonFiniteResult -> FunctionAnalysisValueStatus.NON_FINITE
        else -> FunctionAnalysisValueStatus.UNSUPPORTED
    }
}

private fun com.example.calcstudiopro.domain.functions.MathExpressionError.userLabel(): String = when (this) {
    is com.example.calcstudiopro.domain.functions.MathExpressionError.Domain -> "La fonction n’est pas définie au point étudié. $detail"
    is com.example.calcstudiopro.domain.functions.MathExpressionError.NonFiniteResult -> "La valeur n’est pas représentable par un nombre fini."
    is com.example.calcstudiopro.domain.functions.MathExpressionError.Syntax -> "L’expression validée n’a pas pu être évaluée."
    is com.example.calcstudiopro.domain.functions.MathExpressionError.MissingParenthesis -> "L’expression validée n’a pas pu être évaluée."
    is com.example.calcstudiopro.domain.functions.MathExpressionError.UnknownFunction -> "Une fonction de l’expression n’est pas prise en charge."
    is com.example.calcstudiopro.domain.functions.MathExpressionError.ArgumentCount -> "Le nombre d’arguments de l’expression n’est pas valide."
    is com.example.calcstudiopro.domain.functions.MathExpressionError.InvalidVariable -> "Une variable de l’expression n’est pas disponible."
}

private fun DerivativeEvaluation.toUiStatus() = when (this) {
    is DerivativeEvaluation.Value -> FunctionAnalysisValueStatus.VALID
    is DerivativeEvaluation.Failure -> when (reason) {
        is com.example.calcstudiopro.domain.functions.DerivativeFailure.FunctionOutOfDomain,
        is com.example.calcstudiopro.domain.functions.DerivativeFailure.NotDefined -> FunctionAnalysisValueStatus.UNDEFINED
        is com.example.calcstudiopro.domain.functions.DerivativeFailure.Indeterminate -> FunctionAnalysisValueStatus.INDETERMINATE
        is com.example.calcstudiopro.domain.functions.DerivativeFailure.Unsupported -> FunctionAnalysisValueStatus.UNSUPPORTED
        is com.example.calcstudiopro.domain.functions.DerivativeFailure.NumericallyUnstable -> FunctionAnalysisValueStatus.UNSTABLE
        is com.example.calcstudiopro.domain.functions.DerivativeFailure.NonFinite -> FunctionAnalysisValueStatus.NON_FINITE
    }
}

private fun com.example.calcstudiopro.domain.functions.DerivativeFailure.userLabel(): String = when (this) {
    is com.example.calcstudiopro.domain.functions.DerivativeFailure.FunctionOutOfDomain -> "La fonction n’est pas définie au point étudié."
    is com.example.calcstudiopro.domain.functions.DerivativeFailure.NotDefined -> "La dérivée n’est pas définie au point étudié."
    is com.example.calcstudiopro.domain.functions.DerivativeFailure.Indeterminate -> "Le moteur ne peut pas conclure pour cette dérivée."
    is com.example.calcstudiopro.domain.functions.DerivativeFailure.Unsupported -> "Cette opération n’est pas prise en charge pour la dérivation."
    is com.example.calcstudiopro.domain.functions.DerivativeFailure.NumericallyUnstable -> "Le calcul est numériquement instable à ce point."
    is com.example.calcstudiopro.domain.functions.DerivativeFailure.NonFinite -> "La dérivée ne donne pas de valeur finie."
}

@Composable
private fun TangentPayload(result: com.example.calcstudiopro.domain.functions.analysis.TangentNormalResult, onOpenGraph: (() -> Unit)?) {
    SectionCard {
        Text("Tangente et normale", fontWeight = FontWeight.SemiBold)
        result.contactPoint?.let { ResultLine("Point de contact", "(${it.x.toUiNumber()} ; ${it.y.toUiNumber()})") }
        ResultLine("Dérivée", result.derivativeStatus.userLabel())
        LineResult("Tangente", result.tangent.equation, result.tangent.slope, result.tangent.availability.userLabel(), result.tangent.slopeIntercept)
        LineResult("Normale", result.normal.equation, result.normal.slope, result.normal.availability.userLabel(), result.normal.slopeIntercept)
        result.warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        GraphAction(onOpenGraph)
    }
}

@Composable
private fun GraphAction(onOpenGraph: (() -> Unit)?) {
    OutlinedButton(onClick = { onOpenGraph?.invoke() }, enabled = onOpenGraph != null, modifier = Modifier.fillMaxWidth().testTag("analysis-view-on-graph")) {
        Icon(Icons.Default.ShowChart, null); Spacer(Modifier.width(8.dp)); Text("Voir sur le graphique")
    }
}

@Composable
private fun LineResult(label: String, equation: com.example.calcstudiopro.domain.functions.analysis.LineEquation?, slope: Double?, status: String,
                       slopeIntercept: com.example.calcstudiopro.domain.functions.analysis.LineEquation.SlopeIntercept? = null) {
    val display = if (slopeIntercept != null) {
        "y = ${slopeIntercept.slope.toUiNumber()}x ${if (slopeIntercept.intercept < 0) "−" else "+"} ${kotlin.math.abs(slopeIntercept.intercept).toUiNumber()}"
    } else when (equation) {
        is com.example.calcstudiopro.domain.functions.analysis.LineEquation.Horizontal -> "y = ${equation.y.toUiNumber()}"
        is com.example.calcstudiopro.domain.functions.analysis.LineEquation.Vertical -> "x = ${equation.x.toUiNumber()}"
        is com.example.calcstudiopro.domain.functions.analysis.LineEquation.SlopeIntercept -> "y = ${equation.slope.toUiNumber()}x ${if (equation.intercept < 0) "−" else "+"} ${kotlin.math.abs(equation.intercept).toUiNumber()}"
        is com.example.calcstudiopro.domain.functions.analysis.LineEquation.PointDirection -> "(${equation.point.x.toUiNumber()} ; ${equation.point.y.toUiNumber()}) + t(${equation.dx.toUiNumber()} ; ${equation.dy.toUiNumber()})"
        null -> status
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        ResultLine(label, display, if (equation == null) status else null)
        if (slope != null) Text("Pente : ${slope.toUiNumber()}", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodySmall)
    }
}

private fun com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.VALID -> "valide"
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.FUNCTION_OUT_OF_DOMAIN -> "fonction non définie"
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.FUNCTION_NON_FINITE,
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.NON_FINITE -> "valeur non finie"
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.NOT_DEFINED -> "non définie"
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.INDETERMINATE,
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.UNAVAILABLE -> "indéterminée"
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.UNSUPPORTED -> "non prise en charge"
    com.example.calcstudiopro.domain.functions.analysis.TangentDerivativeStatus.NUMERICALLY_UNSTABLE -> "numériquement instable"
}

private fun com.example.calcstudiopro.domain.functions.analysis.LineAvailability.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.LineAvailability.AVAILABLE -> "disponible"
    com.example.calcstudiopro.domain.functions.analysis.LineAvailability.NOT_DEFINED -> "non définie"
    com.example.calcstudiopro.domain.functions.analysis.LineAvailability.INDETERMINATE -> "indéterminée"
    com.example.calcstudiopro.domain.functions.analysis.LineAvailability.UNSUPPORTED -> "non prise en charge"
    com.example.calcstudiopro.domain.functions.analysis.LineAvailability.NUMERICALLY_UNSTABLE -> "numériquement instable"
    com.example.calcstudiopro.domain.functions.analysis.LineAvailability.NON_FINITE -> "non finie"
}

private fun com.example.calcstudiopro.domain.functions.analysis.StudyStopReason.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.StudyStopReason.COMPLETED_NUMERICALLY -> "terminée numériquement"
    com.example.calcstudiopro.domain.functions.analysis.StudyStopReason.PARTIAL -> "partielle"
    com.example.calcstudiopro.domain.functions.analysis.StudyStopReason.BUDGET_EXHAUSTED -> "budget atteint"
    com.example.calcstudiopro.domain.functions.analysis.StudyStopReason.CANCELLED -> "annulée"
}

private fun com.example.calcstudiopro.domain.functions.analysis.SearchStopReason.searchLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.SearchStopReason.COMPLETED_NUMERICALLY -> "terminée numériquement"
    com.example.calcstudiopro.domain.functions.analysis.SearchStopReason.BUDGET_EXHAUSTED -> "budget atteint"
    com.example.calcstudiopro.domain.functions.analysis.SearchStopReason.ITERATION_LIMIT_REACHED -> "limite d’itérations atteinte"
    com.example.calcstudiopro.domain.functions.analysis.SearchStopReason.CANCELLED -> "annulée"
    com.example.calcstudiopro.domain.functions.analysis.SearchStopReason.RESULT_LIMIT_REACHED -> "limite de résultats atteinte"
    com.example.calcstudiopro.domain.functions.analysis.SearchStopReason.DOMAIN_UNEXPLOITABLE -> "domaine inexploitable"
}

private fun com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MINIMUM -> "Minimum local"
    com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MAXIMUM -> "Maximum local"
    com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.STATIONARY_NO_EXTREMUM -> "Stationnaire sans extremum"
    com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.NON_DIFFERENTIABLE_CANDIDATE -> "Candidat non dérivable"
    com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.DOMAIN_BOUNDARY -> "Frontière du domaine"
    com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.INTERVAL_ENDPOINT -> "Borne d’étude"
    com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.INDETERMINATE -> "Candidat incertain"
}

private fun com.example.calcstudiopro.domain.functions.analysis.ExtremaPosition.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.ExtremaPosition.INTERIOR -> "intérieur"
    com.example.calcstudiopro.domain.functions.analysis.ExtremaPosition.INTERVAL_BOUNDARY -> "borne de recherche"
    com.example.calcstudiopro.domain.functions.analysis.ExtremaPosition.DOMAIN_BOUNDARY -> "frontière du domaine"
}

private fun com.example.calcstudiopro.domain.functions.analysis.DomainBoundaryKind.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.DomainBoundaryKind.INCLUDED -> "frontière incluse"
    com.example.calcstudiopro.domain.functions.analysis.DomainBoundaryKind.EXCLUDED -> "frontière exclue"
    com.example.calcstudiopro.domain.functions.analysis.DomainBoundaryKind.DISCONTINUITY -> "discontinuité"
    com.example.calcstudiopro.domain.functions.analysis.DomainBoundaryKind.UNCERTAIN -> "frontière incertaine"
}

private fun com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind.ESTABLISHED_GLOBAL -> "global établi sur l’intervalle"
    com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind.BEST_OBSERVED -> "meilleure valeur observée"
    com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind.INDETERMINATE -> "conclusion indéterminée"
}

private fun com.example.calcstudiopro.domain.functions.analysis.InflectionKind.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.InflectionKind.HORIZONTAL_TANGENT -> "inflexion à tangente horizontale"
    com.example.calcstudiopro.domain.functions.analysis.InflectionKind.NON_HORIZONTAL_TANGENT -> "inflexion"
    com.example.calcstudiopro.domain.functions.analysis.InflectionKind.FIRST_DERIVATIVE_UNDEFINED -> "inflexion avec dérivée première non définie"
    com.example.calcstudiopro.domain.functions.analysis.InflectionKind.INDETERMINATE -> "inflexion indéterminée"
}

private fun com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.SAMPLED_EVIDENCE -> "indice numérique"
    com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.INDETERMINATE -> "incertain"
    com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.STRUCTURALLY_ESTABLISHED -> "établi"
}

private fun com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.userLabel() = when (this) {
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.FINITE -> "finie"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.OUT_OF_DOMAIN -> "hors domaine"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.NON_FINITE -> "non finie"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.EVALUATION_ERROR -> "erreur d’évaluation"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.DERIVATIVE_NOT_DEFINED -> "dérivée non définie"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.DERIVATIVE_INDETERMINATE -> "dérivée indéterminée"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.DERIVATIVE_UNSUPPORTED -> "dérivée non prise en charge"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.DERIVATIVE_NUMERICALLY_UNSTABLE -> "dérivée instable"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.DERIVATIVE_NON_FINITE -> "dérivée non finie"
    com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.UNAVAILABLE -> "indisponible"
}

@Composable
private fun FamilyButton(family: FunctionAnalysisFamily, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val icon = when (family) {
        FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> Icons.Default.Search
        FunctionAnalysisFamily.FUNCTION_STUDY -> Icons.Default.ShowChart
        FunctionAnalysisFamily.DERIVATIVES -> null
        FunctionAnalysisFamily.TANGENT_NORMAL -> Icons.Default.Straighten
    }
    val content: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (family == FunctionAnalysisFamily.DERIVATIVES) {
                Text("f′", fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 18.sp)
            } else Icon(icon!!, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(family.label, textAlign = TextAlign.Center, lineHeight = 16.sp, style = MaterialTheme.typography.labelMedium)
        }
    }
    if (selected) Button(onClick = {}, modifier = modifier.heightIn(min = 48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp)) { content() }
    else OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp)) { content() }
}

@Composable
private fun SearchForm(
    available: List<FunctionSlot>, first: String, second: String, intersections: Boolean,
    minimum: String, maximum: String, minError: String?, maxError: String?, level: RootSearchLevel,
    onSelectFirst: (String) -> Unit, onSelectSecond: (String) -> Unit, onMode: (Boolean) -> Unit,
    onMinimum: (String) -> Unit, onMaximum: (String) -> Unit, onLevel: (RootSearchLevel) -> Unit,
    onSearch: () -> Unit, validationMessage: String?, ready: Boolean
) {
    SectionCard {
        Text("Recherche sur un intervalle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceButton("Racines", !intersections, Modifier.weight(1f), "analysis-mode-roots") { onMode(false) }
            ChoiceButton("Intersections", intersections, Modifier.weight(1f), "analysis-mode-intersections") { onMode(true) }
        }
        FunctionSelector("Fonction", available, first, Modifier.fillMaxWidth(), onSelectFirst,
            excluded = if (intersections) second else null)
        if (intersections) FunctionSelector("Deuxième fonction", available, second, Modifier.fillMaxWidth(), onSelectSecond, excluded = first)
        IntervalFields(minimum, maximum, minError, maxError, onMinimum, onMaximum)
        SearchLevelSelector(level, onLevel)
        validationMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("analysis-selection-error"))
        }
        ActionButton("Rechercher", ready, "analysis-search", onSearch, Icons.Default.Search)
    }
}

@Composable
private fun FunctionStudyForm(
    available: List<FunctionSlot>, selected: String, minimum: String, maximum: String,
    minError: String?, maxError: String?, level: RootSearchLevel,
    onSelect: (String) -> Unit, onMinimum: (String) -> Unit, onMaximum: (String) -> Unit,
    onLevel: (RootSearchLevel) -> Unit, onAnalyze: () -> Unit, ready: Boolean
) {
    SectionCard {
        Text("Étude sur un intervalle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        FunctionSelector("Fonction", available, selected, Modifier.fillMaxWidth(), onSelect)
        IntervalFields(minimum, maximum, minError, maxError, onMinimum, onMaximum)
        SearchLevelSelector(level, onLevel)
        ActionButton("Analyser", ready, "analysis-study", onAnalyze, Icons.Default.ShowChart)
    }
}

@Composable
private fun PointForm(
    available: List<FunctionSlot>, selected: String, point: String, pointError: String?, ready: Boolean,
    tangent: Boolean, onSelect: (String) -> Unit, onPoint: (String) -> Unit
) {
    SectionCard {
        Text(if (tangent) "Point de contact" else "Dérivées ponctuelles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        FunctionSelector("Fonction", available, selected, Modifier.fillMaxWidth(), onSelect)
        OutlinedTextField(
            value = point, onValueChange = onPoint, label = { Text(if (tangent) "Abscisse du point de contact" else "Abscisse x") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true,
            isError = pointError != null, supportingText = pointError?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth().testTag("analysis-point")
        )
        if (pointError == null && FunctionAnalysisFormValidation.point(point) != null && ready) {
            Text("Actualisation automatique", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
        if (available.isEmpty()) Text("Aucune fonction validée et compilable.", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun IntervalFields(
    minimum: String, maximum: String, minError: String?, maxError: String?,
    onMinimum: (String) -> Unit, onMaximum: (String) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(minimum, onMinimum, label = { Text("X min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true, isError = minError != null, supportingText = minError?.let { { Text(it) } },
            modifier = Modifier.weight(1f).testTag("analysis-x-min"))
        OutlinedTextField(maximum, onMaximum, label = { Text("X max") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true, isError = maxError != null, supportingText = maxError?.let { { Text(it) } },
            modifier = Modifier.weight(1f).testTag("analysis-x-max"))
    }
}

@Composable
private fun FunctionSelector(
    label: String, options: List<FunctionSlot>, selectedCode: String, modifier: Modifier,
    onSelect: (String) -> Unit, excluded: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = options.firstOrNull { it.id.code == selectedCode }
    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true }, enabled = options.any { it.id.code != excluded },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("analysis-function-${if (label == "Deuxième fonction") "second" else "first"}"),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (selected != null) {
                Box(Modifier.size(10.dp).background(Color(selected.color.argb.toInt()), CircleShape))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text(selected.id.analysisLabel(), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    Text(formatAnalysisExpression(selected.validatedExpression.orEmpty()), style = MaterialTheme.typography.bodySmall,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            } else Text(if (options.isEmpty()) "Aucune fonction disponible" else label, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
            Text("⌄", fontSize = 18.sp)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 360.dp)) {
            options.filter { it.id.code != excluded }.forEach { slot ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(11.dp).background(Color(slot.color.argb.toInt()), CircleShape))
                            Column {
                                Text(slot.id.analysisLabel(), fontWeight = FontWeight.SemiBold)
                                Text(formatAnalysisExpression(slot.validatedExpression.orEmpty()), style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    },
                    onClick = { onSelect(slot.id.code); expanded = false },
                    modifier = Modifier.testTag("analysis-option-${slot.id.code}")
                )
            }
        }
    }
}

@Composable
private fun SearchLevelSelector(level: RootSearchLevel, onSelect: (RootSearchLevel) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("analysis-level")) {
            Text("Niveau de recherche : ${level.frenchLabel()}", modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
            Text("⌄")
        }
        DropdownMenu(expanded, { expanded = false }) {
            RootSearchLevel.entries.forEach { option ->
                DropdownMenuItem(text = { Text(option.frenchLabel()) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

@Composable
private fun ChoiceButton(label: String, selected: Boolean, modifier: Modifier = Modifier, tag: String, onClick: () -> Unit) {
    if (selected) Button(onClick = {}, modifier = modifier.heightIn(min = 48.dp).testTag(tag), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
        Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
    } else OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp).testTag(tag), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
        Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ActionButton(label: String, enabled: Boolean, tag: String, onClick: () -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp)); Text(label)
    }
}

@Composable
private fun DemoControls(family: FunctionAnalysisFamily, selected: Int, onSelect: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Aperçus de présentation — debug uniquement", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onSelect(if (selected == 0) -1 else 0) }, modifier = Modifier.weight(1f).testTag("analysis-demo-example")) {
                    Text(if (selected == 0) "Masquer l’exemple" else "Exemple visuel", maxLines = 1)
                }
                if (family == FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS || family == FunctionAnalysisFamily.FUNCTION_STUDY) {
                    OutlinedButton(onClick = { onSelect(if (selected == 1) -1 else 1) }, modifier = Modifier.weight(1f).testTag("analysis-demo-partial")) {
                        Text("Exemple partiel", maxLines = 1)
                    }
                }
            }
            if (family == FunctionAnalysisFamily.FUNCTION_STUDY) {
                OutlinedButton(onClick = { onSelect(if (selected == 2) -1 else 2) }, modifier = Modifier.fillMaxWidth().testTag("analysis-demo-domain")) {
                    Text("Exemple avec rupture du domaine")
                }
            }
        }
    }
}

@Composable
private fun DemoLabel() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Spacer(Modifier.width(8.dp))
            Text("Données de démonstration — aucun moteur n’a calculé ces valeurs.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

@Composable
private fun SearchDemoResult(mode: Int, intersections: Boolean) {
    val title = if (intersections) "Intersections — exemples de x² et 2" else "Racines — exemples de x² − 4"
    val values = if (mode == 0) {
        if (intersections) listOf(-sqrt(2.0), sqrt(2.0)) else listOf(-2.0, 2.0)
    } else (0 until 320).map { it / 10.0 - 16.0 }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionCard {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(if (mode == 0) "2 solutions validées numériquement" else "Recherche partielle · 320 exemples illustratifs",
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            if (mode == 1) Text("Aucune exhaustivité n’est revendiquée. Certaines zones restent à examiner.", style = MaterialTheme.typography.bodySmall)
            if (mode == 0) {
                values.forEach { value -> SearchResultRow(value, intersections, partial = false) }
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(values, key = { it.toBits() }) { value -> SearchResultRow(value, intersections, partial = true) }
                }
            }
        }
        ExpandableSection("Candidats incertains et zones non résolues") {
            Text("Exemple de candidat à x ≈ 0,00 · incertain", modifier = Modifier.padding(12.dp))
            Text("Diagnostic illustratif : le résidu seul ne suffit pas à confirmer une solution.", modifier = Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall)
        }
        ExpandableSection("Diagnostics numériques") { Text("Exemple de diagnostic détaillé.", Modifier.padding(12.dp)) }
    }
}

@Composable
private fun SearchResultRow(value: Double, intersections: Boolean, partial: Boolean) {
    if (intersections && !partial) {
        val pointId = if (value < 0.0) "P₁" else "P₂"
        val coordinate = FunctionAnalysisIntersectionPoint(value, 2.0, "Validée numériquement")
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).testTag("analysis-intersection-${if (value < 0.0) "p1" else "p2"}")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✓", color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(26.dp), fontWeight = FontWeight.Bold)
                Text("$pointId ≈ (${coordinate.x.toUiNumber(8)} ; ${coordinate.y?.toUiNumber(8) ?: coordinate.ordinateStatus ?: "ordonnée indisponible"})", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            }
            Text(coordinate.status, Modifier.padding(start = 26.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (partial) "•" else "✓", color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(26.dp))
            Text("x = ${value.toUiNumber()}", modifier = Modifier.weight(1f))
            if (!partial) Text("Validée numériquement", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
}

@Composable
private fun FunctionStudyDemoResult(mode: Int) {
    if (mode == 2) {
        DomainStudyDemoResult()
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionCard {
            Text("Synthèse · x³ − 3x", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Maximum local en (−1 ; 2) · minimum local en (1 ; −2)")
            Text("Meilleures valeurs observées : f(−5)=−110 et f(5)=110. Elles ne sont pas présentées comme des extrema globaux établis.", style = MaterialTheme.typography.bodySmall)
            Text("Classification fondée sur des observations numériques", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ExpandableSection("Extrema locaux") {
            ResultLine("Maximum local intérieur", "(−1 ; 2)")
            ResultLine("Minimum local intérieur", "(1 ; −2)")
            ResultLine("Stationnaire sans extremum", "aucun dans cet exemple")
        }
        ExpandableSection("Extrema globaux et meilleures valeurs observées") {
            ResultLine("Meilleure valeur minimale observée", "−110 en x=−5")
            ResultLine("Meilleure valeur maximale observée", "110 en x=5")
            Text("Aucune conclusion globale établie pour cette fonction.", Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
        }
        ExpandableSection("Tableau de variations") { VariationTableDemo() }
        ExpandableSection("Convexité et concavité") { CurvatureTableDemo() }
        ExpandableSection("Points d’inflexion") { ResultLine("Point d’inflexion horizontal", "(0 ; 0)") }
        ExpandableSection("Domaine et singularités") { Text("Domaine observé continu sur [−5 ; 5].", Modifier.padding(12.dp)) }
        ExpandableSection(if (mode == 1) "Diagnostics · résultat partiel" else "Diagnostics numériques") {
            Text(if (mode == 1) "Budget illustratif atteint; les résultats montrés ne sont pas exhaustifs." else "Étude de démonstration; aucune évaluation moteur n’a été réalisée.", Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun DomainStudyDemoResult() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionCard {
            Text("Synthèse · 1/x sur [−2 ; 2]", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Domaine observé : [−2 ; 0[ et ]0 ; 2]. Le point x=0 est exclu.")
            Text("Les deux branches sont présentées séparément; aucune valeur ni flèche ne traverse la singularité.", style = MaterialTheme.typography.bodySmall)
        }
        ExpandableSection("Domaine et singularités") {
            ResultLine("Branche gauche", "[−2 ; 0[")
            ResultLine("x = 0", "Exclu · singularité")
            ResultLine("Branche droite", "]0 ; 2]")
        }
        ExpandableSection("Variations par branche") {
            MathStudyTable(
                "f′(x)",
                listOf(
                    point("−2", derivative = "−", value = "−0,5"),
                    interval(derivative = "−", variation = "↘", kind = FunctionAnalysisIntervalClassification.DECREASING),
                    FunctionAnalysisMathColumn(FunctionAnalysisMathColumnKind.DOMAIN_BREAK, xLabel = "0 exclu", pointClassification = FunctionAnalysisPointClassification.DOMAIN_BREAK, accessibleStatus = "Rupture du domaine; valeur non définie"),
                    interval(derivative = "−", variation = "↘", kind = FunctionAnalysisIntervalClassification.DECREASING),
                    point("2", derivative = "−", value = "0,5")
                ),
                "Deux branches séparées; aucune flèche ni valeur ne traverse x=0."
            )
        }
        ExpandableSection("Convexité par branche") {
            MathStudyTable(
                "f″(x)",
                listOf(
                    point("−2", derivative = "−", value = "Concave"),
                    interval(derivative = "−", curvature = "Concave", kind = FunctionAnalysisIntervalClassification.CONCAVE),
                    FunctionAnalysisMathColumn(FunctionAnalysisMathColumnKind.DOMAIN_BREAK, xLabel = "0 exclu", pointClassification = FunctionAnalysisPointClassification.DOMAIN_BREAK, accessibleStatus = "Rupture du domaine; valeur non définie"),
                    interval(derivative = "+", curvature = "Convexe", kind = FunctionAnalysisIntervalClassification.CONVEX),
                    point("2", derivative = "+", value = "Convexe")
                ),
                "Les branches restent séparées par la singularité."
            )
        }
        ExpandableSection("Diagnostics numériques") { Text("Exemple uniquement; domaines illustrés, pas évalués par le moteur.", Modifier.padding(12.dp)) }
    }
}

@Composable
private fun VariationTableDemo() {
    MathStudyTable(
        derivativeLabel = "f′(x)",
        columns = listOf(
            point("−5", value = "−110"),
            interval(derivative = "+", variation = "↗", kind = FunctionAnalysisIntervalClassification.INCREASING),
            point("−1", derivative = "0", value = "2", pointClass = FunctionAnalysisPointClassification.ZERO),
            interval(derivative = "−", variation = "↘", kind = FunctionAnalysisIntervalClassification.DECREASING),
            point("1", derivative = "0", value = "−2", pointClass = FunctionAnalysisPointClassification.ZERO),
            interval(derivative = "+", variation = "↗", kind = FunctionAnalysisIntervalClassification.INCREASING),
            point("5", value = "110")
        ),
        note = "Sens de variation issus d'une classification numérique.",
        testTag = "analysis-variation-table"
    )
}

@Composable
private fun CurvatureTableDemo() {
    MathStudyTable(
        derivativeLabel = "f″(x)",
        columns = listOf(
            point("−5"),
            interval(derivative = "−", curvature = "Concave", kind = FunctionAnalysisIntervalClassification.CONCAVE),
            point("0", derivative = "0", value = "I", pointClass = FunctionAnalysisPointClassification.INFLECTION, status = "Point d'inflexion détecté numériquement"),
            interval(derivative = "+", curvature = "Convexe", kind = FunctionAnalysisIntervalClassification.CONVEX),
            point("5")
        ),
        note = "Inflexion vérifiée par changement de courbure observé; classifications numériques.",
        testTag = "analysis-curvature-table"
    )
}

@Composable
private fun MathStudyTable(derivativeLabel: String, columns: List<FunctionAnalysisMathColumn>, note: String, testTag: String? = null) {
    val scroll = rememberScrollState()
    val labelWidth = 38.dp
    val columnWidths = columns.map { column ->
        when (column.kind) {
            FunctionAnalysisMathColumnKind.POINT -> {
                val textLength = listOf(column.xLabel, column.derivative, column.functionValue).maxOfOrNull(String::length) ?: 0
                maxOf(50.dp, (textLength * 7 + 16).dp).coerceAtMost(128.dp)
            }
            FunctionAnalysisMathColumnKind.INTERVAL -> {
                val textLength = listOf(column.derivative, column.variation, column.curvature).maxOfOrNull(String::length) ?: 0
                maxOf(32.dp, (textLength * 6 + 12).dp).coerceAtMost(112.dp)
            }
            FunctionAnalysisMathColumnKind.DOMAIN_BREAK -> 56.dp
        }
    }
    val rows = listOf("x", derivativeLabel, if (derivativeLabel == "f″(x)") "Courbure" else "f(x)")
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp).then(if (testTag == null) Modifier else Modifier.testTag(testTag))) {
        Column(Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rowIndex, rowLabel ->
                Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(labelWidth).heightIn(min = 42.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(rowLabel, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(Modifier.weight(1f).horizontalScroll(scroll)) {
                        columns.forEachIndexed { index, column ->
                            val text = when (column.kind) {
                                FunctionAnalysisMathColumnKind.POINT -> when (rowIndex) {
                                    0 -> column.xLabel
                                    1 -> if (derivativeLabel == "f″(x)") column.secondDerivative.ifBlank { column.derivative } else column.derivative
                                    else -> if (derivativeLabel == "f″(x)") column.curvature else column.functionValue
                                }
                                FunctionAnalysisMathColumnKind.INTERVAL -> when (rowIndex) {
                                    0 -> ""
                                    1 -> if (derivativeLabel == "f″(x)") column.secondDerivative.ifBlank { column.derivative } else column.derivative
                                    else -> if (derivativeLabel == "f″(x)") column.curvature else column.variation
                                }
                                FunctionAnalysisMathColumnKind.DOMAIN_BREAK -> when (rowIndex) {
                                    0 -> column.xLabel
                                    1 -> "∅"
                                    else -> "‖"
                                }
                            }
                            val isArrow = rowIndex == 2 && column.kind == FunctionAnalysisMathColumnKind.INTERVAL && derivativeLabel == "f′(x)"
                            val bg = if (rowIndex == 0) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                            Box(
                                Modifier.width(columnWidths[index]).heightIn(min = 42.dp)
                                    .background(bg)
                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                    .semantics(mergeDescendants = true) { }
                                    .then(when {
                                        testTag == null -> Modifier
                                        derivativeLabel == "f″(x)" && rowIndex == 2 && column.kind == FunctionAnalysisMathColumnKind.INTERVAL -> Modifier.testTag("analysis-curvature-interval-label")
                                        derivativeLabel == "f″(x)" && rowIndex == 2 && column.pointClassification == FunctionAnalysisPointClassification.INFLECTION -> Modifier.testTag("analysis-curvature-inflection")
                                        else -> Modifier.testTag("$testTag-cell-$rowIndex-$index")
                                    })
                                    .then(when {
                                        column.kind == FunctionAnalysisMathColumnKind.DOMAIN_BREAK -> Modifier.semantics { contentDescription = column.accessibleStatus ?: "Rupture du domaine" }
                                        column.pointClassification == FunctionAnalysisPointClassification.INFLECTION -> Modifier.semantics { contentDescription = column.accessibleStatus ?: "Point d’inflexion détecté" }
                                        else -> Modifier
                                    }),
                                contentAlignment = Alignment.Center
                            ) {
                                if (text.isNotEmpty()) Text(
                                    text,
                                    textAlign = TextAlign.Center,
                                    fontWeight = if (rowIndex == 0 || (rowIndex == 2 && column.kind == FunctionAnalysisMathColumnKind.POINT)) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = if (isArrow) 30.sp else MaterialTheme.typography.bodySmall.fontSize,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = if (isArrow) Modifier.semantics { contentDescription = "${column.accessibleStatus ?: column.variation} sur l'intervalle" } else Modifier
                                )
                            }
                        }
                    }
                }
            }
        }
        Text(note, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun point(x: String, derivative: String = "", value: String = "", pointClass: FunctionAnalysisPointClassification = FunctionAnalysisPointClassification.REGULAR, status: String? = null) =
    FunctionAnalysisMathColumn(FunctionAnalysisMathColumnKind.POINT, xLabel = x, derivative = derivative, functionValue = value, curvature = value, pointClassification = pointClass, accessibleStatus = status)

private fun interval(derivative: String = "", variation: String = "", curvature: String = "", kind: FunctionAnalysisIntervalClassification? = null) =
    FunctionAnalysisMathColumn(FunctionAnalysisMathColumnKind.INTERVAL, derivative = derivative, variation = variation, curvature = curvature, intervalClassification = kind, accessibleStatus = kind?.frenchLabel())

private fun FunctionAnalysisIntervalClassification.frenchLabel(): String = when (this) {
    FunctionAnalysisIntervalClassification.INCREASING -> "Croissante"
    FunctionAnalysisIntervalClassification.DECREASING -> "Décroissante"
    FunctionAnalysisIntervalClassification.CONSTANT -> "Constante"
    FunctionAnalysisIntervalClassification.CONCAVE -> "Concave"
    FunctionAnalysisIntervalClassification.CONVEX -> "Convexe"
    FunctionAnalysisIntervalClassification.AFFINE -> "Affine"
    FunctionAnalysisIntervalClassification.OUT_OF_DOMAIN -> "Hors domaine"
    FunctionAnalysisIntervalClassification.INDETERMINATE -> "Indéterminée"
    FunctionAnalysisIntervalClassification.UNCERTAIN -> "Incertaine"
}

@Composable
private fun DerivativeDemoResult() {
    val displayedValues = listOf(
        FunctionAnalysisDisplayedValue("f(2)", "4", FunctionAnalysisValueStatus.VALID),
        FunctionAnalysisDisplayedValue("f′(2)", "4", FunctionAnalysisValueStatus.VALID),
        FunctionAnalysisDisplayedValue("f″(2)", "2", FunctionAnalysisValueStatus.VALID)
    )
    SectionCard {
        Text("x² en x = 2", fontWeight = FontWeight.SemiBold)
        displayedValues.forEach { DerivativeDemoValueRow(it) }
        if (displayedValues.all { it.status == FunctionAnalysisValueStatus.VALID }) {
            Text("✓ Les trois valeurs sont disponibles", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        ExpandableSection("Diagnostics et statuts détaillés") {
            Text("Chaque composante f, f′ et f″ conserve son statut propre. Les diagnostics détaillés restent indépendants de la valeur affichée. Aucune évaluation n'a été exécutée.", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DerivativeDemoValueRow(result: FunctionAnalysisDisplayedValue) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("analysis-derivative-row-${result.label.replace(Regex("[^A-Za-z0-9]"), "")}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(result.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
        if (result.status == FunctionAnalysisValueStatus.VALID && result.formattedValue != null) {
            Text(result.formattedValue, textAlign = TextAlign.End, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        } else {
            Text(
                result.status.displayLabel(),
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { contentDescription = "${result.label} : ${result.status.displayLabel()}" }
            )
        }
    }
    result.diagnostic?.let { Text(it, Modifier.padding(start = 14.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

private fun FunctionAnalysisValueStatus.displayLabel(): String = when (this) {
    FunctionAnalysisValueStatus.VALID -> "Valide"
    FunctionAnalysisValueStatus.UNDEFINED -> "Non définie"
    FunctionAnalysisValueStatus.INDETERMINATE -> "Indéterminée"
    FunctionAnalysisValueStatus.NON_FINITE -> "Non finie"
    FunctionAnalysisValueStatus.UNSUPPORTED -> "Non prise en charge"
    FunctionAnalysisValueStatus.UNSTABLE -> "Instable"
}

@Composable
private fun TangentNormalDemoResult(onOpenGraph: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionCard {
            Text("x² au point x = 2", fontWeight = FontWeight.SemiBold)
            ResultLine("Point de contact", "(2 ; 4)")
            DemoLineCard("Tangente", "y = 4x − 4", "Pente : 4")
            DemoLineCard("Normale", "y = −0,25x + 4,5", "Pente : −0,25")
            OutlinedButton(onClick = onOpenGraph, enabled = false, modifier = Modifier.fillMaxWidth().testTag("analysis-demo-open-graph")) {
                Icon(Icons.Default.ShowChart, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("Visualiser sur le graphique · F4.6")
            }
            Text("La superposition réelle sera disponible en F4.6.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ExpandableSection("Statuts et avertissements") { Text("Exemple de statut validé numériquement.", Modifier.padding(12.dp)) }
        ExpandableSection("Autres représentations de droites") {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DemoLineCard("Tangente horizontale", "y = y₀", "Pente nulle; aucune division par la pente")
                DemoLineCard("Droite verticale", "x = x₀", "Abscisse fixe; aucune pente infinie publiée")
                DemoLineCard("Forme point-direction", "(x−x₀, y−y₀) = t(dx, dy)", "Utile lorsque la forme pente-intercept n'est pas stable")
            }
        }
    }
}

@Composable
private fun DemoLineCard(title: String, equation: String, slope: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(equation, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            Text(slope, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ExpandableSection(title: String, content: @Composable () -> Unit) {
    var expanded by remember(title) { mutableStateOf(false) }
    Card {
        Column {
            Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.testTag("analysis-expand-$title"), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).padding(start = 12.dp, top = 10.dp, bottom = 10.dp), fontWeight = FontWeight.Medium)
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (expanded) "Replier $title" else "Déplier $title")
                }
            }
            if (expanded) {
                HorizontalDivider()
                content()
            }
        }
    }
}

@Composable
private fun ResultLine(label: String, value: String, status: String? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        status?.let { Text("• $it  ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
        Text(value, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = { content() })
    }
}

@Composable
private fun InfoCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp)); Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StatusBanner(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Text(message, Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.bodySmall)
    }
}

private fun RootSearchLevel.frenchLabel() = when (this) {
    RootSearchLevel.RAPIDE -> "Rapide"
    RootSearchLevel.STANDARD -> "Standard"
    RootSearchLevel.APPROFONDI -> "Approfondi"
}

private fun Double.toUiNumber(): String {
    if (!isFinite()) return toString()
    val absValue = kotlin.math.abs(this)
    if (absValue != 0.0 && (absValue >= 1e9 || absValue < 1e-6)) return String.format(Locale.FRANCE, "%.5e", this)
    val formatter = NumberFormat.getNumberInstance(Locale.FRANCE).apply { maximumFractionDigits = 8; minimumFractionDigits = 0; isGroupingUsed = false }
    return formatter.format(this).replace('-', '−')
}

private fun Double.toUiNumber(decimals: Int): String = NumberFormat.getNumberInstance(Locale.FRANCE).apply {
    minimumFractionDigits = 0
    maximumFractionDigits = decimals
    isGroupingUsed = false
}.format(this).replace('-', '−')
