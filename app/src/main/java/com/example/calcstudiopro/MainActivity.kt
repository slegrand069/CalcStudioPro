package com.example.calcstudiopro

import android.os.Bundle
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.personal.NumericListDialog
import com.example.calcstudiopro.personal.listPreview
import com.example.calcstudiopro.domain.ScientificValue
import com.example.calcstudiopro.domain.NumericDomain
import com.example.calcstudiopro.domain.ComplexForm
import com.example.calcstudiopro.domain.EuclideanDivision
import com.example.calcstudiopro.domain.EuclideanComponent
import com.example.calcstudiopro.domain.EuclideanResult
import com.example.calcstudiopro.domain.NumberBase
import com.example.calcstudiopro.domain.ProgrammerCalculatorEngine
import com.example.calcstudiopro.domain.ApproximationResult
import com.example.calcstudiopro.domain.ContinuedFractionApproximator
import com.example.calcstudiopro.history.HistoryRoute
import com.example.calcstudiopro.history.HistoryViewModel
import com.example.calcstudiopro.history.data.CalcStudioDatabase
import com.example.calcstudiopro.history.data.RoomHistoryRepository
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import com.example.calcstudiopro.settings.CalculatorNotation
import com.example.calcstudiopro.settings.ContinuedFractionSettings
import com.example.calcstudiopro.settings.DataStoreSettingsRepository
import com.example.calcstudiopro.settings.ResultPresentation
import com.example.calcstudiopro.settings.SettingsRoute
import com.example.calcstudiopro.settings.SettingsViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calcstudiopro.complex.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.calcstudiopro.navigation.availableModes
import com.example.calcstudiopro.converter.ConverterRoute
import com.example.calcstudiopro.converter.ConverterViewModel
import com.example.calcstudiopro.ui.components.ModeSelectorDialog
import com.example.calcstudiopro.navigation.activeModeRoute
import com.example.calcstudiopro.finance.FinanceViewModel
import com.example.calcstudiopro.finance.ui.financeDestinations
import com.example.calcstudiopro.statistics.StatisticsRoute
import com.example.calcstudiopro.statistics.StatisticsViewModel
import com.example.calcstudiopro.statistics.StatisticsDatabase
import com.example.calcstudiopro.geometry.GeometryRoute
import com.example.calcstudiopro.geometry.GeometryViewModel
import com.example.calcstudiopro.arithmetic.ArithmeticRoute
import com.example.calcstudiopro.arithmetic.ArithmeticViewModel
import com.example.calcstudiopro.functions.FunctionStudyRoute
import com.example.calcstudiopro.functions.FunctionStudyViewModel
import com.example.calcstudiopro.functions.graph.FunctionGraphViewportMemory
import com.example.calcstudiopro.functions.graph.FunctionGraphNavigationViewModel
import com.example.calcstudiopro.functions.graph.ui.FunctionGraphRoute
import com.example.calcstudiopro.functions.FunctionExpressionEditorRoute
import com.example.calcstudiopro.functions.FunctionStudyManagementRoute
import com.example.calcstudiopro.functions.table.ui.FunctionValueTableRoute
import com.example.calcstudiopro.functions.analysis.ui.FunctionAnalysisRoute
import com.example.calcstudiopro.functions.analysis.ui.FunctionAnalysisViewModel
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.persistence.FunctionStudyStore
import com.example.calcstudiopro.personal.*
import com.example.calcstudiopro.domain.PersonalCalculationException
import com.example.calcstudiopro.domain.CalculationBudget
import com.example.calcstudiopro.domain.CalculationControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.calcstudiopro.statistics.graph.ui.GraphDemoScreen
import com.example.calcstudiopro.statistics.graph.ui.StatisticsGraphsRoute
import com.example.calcstudiopro.statistics.graph.ui.Statistics1DGraphsRoute
import java.math.BigDecimal

private val HEX_LETTER_LABELS = mapOf(
    "1" to "A",
    "2" to "B",
    "3" to "C",
    "4" to "D",
    "5" to "E",
    "6" to "F"
)

data class CalculatorInputRequest(val id: Long, val expression: String)

