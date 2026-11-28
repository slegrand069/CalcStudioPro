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
import com.example.calcstudiopro.BuildConfig
import com.example.calcstudiopro.domain.functions.analysis.CurvatureKind
import com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind
import com.example.calcstudiopro.domain.functions.analysis.InflectionKind
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import com.example.calcstudiopro.domain.functions.analysis.StudyPointKind
import com.example.calcstudiopro.domain.functions.analysis.VariationKind
import com.example.calcstudiopro.functions.FunctionStudyViewModel
import com.example.calcstudiopro.functions.domain.FunctionColor
import com.example.calcstudiopro.functions.domain.FunctionSlot
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.sqrt

@Composable
fun FunctionAnalysisRoute(
    viewModel: FunctionStudyViewModel,
    initialGraphXMinimum: Double? = null,
    initialGraphXMaximum: Double? = null,
    onBack: () -> Unit,
    onOpenGraph: () -> Unit = {}
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FunctionAnalysisScreen(
        study = state.study,
        loadError = state.loadError,
        initialGraphXMinimum = initialGraphXMinimum,
        initialGraphXMaximum = initialGraphXMaximum,
        onBack = onBack,
        onOpenGraph = onOpenGraph
    )
}

@Composable
fun FunctionAnalysisScreen(
    study: FunctionStudy?,
    loadError: String? = null,
    initialGraphXMinimum: Double? = null,
    initialGraphXMaximum: Double? = null,
    onBack: () -> Unit,
    onOpenGraph: () -> Unit = {}
) {
    val studyKey = study?.id.toString()
    val available = study?.slots?.filter { !it.validatedExpression.isNullOrBlank() }.orEmpty()
    var family by rememberSaveable(studyKey) { mutableStateOf(FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS) }
    var selectedCode by rememberSaveable(studyKey) { mutableStateOf(available.firstOrNull()?.id?.code.orEmpty()) }
    var secondCode by rememberSaveable(studyKey) { mutableStateOf(available.firstOrNull { it.id.code != selectedCode }?.id?.code.orEmpty()) }
    val defaultMin = initialGraphXMinimum?.takeIf { it.isFinite() } ?: -5.0
    val defaultMax = initialGraphXMaximum?.takeIf { it.isFinite() && it > defaultMin } ?: 5.0
    var minimumText by rememberSaveable(studyKey, defaultMin) { mutableStateOf(defaultMin.toUiNumber()) }
    var maximumText by rememberSaveable(studyKey, defaultMax) { mutableStateOf(defaultMax.toUiNumber()) }
    var pointText by rememberSaveable(studyKey) { mutableStateOf("2") }
    var levelName by rememberSaveable(studyKey) { mutableStateOf(RootSearchLevel.STANDARD.name) }
    var intersectionMode by rememberSaveable(studyKey) { mutableStateOf(false) }
    var statusText by rememberSaveable(studyKey) { mutableStateOf<String?>(null) }
    var minimumError by rememberSaveable(studyKey) { mutableStateOf<String?>(null) }
    var maximumError by rememberSaveable(studyKey) { mutableStateOf<String?>(null) }
    var pointError by rememberSaveable(studyKey) { mutableStateOf<String?>(null) }
    var showHelp by remember { mutableStateOf(false) }
    var demoMode by rememberSaveable(studyKey) { mutableIntStateOf(-1) }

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
                                        demoMode = -1
                                        statusText = null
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
                                onSelectFirst = { selectedCode = it; demoMode = -1; statusText = null },
                                onSelectSecond = { secondCode = it; demoMode = -1; statusText = null },
                                onMode = { intersectionMode = it; demoMode = -1; statusText = null; minimumError = null; maximumError = null },
                                onMinimum = { minimumText = it; minimumError = null; maximumError = null; demoMode = -1; statusText = null },
                                onMaximum = { maximumText = it; minimumError = null; maximumError = null; demoMode = -1; statusText = null },
                                onLevel = { levelName = it.name; demoMode = -1 },
                                onSearch = {
                                    minimumError = searchValidation.intervalErrors["x-min"]
                                    maximumError = searchValidation.intervalErrors["x-max"]
                                    if (searchValidation.isValid) {
                                        demoMode = -1
                                        statusText = "Formulaire valide. Le calcul réel sera raccordé en F4.5b."
                                    } else statusText = searchValidation.selectionError
                                },
                                validationMessage = searchValidation.selectionError,
                                ready = searchValidation.isValid
                            )
                            FunctionAnalysisFamily.FUNCTION_STUDY -> FunctionStudyForm(
                                available, selectedCode, minimumText, maximumText, minimumError, maximumError, level,
                                onSelect = { selectedCode = it; demoMode = -1; statusText = null },
                                onMinimum = { minimumText = it; minimumError = null; maximumError = null; demoMode = -1; statusText = null },
                                onMaximum = { maximumText = it; minimumError = null; maximumError = null; demoMode = -1; statusText = null },
                                onLevel = { levelName = it.name; demoMode = -1 },
                                onAnalyze = {
                                    val validation = FunctionAnalysisFormValidation.interval(minimumText, maximumText)
                                    minimumError = validation.errors["x-min"]; maximumError = validation.errors["x-max"]
                                    if (validation.value != null && selectedSlot != null) {
                                        demoMode = -1
                                        statusText = "Formulaire valide. Le calcul réel sera raccordé en F4.5b."
                                    }
                                }, ready = selectedSlot != null
                            )
                            FunctionAnalysisFamily.DERIVATIVES -> PointForm(
                                available, selectedCode, pointText, pointError, selectedSlot != null,
                                tangent = false,
                                onSelect = { selectedCode = it; demoMode = -1; statusText = null },
                                onPoint = { pointText = it; pointError = if (FunctionAnalysisFormValidation.point(it) == null) "Saisissez un nombre fini." else null; demoMode = -1 }
                            )
                            FunctionAnalysisFamily.TANGENT_NORMAL -> PointForm(
                                available, selectedCode, pointText, pointError, selectedSlot != null,
                                tangent = true,
                                onSelect = { selectedCode = it; demoMode = -1; statusText = null },
                                onPoint = { pointText = it; pointError = if (FunctionAnalysisFormValidation.point(it) == null) "Saisissez un nombre fini." else null; demoMode = -1 }
                            )
                        }
                    }
                }

                statusText?.let { message -> item { StatusBanner(message) } }
                if (BuildConfig.DEBUG && study != null) {
                    item {
                        DemoControls(
                            family = family, selected = demoMode,
                            onSelect = { demoMode = it; statusText = null }
                        )
                    }
                    if (demoMode >= 0) {
                        item { DemoLabel() }
                        item {
                            when (family) {
                                FunctionAnalysisFamily.ROOTS_AND_INTERSECTIONS -> SearchDemoResult(demoMode, intersectionMode)
                                FunctionAnalysisFamily.FUNCTION_STUDY -> FunctionStudyDemoResult(demoMode)
                                FunctionAnalysisFamily.DERIVATIVES -> DerivativeDemoResult()
                                FunctionAnalysisFamily.TANGENT_NORMAL -> TangentNormalDemoResult(onOpenGraph)
                            }
                        }
                    } else if (statusText == null) {
                        item { InfoCard("Aucun calcul réel n'a été lancé. Utilisez les exemples de démonstration pour valider la présentation.") }
                    }
                } else if (study != null) {
                    item { InfoCard("Aucun résultat pour le moment. Lancez une analyse lorsque le moteur sera disponible.") }
                }
            }
        }
    }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("À propos des analyses") },
            text = { Text("Choisissez une famille, une fonction validée et ses paramètres. Les résultats des exemples sont explicitement signalés comme démonstrations. L'exécution des moteurs et l'historique seront raccordés dans les sous-lots suivants.") },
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
        Text(
            if (tangent) "Mise à jour à chaque abscisse valide · moteur raccordé en F4.5b"
            else "Calcul ponctuel automatique à chaque abscisse valide · moteur raccordé en F4.5b",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
        )
        if (pointError == null && FunctionAnalysisFormValidation.point(point) != null && ready) {
            Text("Abscisse valide · prêt pour l'actualisation automatique", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
        }
        if (available.isEmpty()) Text("Aucune fonction validée et compilable.", color = MaterialTheme.colorScheme.error)
        if (!tangent) Text("Niveau de recherche sans objet pour une analyse ponctuelle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    1 -> column.derivative
                                    else -> if (derivativeLabel == "f″(x)") column.curvature else column.functionValue
                                }
                                FunctionAnalysisMathColumnKind.INTERVAL -> when (rowIndex) {
                                    0 -> ""
                                    1 -> column.derivative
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
                                    .then(if (column.kind == FunctionAnalysisMathColumnKind.DOMAIN_BREAK) Modifier.semantics { contentDescription = column.accessibleStatus ?: "Rupture du domaine" } else Modifier),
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
    return formatter.format(this)
}

private fun Double.toUiNumber(decimals: Int): String = NumberFormat.getNumberInstance(Locale.FRANCE).apply {
    minimumFractionDigits = 0
    maximumFractionDigits = decimals
    isGroupingUsed = false
}.format(this).replace('-', '−')