class MainActivity : ComponentActivity() {
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The graph explorer changes orientation in-place; Compose receives the new configuration.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CalcStudioProTheme {
                val navController = rememberNavController()
                val settingsRepository = remember {
                    DataStoreSettingsRepository(applicationContext)
                }
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = remember { SettingsViewModel.Factory(settingsRepository) }
                )
                val historyRepository = remember {
                    RoomHistoryRepository(CalcStudioDatabase.getInstance(applicationContext).historyDao())
                }
                val historyViewModel: HistoryViewModel = viewModel(
                    factory = remember { HistoryViewModel.Factory(historyRepository) }
                )
                val converterViewModel: ConverterViewModel = viewModel(
                    factory = remember {
                        ConverterViewModel.Factory(historyRepository,
                            com.example.calcstudiopro.converter.PreferencesConverterStore(applicationContext))
                    }
                )
                val statisticsViewModel: StatisticsViewModel = viewModel(
                    factory = remember { StatisticsViewModel.Factory(historyRepository, StatisticsDatabase.getInstance(applicationContext).statisticsDao()) }
                )
                val arithmeticViewModel: ArithmeticViewModel = viewModel(factory = remember { ArithmeticViewModel.Factory(historyRepository) })
                val geometryViewModel: GeometryViewModel = viewModel(
                    factory = remember { GeometryViewModel.Factory(historyRepository) }
                )
                val functionStudyStore = remember {
                    FunctionStudyStore(applicationContext.filesDir.toPath().resolve("function-studies"))
                }
                val functionStudyViewModel: FunctionStudyViewModel = viewModel(
                    factory = remember { FunctionStudyViewModel.Factory(functionStudyStore) }
                )
                val functionAnalysisViewModel: FunctionAnalysisViewModel = viewModel()
                val functionGraphNavigationViewModel: FunctionGraphNavigationViewModel = viewModel()
                val functionGraphViewportMemory: FunctionGraphViewportMemory = viewModel()
                val financeViewModel: FinanceViewModel = viewModel()
                val complexWorkspace: ComplexWorkspace = viewModel()
                val appSettings by settingsViewModel.state.collectAsState()
                val currentBackStackEntry by navController.currentBackStackEntryAsState()
                var isModeSelectorVisible by remember { mutableStateOf(false) }
                var nextCalculatorInputId by remember { mutableLongStateOf(0L) }
                var pendingCalculatorInput by remember { mutableStateOf<CalculatorInputRequest?>(null) }
                val sendToPlan: (List<com.example.calcstudiopro.domain.ComplexNumber>, String) -> Unit = { values, label ->
                    complexWorkspace.transfer(values, label)
                    navController.navigate("complexes") { launchSingleTop = true }
                }
                CompositionLocalProvider(LocalComplexTransfer provides sendToPlan) {
                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(navController = navController, startDestination = "calculator") {
                        composable("complexes") {
                            ComplexRoute(complexWorkspace, appSettings.settings.angleUnit,
                                { isModeSelectorVisible = true }, historyViewModel::recordResolution)
                        }
                        financeDestinations(navController, financeViewModel) { isModeSelectorVisible = true }
                        composable("calculator") {
                            CalculatorScreen(
                                onOpenSettings = { navController.navigate("settings") },
                                onOpenModeSelector = { isModeSelectorVisible = true },
                                onCalculationValidated = historyViewModel::recordScientificCalculation,
                                onListValidated = historyViewModel::recordListCalculation,
                                onComplexValidated = { source, display, value, list, angle ->
                                    historyViewModel.recordComplexCalculation(source, display, value, list, angle)
                                },
                                onResolutionValidated = historyViewModel::recordResolution,
                                recalledInput = pendingCalculatorInput,
                                onRecalledInputConsumed = { pendingCalculatorInput = null },
                                initialAngleUnit = appSettings.settings.angleUnit,
                                initialNotation = appSettings.settings.notation,
                                continuedFractionSettings = appSettings.settings.continuedFractions,
                                resultPresentation = appSettings.settings.continuedFractions.resultPresentation,
                                settingsLoaded = !appSettings.isLoading,
                                calculationBudget = appSettings.settings.calculationBudget,
                                onAngleUnitChange = settingsViewModel::updateAngleUnit,
                                onNotationChange = settingsViewModel::updateNotation,
                                onResultPresentationChange = settingsViewModel::updateResultPresentation
                            )
                        }
                        composable("settings") {
                            SettingsRoute(settingsViewModel) { navController.popBackStack() }
                        }
                        composable("history") {
                            HistoryRoute(
                                viewModel = historyViewModel,
                                onOpenModeSelector = { isModeSelectorVisible = true },
                                onReuseValue = { expression ->
                                    nextCalculatorInputId++
                                    pendingCalculatorInput = CalculatorInputRequest(nextCalculatorInputId, expression)
                                    navController.navigate("calculator") {
                                        launchSingleTop = true
                                        popUpTo("calculator") { saveState = true }
                                        restoreState = true
                                    }
                                }
                            )
                        }
                        composable("converter") {
                            ConverterRoute(converterViewModel, onOpenModeSelector = { isModeSelectorVisible = true })
                        }
                        composable("statistics") {
                            StatisticsRoute(
                                statisticsViewModel,
                                onOpenModeSelector = { isModeSelectorVisible = true },
                                onOpenGraphs = { navController.navigate("statistics-graphs") },
                                onOpenOneDGraphs = { navController.navigate("statistics-1d-graphs") }
                            )
                        }
                        composable("statistics-graphs") {
                            StatisticsGraphsRoute(
                                statisticsViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("statistics-1d-graphs") {
                            Statistics1DGraphsRoute(statisticsViewModel, onBack = { navController.popBackStack() })
                        }
                        composable("graph-demo") {
                            GraphDemoScreen(onBack = { navController.popBackStack() })
                        }
                        composable("arithmetic") { ArithmeticRoute(arithmeticViewModel, onOpenModeSelector = { isModeSelectorVisible = true }) }
                        composable("geometry") {
                            GeometryRoute(geometryViewModel, onOpenModeSelector = { isModeSelectorVisible = true })
                        }
                        composable("functions") {
                            FunctionStudyRoute(
                                functionStudyViewModel,
                                onMode = { isModeSelectorVisible = true },
                                onOpenStudies = { navController.navigate("functions/studies") },
                                onOpenEditor = { slotId -> navController.navigate("functions/edit/${slotId.code}") },
                                onOpenGraph = {
                                    functionGraphNavigationViewModel.openGeneral()
                                    navController.navigate("functions/graph")
                                },
                                onOpenTable = { navController.navigate("functions/table") },
                                onOpenAnalysis = { navController.navigate("functions/analysis") }
                            )
                        }
                        composable("functions/graph") {
                            CalcStudioProTheme(darkTheme = true) {
                                FunctionGraphRoute(
                                    studyViewModel = functionStudyViewModel,
                                    analysisViewModel = functionAnalysisViewModel,
                                    navigationViewModel = functionGraphNavigationViewModel,
                                    viewportMemory = functionGraphViewportMemory,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                        composable("functions/table") {
                            CalcStudioProTheme(darkTheme = true) {
                                FunctionValueTableRoute(
                                    studyViewModel = functionStudyViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenGraph = {
                                        functionGraphNavigationViewModel.openGeneral()
                                        navController.navigate("functions/graph")
                                    }
                                )
                            }
                        }
                        composable("functions/analysis") {
                            val activeStudy = functionStudyViewModel.state.value.study
                            val graphX = activeStudy?.let { functionGraphViewportMemory.get(it.id).x }
                            FunctionAnalysisRoute(
                                viewModel = functionStudyViewModel,
                                analysisViewModel = functionAnalysisViewModel,
                                initialGraphXMinimum = graphX?.minimum,
                                initialGraphXMaximum = graphX?.maximum,
                                onBack = { navController.popBackStack() },
                                onOpenGraph = { graphContext ->
                                    functionGraphNavigationViewModel.openAnalysis(graphContext)
                                    navController.navigate("functions/graph")
                                }
                            )
                        }
                        composable("functions/studies") {
                            FunctionStudyManagementRoute(
                                functionStudyViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(
                            route = "functions/edit/{slotId}",
                            arguments = listOf(navArgument("slotId") { type = NavType.StringType })
                        ) { entry ->
                            val slotId = FunctionSlotId.entries.firstOrNull { it.code == entry.arguments?.getString("slotId") }
                            if (slotId != null) {
                                FunctionExpressionEditorRoute(
                                    viewModel = functionStudyViewModel,
                                    slotId = slotId,
                                    onBack = { navController.popBackStack() },
                                    onValidated = { navController.popBackStack() }
                                )
                            }
                        }
                    }

                    if (isModeSelectorVisible) {
                        ModeSelectorDialog(
                            modes = availableModes,
                            selectedRoute = activeModeRoute(currentBackStackEntry?.destination?.route),
                            onSelect = { mode ->
                                isModeSelectorVisible = false
                                val currentRoute = navController.currentBackStackEntry?.destination?.route
                                if (mode.route == "calculator" && currentRoute != "calculator") {
                                    if (!navController.popBackStack("calculator", inclusive = false)) navController.navigate("calculator") { launchSingleTop = true }
                                } else if (mode.route == "finance" && activeModeRoute(currentRoute) == "finance") {
                                    if (currentRoute != "finance") navController.popBackStack("finance", inclusive = false)
                                } else if (mode.route != currentRoute) {
                                    navController.navigate(mode.route) {
                                        launchSingleTop = true
                                        popUpTo("calculator") { saveState = true }
                                        restoreState = true
                                    }
                                }
                            },
                            onDismiss = { isModeSelectorVisible = false }
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun CalculatorIndicator(
    label: String,
    tag: String,
    enabled: Boolean = true,
    indicatorWidth: Dp = 44.dp,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .width(indicatorWidth)
            .height(44.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxWidth().background(
                primary.copy(alpha = if (enabled) 0.12f else 0.06f), RoundedCornerShape(4.dp)
            ).padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) primary else primary.copy(alpha = 0.48f),
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CursorArrow(left: Boolean, enabled: Boolean, move: () -> Unit, jump: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.width(44.dp).height(44.dp)
            .combinedClickable(enabled = enabled, onClick = move, onLongClick = jump)
            .testTag(if (left) "calculator-cursor-left" else "calculator-cursor-right"),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxWidth().background(
            colors.primary.copy(alpha = if (enabled) 0.12f else 0.04f), RoundedCornerShape(4.dp)
        ).padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
            Text(if (left) "◀" else "▶", fontSize = 12.sp,
                color = colors.primary.copy(alpha = if (enabled) 1f else 0.35f))
        }
    }
}

@Composable
internal fun CalculatorScreen(
    onOpenSettings: () -> Unit = {},
    onOpenModeSelector: () -> Unit = {},
    onCalculationValidated: (expression: String, displayResult: String, value: Double) -> Unit = { _, _, _ -> },
    recalledInput: CalculatorInputRequest? = null,
    onRecalledInputConsumed: () -> Unit = {},
    initialAngleUnit: AngleUnit = AngleUnit.DEGREES,
    initialNotation: CalculatorNotation = CalculatorNotation.STANDARD,
    continuedFractionSettings: ContinuedFractionSettings = ContinuedFractionSettings(),
    resultPresentation: ResultPresentation = ContinuedFractionSettings.DEFAULT_RESULT_PRESENTATION,
    settingsLoaded: Boolean = true,
    calculationBudget: CalculationBudget = CalculationBudget(),
    onAngleUnitChange: (AngleUnit) -> Unit = {},
    onNotationChange: (CalculatorNotation) -> Unit = {},
    onResultPresentationChange: (ResultPresentation) -> Unit = {},
    memoryStore: CalculatorMemoryStore? = null,
    personalStore: PersonalFunctionStore? = null,
    onListValidated: (String, String, List<Double>) -> Unit = { _, _, _ -> },
    onComplexValidated: (String, String, com.example.calcstudiopro.domain.ComplexNumber?, com.example.calcstudiopro.domain.NumericList?, String) -> Unit = { _, _, _, _, _ -> },
    onResolutionValidated: (String, com.example.calcstudiopro.domain.PolynomialResult) -> Unit = { _, _ -> }
) {
    val colors = MaterialTheme.colorScheme
    val engine = remember { CalculatorEngine() }
    val programmerEngine = remember { ProgrammerCalculatorEngine() }
    val continuedFractionApproximator = remember { ContinuedFractionApproximator() }
    var expression by rememberSaveable { mutableStateOf("") }
    var cursor by rememberSaveable { mutableIntStateOf(expression.length) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var numberBase by remember { mutableStateOf(NumberBase.DEC) }
    var completedDecimalResult by remember { mutableStateOf<Double?>(null) }
    var completedIntegerResult by remember { mutableStateOf<Long?>(null) }
    var decimalResultOverride by remember { mutableStateOf<Double?>(null) }
    var integerResultOverride by remember { mutableStateOf<Long?>(null) }
    var retainedCalculation by remember { mutableStateOf<RetainedCalculation?>(null) }
    var frozenPair by remember { mutableStateOf<EuclideanResult?>(null) }
    var pairSourceBase by remember { mutableStateOf(NumberBase.DEC) }
    var pairCommitted by remember { mutableStateOf(false) }
    var temporaryPresentation by remember(resultPresentation) { mutableStateOf<ResultPresentation?>(null) }
    var isShiftActive by remember { mutableStateOf(false) }
    var isRadians by rememberSaveable { mutableStateOf(initialAngleUnit == AngleUnit.RADIANS) }
    var isScientific by rememberSaveable { mutableStateOf(initialNotation == CalculatorNotation.SCIENTIFIC) }
    val context = LocalContext.current
    val complexPreferences = remember(context) { context.getSharedPreferences("complex_presentation", android.content.Context.MODE_PRIVATE) }
    var numericDomain by remember { mutableStateOf(if (complexPreferences.getBoolean("enabled", false)) NumericDomain.CPLX else NumericDomain.REAL) }
    var complexForm by remember { mutableStateOf(runCatching { ComplexForm.valueOf(complexPreferences.getString("form", "") ?: "") }.getOrDefault(ComplexForm.CARTESIAN)) }
    var complexPalette by remember { mutableStateOf(false) }
    var complexDetails by remember { mutableStateOf(false) }
    var pendingComplexRecall by remember { mutableStateOf<CalculatorValue.Complex?>(null) }
    val store = remember(context, memoryStore) { memoryStore ?: PreferencesCalculatorMemoryStore(context) }
    val initialMemories = remember(store) { runCatching { store.load() } }
    var memories by remember(store) { mutableStateOf(initialMemories.getOrDefault(CalculatorMemories())) }
    var panel by remember { mutableStateOf<MemoryPanel?>(null) }
    var personalLibraryOpen by remember { mutableStateOf(false) }
    val functionsStore = remember(context, personalStore) {
        personalStore ?: PersonalFunctionStore(context.applicationContext.filesDir.resolve("personal-functions.json"))
    }
    var personalLibrary by remember(functionsStore) { mutableStateOf(FunctionLibrary()) }
    var personalChanged by remember(functionsStore) { mutableStateOf(false) }
    LaunchedEffect(functionsStore) {
        val loaded = withContext(Dispatchers.IO) { runCatching { functionsStore.load() }.getOrNull() }
        if (!personalChanged && loaded != null) personalLibrary = loaded
    }
    var validatedPairExpression by remember { mutableStateOf<String?>(null) }

    fun saveMemories(updated: CalculatorMemories): Boolean {
        if (initialMemories.isFailure) {
            errorMessage = "Lecture des mémoires impossible"
            return false
        }
        return try {
            store.save(updated)
            memories = updated
            true
        } catch (_: Exception) {
            errorMessage = "Enregistrement des mémoires impossible"
            false
        }
    }

    fun validateAns(value: CalculatorValue) {
        saveMemories(memories.withAns(value))
    }

    LaunchedEffect(recalledInput?.id) {
        val request = recalledInput ?: return@LaunchedEffect
        if (request.expression.startsWith("CPLX(") || request.expression.startsWith("CSP.CPLX(")) {
            numericDomain = NumericDomain.CPLX
            complexPreferences.edit().putBoolean("enabled", true).apply()
        }
        expression = request.expression
        cursor = expression.length
        errorMessage = null
        completedDecimalResult = null
        completedIntegerResult = null
        decimalResultOverride = null
        integerResultOverride = null
        retainedCalculation = null
        frozenPair = null
        pairCommitted = false
        validatedPairExpression = null
        temporaryPresentation = null
        onRecalledInputConsumed()
    }

    LaunchedEffect(initialAngleUnit, initialNotation) {
        isRadians = initialAngleUnit == AngleUnit.RADIANS
        isScientific = initialNotation == CalculatorNotation.SCIENTIFIC
    }

    val angleUnit = if (isRadians) AngleUnit.RADIANS else AngleUnit.DEGREES

    val personalContext = remember(personalLibrary, memories.values, angleUnit, calculationBudget, numericDomain) {
        PersonalFunctionEvaluationContext(personalLibrary, memories.values, angleUnit, calculationBudget, numericDomain)
    }
    val runner = rememberCalculationRunner()
    val plan = remember(expression, personalLibrary) { calculationPlan(expression, personalLibrary) }
    var validatedNumericList by remember(expression) { mutableStateOf<com.example.calcstudiopro.domain.NumericList?>(null) }
    var personalPreview by remember(expression, personalContext, numberBase) {
        mutableStateOf<com.example.calcstudiopro.domain.CalculationEvaluation<ScientificValue>?>(null)
    }
    var validating by remember(expression, personalContext, numberBase) { mutableStateOf(false) }
    DisposableEffect(expression, personalContext, numberBase) { onDispose { runner.cancel() } }
    LaunchedEffect(expression, personalContext, numberBase, plan, validating, validatedNumericList, retainedCalculation) {
        if (numberBase == NumberBase.DEC && plan.hasCalls && !plan.explicit && !validating &&
            validatedNumericList == null && retainedCalculation == null) {
            kotlinx.coroutines.delay(100)
            val job = coroutineContext[kotlinx.coroutines.Job]!!
            personalPreview = withContext(Dispatchers.Default) {
                runCatching {
                    engine.evaluatePersonalTyped(expression, personalContext,
                        control = CalculationControl(calculationBudget, cancelled = { !job.isActive }))
                }.getOrNull()
            }
        }
    }
    val fastEvaluation = remember(expression, personalContext, numberBase, plan, validatedNumericList, retainedCalculation) {
        if (numberBase != NumberBase.DEC || expression.isBlank() || plan.hasCalls ||
            validatedNumericList != null || retainedCalculation != null) null
        else runCatching {
            engine.evaluatePersonalTyped(expression, personalContext)
        }.getOrNull()
    }
    val decimalEvaluation = if (plan.hasCalls) personalPreview else fastEvaluation
    val listResult = validatedNumericList ?: (decimalEvaluation?.scalar as? ScientificValue.ListValue)?.values
    var showList by remember(expression) { mutableStateOf(false) }
    var completedListResult by remember(expression, numberBase) { mutableStateOf(false) }
    if (showList && listResult != null) NumericListDialog(listResult, "Liste calculatrice · $expression") { showList = false }
    val previewComplex = (decimalEvaluation?.scalar as? ScientificValue.ComplexValue)?.value
    val decimalResult = decimalEvaluation?.scalar?.takeUnless { it is ScientificValue.ListValue || it is ScientificValue.ComplexValue }?.number()
    val booleanResult = (decimalEvaluation?.scalar as? ScientificValue.BooleanValue)?.value
    val integerResult = remember(expression, numberBase) {
        if (numberBase == NumberBase.DEC || expression.isBlank()) null
        else runCatching {
            programmerEngine.evaluate(expression, numberBase)
        }.getOrNull()
    }
    val otherPair = remember(expression, numberBase, angleUnit) {
        if (numberBase == NumberBase.DEC) null else
        runCatching { EuclideanDivision.evaluate(expression, numberBase, angleUnit) }.getOrNull()
    }
    val pairResult = frozenPair ?: decimalEvaluation?.pair ?: otherPair

    fun selectPairValue(value: Long) {
        val input = continuationExpression(CalculatorValue.Integer(value), numberBase)
        if (input == null) {
            errorMessage = "Précision insuffisante pour poursuivre"
            return
        }
        if (validatedPairExpression == expression) validateAns(CalculatorValue.Integer(value))
        validatedPairExpression = null
        expression = input
        cursor = expression.length
        frozenPair = null
        pairCommitted = false
        retainedCalculation = null
        completedDecimalResult = null
        completedIntegerResult = null
        decimalResultOverride = null
        integerResultOverride = null
        temporaryPresentation = null
        errorMessage = null
        isShiftActive = false
    }


    fun currentDisplayedDecimalResult(): Double? = if (listResult != null) null else retainedCalculation?.let {
        when (val value = it.value) {
            is CalculatorValue.Decimal -> value.value
            is CalculatorValue.Integer -> value.value.toDouble()
            is CalculatorValue.Complex -> null
        }
    } ?: decimalResultOverride ?: decimalResult

    fun currentDisplayedIntegerResult(): Long? = retainedCalculation?.let {
        when (val value = it.value) {
            is CalculatorValue.Integer -> value.value
            is CalculatorValue.Decimal -> runCatching { BigDecimal(value.value).longValueExact() }.getOrNull()
            is CalculatorValue.Complex -> if (value.value.isReal) runCatching { BigDecimal(value.value.re).longValueExact() }.getOrNull() else null
        }
    } ?: integerResultOverride ?: integerResult

    val shownDecimalResult = if (numberBase == NumberBase.DEC) currentDisplayedDecimalResult() else null
    val preferFraction = (temporaryPresentation ?: resultPresentation) == ResultPresentation.FRACTION
    val displayedFraction = remember(shownDecimalResult, preferFraction, continuedFractionSettings) {
        if (shownDecimalResult != null && preferFraction) {
            continuedFractionApproximator.approximate(shownDecimalResult, continuedFractionSettings)
                as? ApproximationResult.Success
        } else {
            null
        }
    }

    fun cycleNumberBase() {
        if (listResult != null) return
        val currentComplex = (retainedCalculation?.value as? CalculatorValue.Complex)?.value ?: previewComplex
        if (numberBase == NumberBase.DEC && currentComplex != null && !currentComplex.isReal) {
            errorMessage = "Une valeur non réelle ne peut pas être convertie en base entière"
            return
        }
        temporaryPresentation = null
        val nextBase = when (numberBase) {
            NumberBase.DEC -> NumberBase.BIN
            NumberBase.BIN -> NumberBase.OCT
            NumberBase.OCT -> NumberBase.HEX
            NumberBase.HEX -> NumberBase.DEC
        }
        if (pairResult != null) {
            if (frozenPair == null) pairSourceBase = numberBase
            frozenPair = pairResult
            pairCommitted = true
            numberBase = nextBase
            cursor = expression.length
            errorMessage = null
            return
        }
        val calculation = retainedCalculation ?: run {
            val value = if (numberBase == NumberBase.DEC) {
                (completedDecimalResult ?: decimalResultOverride ?: decimalResult)?.let { CalculatorValue.Decimal(it) }
            } else {
                (completedIntegerResult ?: integerResultOverride ?: integerResult)?.let { CalculatorValue.Integer(it) }
            }
            value?.let { RetainedCalculation(it, expression, numberBase, if (numberBase == NumberBase.DEC) booleanResult else null) }
        }
        retainedCalculation = calculation
        numberBase = nextBase
        expression = calculation?.expressionIn(nextBase, angleUnit) ?: ""
        cursor = expression.length
        integerResultOverride = null
        decimalResultOverride = null
        completedIntegerResult = null
        completedDecimalResult = null
        errorMessage = if (calculation == null) errorMessage else null
    }

    fun toggleSign() {
        if (expression.isEmpty()) {
            expression = "−"
            return
        }

        // Cette fonction agit sur le dernier nombre saisi.
        val end = expression.length
        var start = end

        while (start > 0 && (numberBase.accepts(expression[start - 1].uppercaseChar()) ||
                (numberBase == NumberBase.DEC && expression[start - 1] == '.'))
        ) {
            start--
        }

        if (start == end) return

        val signIndex = start - 1
        val previousIndex = signIndex - 1
        val hasUnaryMinus = signIndex >= 0 &&
                expression[signIndex] == '−' &&
                (previousIndex < 0 ||
                        expression[previousIndex] in listOf('+', '−', '×', '÷', EuclideanDivision.OPERATOR, '('))

        expression = if (hasUnaryMinus) {
            expression.removeRange(signIndex, signIndex + 1)
        } else {
            expression.substring(0, start) + "−" + expression.substring(start)
        }
    }


    fun endsWithOperand(value: String): Boolean = value.lastOrNull()?.let { character ->
        numberBase.accepts(character.uppercaseChar()) ||
            (numberBase == NumberBase.DEC && character in listOf('π', 'e', '%', '‰', 'ⅈ')) ||
            character in listOf(')', '!')
    } == true

    fun appendExpressionToken(token: String) {
        if (endsWithOperand(expression)) {
            expression += "×"
        }
        expression += token
    }

    fun currentMemoryValue(): CalculatorValue? {
        if (listResult != null) return null
        pairResult?.let { return CalculatorValue.Integer(it.scalar) }
        retainedCalculation?.let { return it.value }
        return if (numberBase == NumberBase.DEC) {
            currentDisplayedDecimalResult()?.takeIf { it.isFinite() }?.let { CalculatorValue.Decimal(it) }
        } else currentDisplayedIntegerResult()?.let { CalculatorValue.Integer(it) }
    }

    fun startsOperand(value: String): Boolean = value.firstOrNull()?.let {
        numberBase.accepts(it.uppercaseChar()) || it in listOf('(', 'π', 'ⅈ') ||
            (numberBase == NumberBase.DEC && (it == 'e' ||
                Regex("^[A-Za-z_][A-Za-z0-9_]*\\s*\\(").containsMatchIn(value)))
    } == true

    fun insertStoredValue(value: CalculatorValue): Boolean {
        if (value is CalculatorValue.Complex && !value.value.isReal && numericDomain == NumericDomain.REAL) {
            pendingComplexRecall = value
            return false
        }
        val token = memoryInsertion(value, numberBase)
        if (token == null) {
            errorMessage = "Valeur incompatible avec cette base"
            return false
        }
        if (retainedCalculation != null || completedDecimalResult != null || completedListResult ||
            completedIntegerResult != null || pairCommitted) {
            expression = ""
            cursor = 0
        }
        retainedCalculation = null
        frozenPair = null
        pairCommitted = false
        validatedPairExpression = null
        completedDecimalResult = null
        completedIntegerResult = null
        decimalResultOverride = null
        integerResultOverride = null
        temporaryPresentation = null
        errorMessage = null
        isShiftActive = false
        val prefix = expression.substring(0, cursor.coerceIn(0, expression.length))
        val suffix = expression.substring(cursor.coerceIn(0, expression.length))
        val insertion = (if (endsWithOperand(prefix)) "×" else "") + token +
            (if (startsOperand(suffix)) "×" else "")
        val edited = ExpressionCursor(expression, cursor).insert(insertion)
        expression = edited.text
        cursor = edited.offset - if (startsOperand(suffix)) 1 else 0
        return true
    }

    /** Resume editing without validating or changing the stored ANS. */
    fun prepareCursorEditing(): Boolean {
        if (frozenPair != null && pairSourceBase != numberBase) {
            val converted = runCatching {
                com.example.calcstudiopro.domain.ProgrammerExpressionConverter()
                    .convertExact(expression, pairSourceBase, numberBase)
            }.getOrNull()
            val same = converted?.let {
                runCatching { EuclideanDivision.evaluate(it, numberBase, angleUnit) == frozenPair }.getOrDefault(false)
            } == true
            if (!same || converted == null) {
                errorMessage = "Expression incompatible avec cette base"
                return false
            }
            val convertedPrefix = runCatching {
                com.example.calcstudiopro.domain.ProgrammerExpressionConverter()
                    .convertExact(expression.take(cursor.coerceIn(0, expression.length)), pairSourceBase, numberBase)
            }.getOrNull()
            expression = converted
            cursor = ExpressionCursor(converted, convertedPrefix?.length ?: converted.length)
                .let { it.at(it.offset).offset }
        } else if (retainedCalculation != null && expression.isEmpty()) {
            val converted = continuationExpression(retainedCalculation!!.value, numberBase)
            if (converted == null) {
                errorMessage = "Expression incompatible avec cette base"
                return false
            }
            expression = converted
            cursor = converted.length
        }
        retainedCalculation = null
        frozenPair = null
        pairCommitted = false
        completedListResult = false
        completedDecimalResult = null
        completedIntegerResult = null
        decimalResultOverride = null
        integerResultOverride = null
        temporaryPresentation = null
        errorMessage = null
        return true
    }

    fun insertPersonalFunction(function: PersonalFunction) {
        if (numberBase != NumberBase.DEC || !prepareCursorEditing()) return
        val position = ExpressionCursor(expression, cursor).let { it.at(it.offset).offset }
        val prefix = expression.substring(0, position)
        val suffix = expression.substring(position)
        val (call, caret) = personalCallInsertion(function)
        val before = if (endsWithOperand(prefix)) "×" else ""
        val after = if (startsOperand(suffix)) "×" else ""
        expression = prefix + before + call + after + suffix
        cursor = position + before.length + caret
        isShiftActive = false
        personalLibraryOpen = false
    }

    fun moveCursor(target: Int? = null, direction: Int = 0, toEnd: Boolean = false) {
        val listWasValidated = completedListResult
        val mappedTarget = if (target != null && frozenPair != null && pairSourceBase != numberBase) {
            runCatching {
                com.example.calcstudiopro.domain.ProgrammerExpressionConverter()
                    .convertExact(expression.take(target.coerceIn(0, expression.length)), pairSourceBase, numberBase).length
            }.getOrNull()
        } else target
        if (!prepareCursorEditing()) return
        completedListResult = listWasValidated
        val editor = ExpressionCursor(expression, cursor).let { it.at(it.offset) }
        cursor = when {
            direction < 0 && toEnd -> editor.start().offset
            direction > 0 && toEnd -> editor.end().offset
            direction < 0 -> editor.left().offset
            direction > 0 -> editor.right().offset
            else -> editor.at(mappedTarget ?: cursor).offset
        }
    }

    fun canInsertPowArgumentSeparator(value: String): Boolean {
        data class FunctionFrame(val name: String?, var separators: Int = 0)

        val frames = mutableListOf<FunctionFrame>()
        value.forEachIndexed { index, character ->
            when (character) {
                '(' -> {
                    var nameStart = index
                    while (nameStart > 0 && (value[nameStart - 1].isLetterOrDigit() || value[nameStart - 1] == '_' || value[nameStart - 1] == '.')) {
                        nameStart--
                    }
                    val name = value.substring(nameStart, index)
                        .takeIf { it.isNotEmpty() }
                    frames += FunctionFrame(name)
                }

                ')' -> if (frames.isNotEmpty()) frames.removeAt(frames.lastIndex)
                ',' -> frames.lastOrNull()?.let { it.separators++ }
            }
        }

        val activeFunction = frames.lastOrNull() ?: return false
        val count = if (activeFunction.name?.removePrefix("CSP.") in setOf("pow", "CPLX", "POLAR", "NROOTS")) 2
            else activeFunction.name?.let { personalLibrary.findByName(it)?.parameters?.size } ?: 0
        return activeFunction.separators < count - 1 && endsWithOperand(value)
    }

    fun onKeyAtEnd(rawKey: String) {
        if (rawKey == "CPLX") {
            if (numberBase != NumberBase.DEC) return
            complexPalette = true
            isShiftActive = false
            return
        }
        if (rawKey == "FUNC") {
            if (numberBase == NumberBase.DEC) {
                personalLibraryOpen = true
                isShiftActive = false
            }
            return
        }
        if (rawKey == "STO/RCL") {
            panel = when {
                isShiftActive -> MemoryPanel.RCL
                else -> MemoryPanel.STO
            }
            isShiftActive = false
            return
        }
        if (rawKey !in setOf("Shift", "MODE", "=")) validatedPairExpression = null
        val secondaryAction = if (isShiftActive) when (rawKey) {
            "×" -> "x!"
            "÷" -> "Q/R"
            "%" -> "‰"
            else -> null
        } else null
        val key = secondaryAction ?: rawKey
        if (secondaryAction != null) isShiftActive = false
        if (pairCommitted && key !in setOf("Shift", "MODE", "CPLX", "AC", "⌫", "=")) {
            val pair = pairResult ?: return
            val value = CalculatorValue.Integer(pair.scalar)
            val input = continuationExpression(value, numberBase) ?: ""
            retainedCalculation = RetainedCalculation(value, input, numberBase)
            expression = input
            frozenPair = null
            pairCommitted = false
            completedDecimalResult = null
            completedIntegerResult = null
        }
        if (pairCommitted && key == "⌫" && frozenPair != null) {
            expression = ""
            frozenPair = null
            pairCommitted = false
            errorMessage = null
            return
        }
        if (key == "AC" || key == "⌫") {
            frozenPair = null
            pairCommitted = false
        }
        if (key == "=" && !isShiftActive && pairResult != null) {
            pairCommitted = true
            validatedPairExpression = expression
            errorMessage = null
            validateAns(CalculatorValue.Integer(pairResult.scalar))
            return
        }
        val retained = retainedCalculation
        if (retained != null) {
            when {
                key == "Shift" || key == "MODE" || key == "CPLX" -> Unit
                key == "=" && !(isShiftActive && numberBase == NumberBase.DEC) -> {
                    if (numberBase == NumberBase.DEC) {
                        if (continuationExpression(retained.value, NumberBase.DEC) == null) {
                            errorMessage = "Précision insuffisante pour l’historique"
                            return
                        }
                        val value = when (val v = retained.value) {
                            is CalculatorValue.Decimal -> v.value
                            is CalculatorValue.Integer -> v.value.toDouble()
                            is CalculatorValue.Complex -> v.value.re
                        }
                        val source = if (retained.sourceBase == NumberBase.DEC) retained.sourceExpression
                            else continuationExpression(retained.value, NumberBase.DEC)!!
                        if (retained.value !is CalculatorValue.Complex)
                            onCalculationValidated(source, if (isScientific) formatEngineeringResult(value) else formatResult(value), value)
                        else {
                            val z = (retained.value as CalculatorValue.Complex).value
                            onComplexValidated(source, complexDisplay(z, complexForm, retained.angleUnit), z, null, retained.angleUnit.name)
                        }
                    }
                    errorMessage = null
                    validateAns(retained.value)
                    return
                }
                key == "=" -> Unit
                key == "⌫" -> {
                    expression = retained.expressionIn(numberBase, angleUnit)
                    retainedCalculation = null
                    completedDecimalResult = null
                    completedIntegerResult = null
                }
                key == "LSh" || key == "RSh" -> {
                    val input = continuationExpression(retained.value, numberBase)
                    val value = input?.let { runCatching { programmerEngine.evaluate(it, numberBase) }.getOrNull() }
                    if (value == null) {
                        errorMessage = "Revenez en B10 pour poursuivre le calcul"
                    } else {
                        try {
                            val shifted = if (key == "LSh") programmerEngine.shiftLeft(value) else programmerEngine.shiftRight(value)
                            expression = formatProgrammerResult(shifted, numberBase)
                            retainedCalculation = RetainedCalculation(CalculatorValue.Integer(shifted), expression, numberBase)
                            errorMessage = null
                        } catch (_: ArithmeticException) {
                            errorMessage = "Overflow"
                        }
                    }
                    return
                }
                else -> {
                    val continues = key in setOf("+", "−", "×", "÷", "Q/R", "1/x", "x!", "x²", "xʸ", "%", "‰", "AND", "OR", "XOR", "NOT")
                    val input = if (continues) continuationExpression(retained.value, numberBase) else ""
                    if (input == null) {
                        errorMessage = if (numberBase == NumberBase.DEC) "Précision insuffisante pour poursuivre"
                            else "Revenez en B10 pour poursuivre le calcul"
                        return
                    }
                    retainedCalculation = null
                    expression = input
                    completedDecimalResult = null
                    completedIntegerResult = null
                }
            }
        }
        val isDisplayShift = key == "LSh" || key == "RSh"
        if (key != "=" && key != "Shift") temporaryPresentation = null
        if (!isDisplayShift && key != "=" && key != "Shift") {
            if (completedListResult) {
                if (key in setOf("+", "−", "×", "÷", "Q/R", "1/x", "x!", "x²", "xʸ", "%", "‰")) {
                    errorMessage = "Résultat scalaire requis : utilisez GET ou SIZE dans une fonction"
                    return
                }
                expression = ""
                completedListResult = false
            }
            val previousDecimal = completedDecimalResult
            val previousInteger = completedIntegerResult
            if (previousDecimal != null || previousInteger != null) {
                val continuesFromResult = key in setOf("+", "−", "×", "÷", "Q/R", "1/x", "x!", "%", "‰") ||
                    (key == "x²" && !isShiftActive)
                expression = if (!continuesFromResult) {
                    ""
                } else if (numberBase == NumberBase.DEC && previousDecimal != null) {
                    continuationExpression(CalculatorValue.Decimal(previousDecimal), NumberBase.DEC)!!
                } else {
                    formatProgrammerResult(previousInteger ?: 0L, numberBase)
                }
                completedDecimalResult = null
                completedIntegerResult = null
            }
            decimalResultOverride = null
            integerResultOverride = null
        }

        if (key != "=") {
            errorMessage = null
        }
        when (key) {
            "AC" -> {
                expression = ""
                isShiftActive = false
            }

            "⌫" -> {
                if (expression.isNotEmpty()) {
                    expression = expression.dropLast(1)
                }
            }

            "Shift" -> {
                isShiftActive = !isShiftActive
            }

            "STO/RCL", "CPLX" -> Unit
            "MODE" -> onOpenModeSelector()

            "±" -> toggleSign()

            "%", "‰" -> {
                if (numberBase != NumberBase.DEC) return
                val last = expression.lastOrNull()
                if (last?.isDigit() == true || last == ')' || last == '%') {
                    expression += key
                }
            }

            "Q/R" -> {
                if (expression.isNotBlank() && endsWithOperand(expression)) expression += EuclideanDivision.OPERATOR
            }


            "x²" -> {
                if (isShiftActive) {
                    if (numberBase == NumberBase.DEC) {
                        appendExpressionToken("sqrt(")
                        isShiftActive = false
                    }
                } else {
                    if (endsWithOperand(expression)) {
                        expression += "^2"
                    }
                }
            }

            "xʸ" -> {
                if (isShiftActive) {
                    appendExpressionToken("pow(")
                    isShiftActive = false
                } else {
                    if (endsWithOperand(expression)) {
                        expression += "^"
                    }
                }
            }

            "Sin", "Cos", "Tan" -> {
                if (numberBase != NumberBase.DEC) return
                val function = when (key) {
                    "Sin" -> if (isShiftActive) "asin" else "sin"
                    "Cos" -> if (isShiftActive) "acos" else "cos"
                    else -> if (isShiftActive) "atan" else "tan"
                }
                appendExpressionToken("$function(")
                if (isShiftActive) isShiftActive = false
            }

            "ln", "Log" -> {
                if (numberBase != NumberBase.DEC) return
                val function = when {
                    !isShiftActive && key == "ln" -> "ln("
                    !isShiftActive && key == "Log" -> "log("
                    isShiftActive && key == "ln" -> "exp("
                    else -> "pow(10,"
                }
                appendExpressionToken(function)
                if (isShiftActive) isShiftActive = false
            }
            "x!" -> {
                if (expression.lastOrNull()?.let {
                        numberBase.accepts(it.uppercaseChar()) || it == ')' || it == '%' || it == '!'
                    } == true) {
                    expression += "!"
                }
            }

            "1/x" -> {
                if (numberBase != NumberBase.DEC) return
                if (expression.isNotBlank()) {
                    expression = "1/($expression)"
                } else {
                    expression = "1/("
                }
            }

            "π" -> {
                if (numberBase != NumberBase.DEC) return
                appendExpressionToken(if (isShiftActive) "e" else "π")
                if (isShiftActive) isShiftActive = false
            }

            "=" -> {
                if (isShiftActive && numberBase == NumberBase.DEC) {
                    if (!settingsLoaded) return
                    if ((retainedCalculation?.boolean ?: booleanResult) != null) {
                        isShiftActive = false
                        return
                    }
                    if (displayedFraction != null) {
                        temporaryPresentation = ResultPresentation.DECIMAL
                        isShiftActive = false
                        errorMessage = null
                        currentMemoryValue()?.let(::validateAns)
                        if (pairResult != null) validatedPairExpression = expression
                        return
                    }

                    val numericResult = currentDisplayedDecimalResult()
                        ?.takeIf { it.isFinite() }
                        ?: return
                    when (continuedFractionApproximator.approximate(
                        numericResult,
                        continuedFractionSettings
                    )) {
                        is ApproximationResult.Success -> {
                            temporaryPresentation = ResultPresentation.FRACTION
                            errorMessage = null
                            currentMemoryValue()?.let(::validateAns)
                            if (pairResult != null) validatedPairExpression = expression
                        }

                        is ApproximationResult.Failure -> {
                            errorMessage = "Aucune fraction conforme aux limites"
                        }
                    }
                    isShiftActive = false
                    return
                }

                temporaryPresentation = null
                decimalResultOverride = null
                integerResultOverride = null

                if (expression.isNotBlank()) {
                    if (numberBase == NumberBase.DEC && plan.hasCalls) {
                        val source = expression
                        val snapshot = personalContext
                        validating = true
                        runner.start(calculationBudget, { control ->
                            engine.evaluatePersonalTyped(source, snapshot, control = control)
                        }, { outcome ->
                            if (expression == source && personalContext == snapshot && numberBase == NumberBase.DEC) {
                                outcome.fold({ evaluation ->
                                    personalPreview = evaluation
                                    val typed = evaluation.scalar
                                    completedIntegerResult = null
                                    if (typed is ScientificValue.ComplexValue) {
                                        val value = CalculatorValue.Complex(typed.value)
                                        retainedCalculation = RetainedCalculation(value, source, NumberBase.DEC,
                                            numericDomain = snapshot.domain, angleUnit = snapshot.angleUnit)
                                        completedDecimalResult = null
                                        validateAns(value)
                                        onComplexValidated(source, complexDisplay(typed.value, complexForm, angleUnit), typed.value, null, angleUnit.name)
                                    } else if (typed is ScientificValue.ListValue) {
                                        completedListResult = true
                                        validatedNumericList = typed.values
                                        completedDecimalResult = null
                                        if (evaluation.diagnostics.isNotEmpty())
                                            evaluation.diagnostics.forEach { onResolutionValidated(source, it) }
                                        else if ((0 until typed.values.size).any { typed.values.scalar(it) is ScientificValue.ComplexValue })
                                            onComplexValidated(source, listPreview(typed.values), null, typed.values, angleUnit.name)
                                        else onListValidated(source, listPreview(typed.values), typed.values)
                                    } else {
                                        val value = typed.number()
                                        completedDecimalResult = value
                                        val display = when (typed) {
                                            is ScientificValue.BooleanValue -> if (typed.value) "TRUE" else "FALSE"
                                            else -> if (isScientific) formatEngineeringResult(value) else formatResult(value)
                                        }
                                        onCalculationValidated(source, display, value)
                                        validateAns(CalculatorValue.Decimal(value))
                                    }
                                    errorMessage = null
                                }, { error ->
                                    completedDecimalResult = null
                                    errorMessage = error.message ?: "Erreur de calcul"
                                })
                            }
                        })
                        return
                    }
                    try {
                        if (numberBase == NumberBase.DEC) {
                            val sourceExpression = expression
                            val typedResult = engine.evaluatePersonalTyped(sourceExpression, personalContext).scalar
                            if (typedResult is ScientificValue.ComplexValue) {
                                val value = CalculatorValue.Complex(typedResult.value)
                                retainedCalculation = RetainedCalculation(value, sourceExpression, NumberBase.DEC,
                                    numericDomain = personalContext.domain, angleUnit = personalContext.angleUnit)
                                completedDecimalResult = null
                                completedIntegerResult = null
                                validateAns(value)
                                onComplexValidated(sourceExpression, complexDisplay(typedResult.value, complexForm, angleUnit),
                                    typedResult.value, null, angleUnit.name)
                                errorMessage = null
                                return
                            }
                            val validatedResult = typedResult.number()
                            completedDecimalResult = validatedResult
                            completedIntegerResult = null
                            val displayResult = if (typedResult is ScientificValue.BooleanValue) {
                                if (typedResult.value) "TRUE" else "FALSE"
                            } else if (isScientific) {
                                formatEngineeringResult(validatedResult)
                            } else {
                                formatResult(validatedResult)
                            }
                            onCalculationValidated(sourceExpression, displayResult, validatedResult)
                            validateAns(CalculatorValue.Decimal(validatedResult))
                        } else {
                            completedIntegerResult = programmerEngine.evaluate(expression, numberBase)
                            completedDecimalResult = null
                            validateAns(CalculatorValue.Integer(completedIntegerResult!!))
                        }
                        errorMessage = null

                    } catch (e: ArithmeticException) {
                        completedDecimalResult = null
                        completedIntegerResult = null
                        errorMessage = if (e.message == "Overflow") "Overflow" else "Erreur de calcul"
                    } catch (e: PersonalCalculationException) {
                        completedDecimalResult = null
                        completedIntegerResult = null
                        errorMessage = e.message ?: "Erreur de calcul"
                    } catch (e: IllegalArgumentException) {
                        completedDecimalResult = null
                        completedIntegerResult = null
                        errorMessage = when (e.message) {
                            "Division par zéro" -> "Division par zéro impossible"
                            "Racine carrée invalide", "Logarithme invalide", "Arcsinus invalide",
                            "Arccosinus invalide", "Tangente indéfinie", "Résultat non fini",
                            "Mode CPLX requis", "Argument de zéro indéfini", "Puissance de zéro invalide",
                            "Valeur réelle attendue. Utilisez RE, IM ou ABS" -> e.message
                            else -> e.message?.takeIf { it.contains(" attend ") } ?: "Syntaxe incorrecte"
                        }
                    } catch (e: Exception) {
                        completedDecimalResult = null
                        completedIntegerResult = null
                        errorMessage = "Erreur de calcul"
                    }
                }
            }

            "AND", "OR", "XOR" -> {
                if (numberBase != NumberBase.DEC && endsWithOperand(expression)) {
                    expression += " $key "
                }
            }

            "NOT" -> {
                if (numberBase != NumberBase.DEC) {
                    expression = if (endsWithOperand(expression)) {
                        "NOT ($expression)"
                    } else {
                        expression + "NOT "
                    }
                }
            }

            "LSh", "RSh" -> {
                if (numberBase != NumberBase.DEC) {
                    val currentResult = currentDisplayedIntegerResult()
                    if (currentResult != null) {
                        try {
                            val shifted = if (key == "LSh") {
                                programmerEngine.shiftLeft(currentResult)
                            } else {
                                programmerEngine.shiftRight(currentResult)
                            }
                            integerResultOverride = shifted
                            if (completedIntegerResult != null) completedIntegerResult = shifted
                            errorMessage = null
                        } catch (error: ArithmeticException) {
                            errorMessage = if (error.message == "Overflow") "Overflow" else "Erreur de calcul"
                        }
                    }
                }
            }

            else -> {
                val operators = listOf("+", "−", "×", "÷")
                val last = expression.lastOrNull()?.toString()

                if (key in operators) {
                    if (expression.isEmpty()) {
                        if (key == "−") expression = "−"
                    } else if (last in operators) {
                        expression = expression.dropLast(1) + key
                    } else if (last == "(") {
                        if (key == "−") expression += key
                    } else {
                        expression += key
                    }
                } else if (key == "(" || key == ")") {
                    expression += key
                } else if (key == ".") {
                    if (isShiftActive) {
                        if (canInsertPowArgumentSeparator(expression)) {
                            expression += ","
                            isShiftActive = false
                        }
                    } else if (numberBase == NumberBase.DEC) {
                        val currentNumber = expression
                            .takeLastWhile { it.isDigit() || it == '.' }
                        if (!currentNumber.contains('.')) {
                            expression += if (currentNumber.isEmpty()) "0." else "."
                        }
                    }
                } else {
                    val shiftedHexDigit = if (numberBase == NumberBase.HEX && isShiftActive) {
                        ('1'..'6').indexOf(key.singleOrNull() ?: '\u0000').takeIf { it >= 0 }
                            ?.let { ('A'.code + it).toChar().toString() }
                    } else {
                        null
                    }
                    if (shiftedHexDigit != null) {
                        expression += shiftedHexDigit
                        isShiftActive = false
                    } else if (key.length == 1 && numberBase != NumberBase.DEC &&
                        !numberBase.accepts(key[0].uppercaseChar())
                    ) {
                        return
                    } else {
                        expression += key
                    }
                }
            }
        }
    }


    fun onKey(key: String) {
        // A guided call already contains its separator. Shift-dot advances over it.
        if (key == "." && isShiftActive && cursor < expression.length && expression[cursor] == ',' &&
            canInsertPowArgumentSeparator(expression.take(cursor))) {
            cursor++
            isShiftActive = false
            return
        }
        // A validated list starts a new entry even when the displayed caret is in the middle.
        // Moving the caret explicitly calls prepareCursorEditing(), which clears this flag.
        if (completedListResult) {
            when (validatedListAction(key)) {
                ListEntryAction.KEEP -> Unit
                ListEntryAction.SCALAR_REQUIRED -> {
                    errorMessage = "Résultat scalaire requis : utilisez GET ou SIZE dans une fonction"
                    return
                }
                ListEntryAction.NEW_ENTRY -> {
                    val fresh = ExpressionCursor(expression, cursor).freshListEntry()
                    expression = fresh.text
                    cursor = fresh.offset
                    completedListResult = false
                }
            }
        }
        if (key == "AC") {
            onKeyAtEnd(key)
            cursor = 0
            return
        }
        if (key == "⌫") {
            if (!prepareCursorEditing()) return
            val edited = ExpressionCursor(expression, cursor).backspace()
            if (edited.text != expression) validatedPairExpression = null
            expression = edited.text
            cursor = edited.offset
            return
        }
        if (key in setOf("Shift", "MODE", "STO/RCL", "CPLX", "FUNC", "=", "LSh", "RSh")) {
            val before = expression
            onKeyAtEnd(key)
            if (expression != before ||
                (key == "=" && (pairCommitted || completedListResult || completedDecimalResult != null || completedIntegerResult != null))) {
                cursor = expression.length
            }
            return
        }
        cursor = ExpressionCursor(expression, cursor).at(cursor).offset
        if (cursor == expression.length) {
            onKeyAtEnd(key)
            cursor = expression.length
            return
        }
        // The existing key rules operate on the prefix. The suffix remains untouched.
        val suffix = expression.substring(cursor)
        val wasShift = isShiftActive
        expression = expression.substring(0, cursor)
        if (key == "1/x") {
            validatedPairExpression = null
            appendExpressionToken("1/(")
        } else {
            onKeyAtEnd(key)
        }
        val closesOperand = key in setOf(")", "%", "π") || (key == "×" && wasShift) ||
            (key == "x²" && !wasShift) || key == "x!"
        val separator = if (closesOperand && startsOperand(suffix) && expression.isNotEmpty()) "×" else ""
        val insertionEnd = expression.length
        expression += separator + suffix
        cursor = ExpressionCursor(expression, insertionEnd).at(insertionEnd).offset
    }

    val decimalKeys = listOf(
        listOf("Shift", "STO/RCL", "CPLX", "MODE"),
        listOf("AC", "ln", "Log", "FUNC"),
        listOf("π", "Sin", "Cos", "Tan"),
        listOf("1/x", "x²", "xʸ", "%"),
        listOf("⌫", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("±", "0", ".", "=")
    )
    val programmerKeys = listOf(
        listOf("Shift", "STO/RCL", "CPLX", "MODE"),
        listOf("AC", "ln", "Log", "FUNC"),
        listOf("AND", "OR", "XOR", "NOT"),
        listOf("1/x", "x²", "xʸ", "%"),
        listOf("⌫", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("±", "0", ".", "=")
    )
    val keys = if (numberBase == NumberBase.DEC) decimalKeys else programmerKeys

    if (complexPalette) {
        AlertDialog(onDismissRequest = { complexPalette = false }, title = { Text("Nombres complexes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (numericDomain == NumericDomain.REAL) {
                        Text("Activez le domaine CPLX avec l’indicateur pour calculer en complexes.")
                    }
                    listOf("ⅈ", "CPLX(", "POLAR(", "RE(", "IM(", "ARG(", "CONJ(", "ABS(", "UNITYROOTS(", "NROOTS(", "POLYROOTS(").chunked(3).forEach { row ->
                            Row { row.forEach { token ->
                                TextButton(modifier = Modifier.testTag("calculator-complex-insert-${token.removeSuffix("(")}"), onClick = {
                                    complexPalette = false
                                    if (prepareCursorEditing()) {
                                        val position = cursor.coerceIn(0, expression.length)
                                        val prefix = expression.substring(0, position)
                                        val suffix = expression.substring(position)
                                        val before = if (endsWithOperand(prefix)) "×" else ""
                                        val after = if (token == "ⅈ" && startsOperand(suffix)) "×" else ""
                                        val nativeToken = if (token.endsWith("(") &&
                                            personalLibrary.findByName(token.dropLast(1)) != null) "CSP.$token" else token
                                        val guided = when (token) {
                                            "CPLX(", "POLAR(", "NROOTS(" -> nativeToken + ",)"
                                            "POLYROOTS(" -> nativeToken + "LIST(,))"
                                            "ⅈ" -> nativeToken
                                            else -> nativeToken + ")"
                                        }
                                        expression = prefix + before + guided + after + suffix
                                        cursor = position + before.length + nativeToken.length + if (token == "POLYROOTS(") 5 else 0
                                    }
                                }) { Text(token) }
                            } }
                    }
                }
            }, confirmButton = { TextButton(onClick = { complexPalette = false }) { Text("Fermer") } })
    }
    val detailValue = (retainedCalculation?.value as? CalculatorValue.Complex)?.value ?: previewComplex
        ?: shownDecimalResult?.takeIf { numericDomain == NumericDomain.CPLX && booleanResult == null && listResult == null }
            ?.let { com.example.calcstudiopro.domain.ComplexNumber(it, 0.0) }
    if (complexDetails && detailValue != null) {
        val z = detailValue
        val transferToPlan = LocalComplexTransfer.current
        AlertDialog(onDismissRequest = { complexDetails = false }, title = { Text("Détail du résultat") },
            text = {
                Column {
                        TextButton(onClick = {
                            complexForm = ComplexForm.entries[(complexForm.ordinal + 1) % ComplexForm.entries.size]
                            complexPreferences.edit().putString("form", complexForm.name).apply()
                        }) { Text("Forme · ${complexForm.name} ↻") }
                        ComplexForm.entries.forEach { form ->
                            Text("${form.name} · ${complexDisplay(z, form, angleUnit)}")
                        }
                        Text("Re = ${z.re} · Im = ${z.im} · |z| = ${runCatching { z.magnitude().toString() }.getOrDefault("hors limites")}")
                        Text("Argument · " + if (z.isZero) "indéfini" else angleUnit.fromRadians(z.argument()).toString() +
                            if (angleUnit == AngleUnit.DEGREES) "°" else " rad")
                        Row {
                            TextButton(onClick = { complexDetails = false; transferToPlan(listOf(z), "Résultat calculatrice") }) { Text("Plan") }
                            TextButton(onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Complexe", complexCanonical(z)))
                                complexDetails = false
                            }) { Text("Copier") }
                            TextButton(onClick = {
                                numericDomain = NumericDomain.CPLX
                                complexPreferences.edit().putBoolean("enabled", true).apply()
                                retainedCalculation = null
                                expression = complexCanonical(z)
                                cursor = expression.length
                                completedDecimalResult = null
                                completedIntegerResult = null
                                complexDetails = false
                            }) { Text("Éditer") }
                        }
                }
            }, confirmButton = { TextButton(onClick = { complexDetails = false }) { Text("Fermer") } })
    }
    pendingComplexRecall?.let { value ->
        AlertDialog(onDismissRequest = { pendingComplexRecall = null },
            title = { Text("Passer en CPLX ?") },
            text = { Text("Cette valeur contient une composante imaginaire.") },
            confirmButton = { TextButton(onClick = {
                numericDomain = NumericDomain.CPLX
                complexPreferences.edit().putBoolean("enabled", true).apply()
                pendingComplexRecall = null
                panel = null
                insertStoredValue(value)
            }) { Text("Passer en CPLX") } },
            dismissButton = { TextButton(onClick = { pendingComplexRecall = null }) { Text("Annuler") } })
    }

    CalculationProgressDialog(runner) { errorMessage = "Calcul annulé" }

    if (personalLibraryOpen) {
        PersonalFunctionLibrary(
            onClose = { personalLibraryOpen = false }, testStore = functionsStore,
            evaluationContext = personalContext, onInsert = ::insertPersonalFunction,
            onLibraryChanged = { personalLibrary = it; personalChanged = true }
        )
    }

    panel?.let { active ->
        CalculatorMemorySheet(
            panel = active,
            memories = memories,
            current = currentMemoryValue(),
            onDismiss = { panel = null },
            onStore = { letter ->
                val value = currentMemoryValue()
                if (value != null && saveMemories(memories.store(letter, value))) panel = null
            },
            onRecall = { letter ->
                val inserted = memories.values[letter]?.let(::insertStoredValue) ?: false
                if (inserted) panel = null
                inserted
            },
            onChange = { saveMemories(it) }
        )
    }


    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background
    ) { innerPadding ->

        // Conteneur principal
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 2.dp)
        ) {
            val keyHeight = ((maxHeight - 92.dp - 12.dp - 132.dp - 48.dp) / 9)
                .coerceIn(48.dp, 59.dp)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {

            // EN-TÊTE
            Column(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CalcStudioPro",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )

                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("calculator-settings")) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Paramètres",
                            tint = colors.onBackground
                        )
                    }
                }

                BoxWithConstraints(Modifier.fillMaxWidth()) {
                  val indicatorWidth = ((maxWidth - 44.dp * 3 - 2.dp * 6 - 6.dp) / 4)
                      .coerceIn(30.dp, 44.dp)
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    val decimalBase = numberBase == NumberBase.DEC
                    CalculatorIndicator(numericDomain.name, "calculator-complex-mode",
                        enabled = decimalBase, indicatorWidth = 44.dp) {
                        numericDomain = if (numericDomain == NumericDomain.REAL) NumericDomain.CPLX else NumericDomain.REAL
                        complexPreferences.edit().putBoolean("enabled", numericDomain == NumericDomain.CPLX).apply()
                    }
                    CalculatorIndicator(
                        if (isRadians) "RAD" else "DEG",
                        "calculator-angle-toggle",
                        enabled = decimalBase, indicatorWidth = indicatorWidth
                    ) {
                        temporaryPresentation = null
                        isRadians = !isRadians
                        onAngleUnitChange(if (isRadians) AngleUnit.RADIANS else AngleUnit.DEGREES)
                    }
                    CalculatorIndicator(
                        if (isScientific) "SCI" else "NRM",
                        "calculator-number-format-toggle",
                        enabled = decimalBase, indicatorWidth = indicatorWidth
                    ) {
                        isScientific = !isScientific
                        onNotationChange(if (isScientific) CalculatorNotation.SCIENTIFIC else CalculatorNotation.STANDARD)
                    }
                    CalculatorIndicator(
                        if (resultPresentation == ResultPresentation.FRACTION) "FRAC" else "DEC",
                        "calculator-result-presentation-toggle",
                        enabled = decimalBase && settingsLoaded && listResult == null, indicatorWidth = indicatorWidth
                    ) {
                        temporaryPresentation = null
                        errorMessage = null
                        onResultPresentationChange(
                            if (resultPresentation == ResultPresentation.FRACTION) ResultPresentation.DECIMAL
                            else ResultPresentation.FRACTION
                        )
                    }
                    CalculatorIndicator("B${numberBase.radix}", "calculator-base-toggle",
                        enabled = listResult == null, indicatorWidth = indicatorWidth, onClick = ::cycleNumberBase)
                    Spacer(Modifier.weight(1f))
                    CalculatorIndicator("ANS", "calculator-ans", enabled = memories.ans != null) {
                        memories.ans?.let(::insertStoredValue)
                    }
                    CursorArrow(true, ExpressionCursor(expression, cursor).left().offset != cursor,
                        move = { moveCursor(direction = -1) }, jump = { moveCursor(direction = -1, toEnd = true) })
                    CursorArrow(false, ExpressionCursor(expression, cursor).right().offset != cursor,
                        move = { moveCursor(direction = 1) }, jump = { moveCursor(direction = 1, toEnd = true) })
                  }
                }
            }

            // AFFICHAGE DE L'EXPRESSION ET DU RÉSULTAT
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
              val displayHeight = maxHeight
              Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.End) {
                val expressionScroll = rememberScrollState()
                var viewportHeight by remember { mutableIntStateOf(0) }
                val sourcePrefix = when {
                    frozenPair != null && pairSourceBase != numberBase -> "B${pairSourceBase.radix} · "
                    expression.isEmpty() && retainedCalculation != null -> "B${retainedCalculation!!.sourceBase.radix} · "
                    else -> ""
                }
                val visibleExpression = if (expression.isEmpty() && retainedCalculation != null)
                    sourcePrefix + retainedCalculation!!.sourceExpression else sourcePrefix + expression.ifEmpty { "0" }
                val visualCursor = if (expression.isEmpty() && retainedCalculation != null) visibleExpression.length
                    else (sourcePrefix.length + cursor).coerceIn(0, visibleExpression.length)
                var layout by remember(visibleExpression) { mutableStateOf<TextLayoutResult?>(null) }
                LaunchedEffect(layout, visualCursor, viewportHeight, expressionScroll.maxValue) {
                    val measured = layout ?: return@LaunchedEffect
                    if (viewportHeight <= 0 || expressionScroll.maxValue == Int.MAX_VALUE) return@LaunchedEffect
                    val line = measured.getLineForOffset(visualCursor)
                    val top = measured.getLineTop(line).toInt()
                    val bottom = measured.getLineBottom(line).toInt()
                    val scroll = expressionScroll.value
                    val destination = when {
                        top < scroll -> top
                        bottom > scroll + viewportHeight -> {
                            val first = measured.getLineForVerticalPosition((bottom - viewportHeight).toFloat().coerceAtLeast(0f))
                            measured.getLineTop((first + 1).coerceAtMost(line)).toInt()
                        }
                        else -> scroll
                    }
                    expressionScroll.scrollTo(destination.coerceIn(0, expressionScroll.maxValue))
                }
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .testTag("calculator-expression-viewport")
                        .onSizeChanged { viewportHeight = it.height }
                        .verticalScroll(expressionScroll),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Text(
                        text = visibleExpression,
                        modifier = Modifier.fillMaxWidth().testTag("calculator-expression")
                            .pointerInput(visibleExpression, numberBase, angleUnit) {
                                detectTapGestures { point ->
                                    layout?.let { measured ->
                                        moveCursor(target = (measured.getOffsetForPosition(point) - sourcePrefix.length)
                                            .coerceIn(0, expression.length))
                                    }
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                layout?.let { measured ->
                                    val rect = measured.getCursorRect(visualCursor)
                                    val x = rect.left.coerceIn(1.dp.toPx(), (size.width - 1.dp.toPx()).coerceAtLeast(1.dp.toPx()))
                                    drawLine(colors.primary.copy(alpha = 0.25f), Offset(x, rect.top),
                                        Offset(x, rect.bottom), 2.dp.toPx())
                                }
                            },
                        onTextLayout = { layout = it },
                        style = TextStyle(
                            fontSize = 22.sp, lineHeight = 28.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = true)
                        ),
                        color = colors.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth().testTag("calculator-result-viewport")
                ) {
                    val representation = retainedCalculation?.let { representInBase(it.value, numberBase) }
                    val displayedBoolean = if (numberBase == NumberBase.DEC) {
                        if (retainedCalculation != null) retainedCalculation?.boolean
                        else if (decimalResultOverride == null) booleanResult else null
                    } else null
                    val resultText = if (listResult != null) {
                        listPreview(listResult)
                    } else if (numberBase == NumberBase.DEC && (retainedCalculation?.value as? CalculatorValue.Complex)?.value != null) {
                        complexDisplay((retainedCalculation!!.value as CalculatorValue.Complex).value, complexForm, angleUnit)
                    } else if (numberBase == NumberBase.DEC && previewComplex != null) {
                        complexDisplay(previewComplex, complexForm, angleUnit)
                    } else if (displayedBoolean != null) {
                        if (displayedBoolean) "TRUE" else "FALSE"
                    } else if (retainedCalculation?.value is CalculatorValue.Integer && numberBase == NumberBase.DEC) {
                        val value = (retainedCalculation!!.value as CalculatorValue.Integer).value
                        when {
                            preferFraction -> "$value/1"
                            isScientific -> formatEngineeringInteger(value)
                            else -> value.toString()
                        }
                    } else if (numberBase == NumberBase.DEC) {
                        displayedFraction?.let(::formatFraction)
                            ?: shownDecimalResult?.let {
                                if (isScientific) formatEngineeringResult(it) else formatResult(it)
                            }
                    } else {
                        when (representation) {
                            is BaseRepresentation.Exact -> representation.text
                            is BaseRepresentation.Partial -> representation.text
                            BaseRepresentation.Capacity -> ""
                            null -> currentDisplayedIntegerResult()?.let { formatProgrammerResultForDisplay(it, numberBase) }
                        }
                    } ?: ""

                    val availableWidth = maxWidth.value
                    val calculatedSize = if (resultText.isEmpty()) {
                        32f
                    } else {
                        (availableWidth / (resultText.length * 0.62f))
                            .coerceIn(15f, 32f)
                    }

                    val resultWidth = maxWidth
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = displayHeight * 0.48f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.End
                    ) {
                        if (pairResult != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                            ) {
                                listOf("Q" to EuclideanComponent.QUOTIENT, "R" to EuclideanComponent.REMAINDER).forEach { (label, component) ->
                                    val value = pairResult.resolve(component)
                                    val formatted = if (numberBase == NumberBase.DEC) {
                                        when {
                                            preferFraction -> "$value/1"
                                            isScientific -> formatEngineeringInteger(value)
                                            else -> value.toString()
                                        }
                                    } else formatProgrammerResultForDisplay(value, numberBase)
                                    Surface(
                                        modifier = Modifier.testTag("calculator-pair-$label")
                                            .clickable { selectPairValue(value) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.secondaryContainer
                                    ) {
                                        Text("$label = $formatted", Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            color = colors.onSecondaryContainer, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Text("Q par défaut · Touchez Q ou R pour sélectionner", fontSize = 12.sp, color = colors.onSurfaceVariant)
                        } else if (resultText.isNotEmpty()) Box(
                            modifier = Modifier.fillMaxWidth().testTag("calculator-result-scroll")
                                .horizontalScroll(rememberScrollState()).padding(end = 4.dp, bottom = 3.dp, top = 2.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = resultText,
                                    modifier = Modifier.widthIn(min = resultWidth).padding(horizontal = 3.dp, vertical = 2.dp).testTag("calculator-result")
                                    .clickable(enabled = listResult != null || numericDomain == NumericDomain.CPLX && detailValue != null) {
                                        if (listResult != null) showList = true else complexDetails = true
                                    },
                                fontSize = calculatedSize.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = true)),
                                color = colors.onBackground,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (representation == BaseRepresentation.Capacity) {
                            Text(
                                "Dépassement de capacité",
                                Modifier.testTag("calculator-representation-error"),
                                fontSize = 14.sp, lineHeight = 20.sp, color = colors.error
                            )
                        } else if (representation is BaseRepresentation.Partial) {
                            Text(
                                "Partie entière affichée",
                                Modifier.testTag("calculator-representation-partial"),
                                fontSize = 12.sp, color = colors.onSurfaceVariant
                            )
                        }
                        if (numberBase == NumberBase.DEC && numericDomain == NumericDomain.REAL &&
                            listResult == null && displayedBoolean == null && shownDecimalResult != null) {
                            val transfer = LocalComplexTransfer.current
                            val value = shownDecimalResult!!
                            TextButton(onClick = { transfer(listOf(com.example.calcstudiopro.domain.ComplexNumber(value, 0.0)), "Résultat calculatrice") }) {
                                Text("Vers le plan")
                            }
                        }
                        val statusSignature = if (numberBase == NumberBase.DEC && retainedCalculation == null)
                            contextualSignature(expression, cursor, personalLibrary) else null
                        errorMessage?.let { message ->
                            Text(
                                text = message,
                                modifier = Modifier.fillMaxWidth().testTag("calculator-error"),
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = colors.error,
                                fontWeight = FontWeight.Medium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End
                            )
                        } ?: statusSignature?.let { signature ->
                            Text(signature, Modifier.fillMaxWidth().testTag("calculator-signature"),
                                fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                }
              }
            }

            // CLAVIER
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                keys.forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEachIndexed { colIndex, key ->
                            run {
                                val displayKey = when {
                                    numberBase != NumberBase.DEC && key == "Log" -> "LSh"
                                    key == "STO/RCL" -> "STO"
                                    else -> key
                                }
                                val isEquals = key == "="
                                val isOperator = displayKey in listOf(
                                    "÷", "×", "−", "+", "AND", "OR", "XOR", "NOT", "LSh", "RSh"
                                )
                                val isFunction = rowIndex < 4 || key == "⌫"
                                val isShift = key == "Shift"
                                val incompatibleWithList = listResult != null &&
                                    (key == "STO/RCL" && !isShiftActive || completedListResult && cursor == expression.length &&
                                        key in setOf("+", "−", "×", "÷", "1/x", "x²", "xʸ", "%"))
                                val isEnabled = !incompatibleWithList && (key !in setOf("FUNC", "CPLX") || numberBase == NumberBase.DEC) && calculatorKeyEnabled(
                                    key, numberBase, isShiftActive,
                                    key == "." && isShiftActive && canInsertPowArgumentSeparator(expression.take(cursor))
                                )
                                val secondaryLabel = when {
                                    key == "STO/RCL" -> "RCL"
                                    numberBase == NumberBase.HEX && key in HEX_LETTER_LABELS -> HEX_LETTER_LABELS[key]
                                    numberBase != NumberBase.DEC && key == "Log" -> "RSh"
                                    key == "ln" -> "eˣ"
                                    key == "Log" -> "10ˣ"
                                    key == "π" -> "e"
                                    key == "Sin" -> "sin⁻¹"
                                    key == "Cos" -> "cos⁻¹"
                                    key == "Tan" -> "tan⁻¹"
                                    key == "." -> ","
                                    key == "x²" -> "√"
                                    key == "xʸ" -> "pow"
                                    key == "×" -> "x!"
                                    key == "÷" -> "Q/R"
                                    key == "%" -> "‰"
                                    key == "=" && numberBase == NumberBase.DEC -> "≈"
                                    else -> null
                                }
                                val backgroundColor = when {
                                    key == "FUNC" -> lerp(Color(0xFF20B8B4), colors.surface, 0.45f)
                                    !isEnabled -> lerp(colors.surface, colors.outline, 0.20f)
                                    isEquals -> colors.primary
                                    isShift && isShiftActive -> Color(0xFFD7A923)
                                    isShift -> Color(0xFFF4CF63)
                                    key == "AC" -> Color(0xFFD95757)
                                    key == "⌫" -> Color(0xFFE9953B)
                                    key == "MODE" -> Color(0xFF65A87A)
                                    isFunction || isOperator -> colors.surfaceVariant
                                    else -> colors.surface
                                }
                                val textColor = when {
                                    key == "FUNC" -> if (backgroundColor.luminance() > 0.4f) Color(0xFF123E40) else Color.White
                                    !isEnabled -> colors.onSurfaceVariant
                                    isEquals -> colors.onPrimary
                                    isShift -> Color(0xFF342600)
                                    key == "AC" -> Color.White
                                    key == "⌫" -> Color(0xFF382000)
                                    key == "MODE" -> Color(0xFF102B18)
                                    isFunction || isOperator -> colors.primary
                                    else -> colors.onSurface
                                }
                                val actionKey = if (numberBase != NumberBase.DEC && key == "Log" && isShiftActive) {
                                    "RSh"
                                } else if (key == "STO/RCL") {
                                    "STO/RCL"
                                } else {
                                    displayKey
                                }
                                val interactionSource = remember(key) { MutableInteractionSource() }
                                val pressed by interactionSource.collectIsPressedAsState()
                                val secondarySelected = isShiftActive && secondaryLabel != null && isEnabled
                                val labelSizes = calculatorLabelSizes(displayKey, secondarySelected)

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(keyHeight)
                                        .offset(y = if (pressed) 2.dp else 0.dp)
                                        .clickable(interactionSource = interactionSource, indication = null, enabled = isEnabled) { onKey(actionKey) }
                                        .semantics {
                                            if (secondaryLabel != null && isEnabled) {
                                                stateDescription = "Fonction sélectionnée : ${if (secondarySelected) secondaryLabel else displayKey}"
                                            }
                                        }
                                        .testTag(if (isShift) {
                                            "calculator-shift-${if (isShiftActive) "active" else "inactive"}"
                                        } else {
                                            "calculator-key-${if (key == "STO/RCL") key else displayKey}"
                                        }),
                                    shape = RoundedCornerShape(22.dp),
                                    color = backgroundColor,
                                    border = BorderStroke(1.dp, colors.outline.copy(alpha = if (!isEnabled || pressed) 0.35f else 0.75f)),
                                    shadowElevation = when {
                                        pressed || (isShift && isShiftActive) -> 1.dp
                                        else -> 8.dp
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (secondaryLabel != null) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = secondaryLabel,
                                                    fontSize = labelSizes.secondary.sp,
                                                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                                    fontWeight = if (secondarySelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (secondarySelected || !isEnabled) textColor else lerp(backgroundColor, textColor, 0.78f)
                                                )
                                                Text(
                                                    text = displayKey,
                                                    fontSize = labelSizes.primary.sp,
                                                    style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                                    fontWeight = if (secondarySelected) FontWeight.Medium else FontWeight.SemiBold,
                                                    color = if (secondarySelected) lerp(backgroundColor, textColor, 0.78f) else textColor
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = displayKey,
                                                fontSize = if (displayKey.length > 1) 16.sp else 22.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = textColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
