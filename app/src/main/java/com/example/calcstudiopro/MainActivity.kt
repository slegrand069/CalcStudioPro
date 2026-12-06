package com.example.calcstudiopro

import android.os.Bundle
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.NumberBase
import com.example.calcstudiopro.domain.ProgrammerCalculatorEngine
import com.example.calcstudiopro.domain.ProgrammerExpressionConverter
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
                    factory = remember { ConverterViewModel.Factory(historyRepository) }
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
                val appSettings by settingsViewModel.state.collectAsState()
                val currentBackStackEntry by navController.currentBackStackEntryAsState()
                var isModeSelectorVisible by remember { mutableStateOf(false) }
                var nextCalculatorInputId by remember { mutableLongStateOf(0L) }
                var pendingCalculatorInput by remember { mutableStateOf<CalculatorInputRequest?>(null) }
                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(navController = navController, startDestination = "calculator") {
                        financeDestinations(navController, financeViewModel) { isModeSelectorVisible = true }
                        composable("calculator") {
                            CalculatorScreen(
                                onOpenSettings = { navController.navigate("settings") },
                                onOpenModeSelector = { isModeSelectorVisible = true },
                                onCalculationValidated = historyViewModel::recordScientificCalculation,
                                recalledInput = pendingCalculatorInput,
                                onRecalledInputConsumed = { pendingCalculatorInput = null },
                                initialAngleUnit = appSettings.settings.angleUnit,
                                initialNotation = appSettings.settings.notation,
                                continuedFractionSettings = appSettings.settings.continuedFractions,
                                resultPresentation = appSettings.settings.continuedFractions.resultPresentation,
                                settingsLoaded = !appSettings.isLoading,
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
                                onBack = { navController.popBackStack() },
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
                                if (mode.route == "finance" && activeModeRoute(currentRoute) == "finance") {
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

@Composable
fun CalculatorScreen(
    onOpenSettings: () -> Unit = {},
    onOpenModeSelector: () -> Unit = {},
    onCalculationValidated: (expression: String, displayResult: String, value: Double) -> Unit = { _, _, _ -> },
    recalledInput: CalculatorInputRequest? = null,
    onRecalledInputConsumed: () -> Unit = {},
    initialAngleUnit: AngleUnit = AngleUnit.DEGREES,
    initialNotation: CalculatorNotation = CalculatorNotation.STANDARD,
    continuedFractionSettings: ContinuedFractionSettings = ContinuedFractionSettings(),
    resultPresentation: ResultPresentation = ResultPresentation.FRACTION,
    settingsLoaded: Boolean = true,
    onAngleUnitChange: (AngleUnit) -> Unit = {},
    onNotationChange: (CalculatorNotation) -> Unit = {},
    onResultPresentationChange: (ResultPresentation) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val engine = remember { CalculatorEngine() }
    val programmerEngine = remember { ProgrammerCalculatorEngine() }
    val expressionConverter = remember { ProgrammerExpressionConverter() }
    val continuedFractionApproximator = remember { ContinuedFractionApproximator() }
    var expression by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var numberBase by remember { mutableStateOf(NumberBase.DEC) }
    var completedDecimalResult by remember { mutableStateOf<Double?>(null) }
    var completedIntegerResult by remember { mutableStateOf<Long?>(null) }
    var decimalResultOverride by remember { mutableStateOf<Double?>(null) }
    var integerResultOverride by remember { mutableStateOf<Long?>(null) }
    var displayedFraction by remember { mutableStateOf<ApproximationResult.Success?>(null) }
    var isShiftActive by remember { mutableStateOf(false) }
    var isRadians by rememberSaveable { mutableStateOf(initialAngleUnit == AngleUnit.RADIANS) }
    var isScientific by rememberSaveable { mutableStateOf(initialNotation == CalculatorNotation.SCIENTIFIC) }
    var memoryValue by remember { mutableDoubleStateOf(0.0) }
    var memoryIntegerValue by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(recalledInput?.id) {
        val request = recalledInput ?: return@LaunchedEffect
        expression = request.expression
        errorMessage = null
        completedDecimalResult = null
        completedIntegerResult = null
        decimalResultOverride = null
        integerResultOverride = null
        displayedFraction = null
        onRecalledInputConsumed()
    }

    LaunchedEffect(initialAngleUnit, initialNotation) {
        isRadians = initialAngleUnit == AngleUnit.RADIANS
        isScientific = initialNotation == CalculatorNotation.SCIENTIFIC
    }

    LaunchedEffect(resultPresentation) {
        if (resultPresentation == ResultPresentation.DECIMAL) displayedFraction = null
    }

    val angleUnit = if (isRadians) AngleUnit.RADIANS else AngleUnit.DEGREES

    val decimalResult = remember(expression, angleUnit, numberBase) {
        if (numberBase != NumberBase.DEC || expression.isBlank()) null
        else runCatching {
            engine.evaluate(expression, angleUnit)
        }.getOrNull()
    }
    val integerResult = remember(expression, numberBase) {
        if (numberBase == NumberBase.DEC || expression.isBlank()) null
        else runCatching {
            programmerEngine.evaluate(expression, numberBase)
        }.getOrNull()
    }


    fun formatExpressionNumber(number: Double): String {
        return BigDecimal.valueOf(number)
            .setScale(10, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    fun decimalToInteger(number: Double): Long = try {
        BigDecimal.valueOf(number).toBigInteger().longValueExact()
    } catch (_: ArithmeticException) {
        throw ArithmeticException("Overflow")
    }

    fun currentDisplayedDecimalResult(): Double? = decimalResultOverride ?: decimalResult

    fun currentDisplayedIntegerResult(): Long? = integerResultOverride ?: integerResult

    fun cycleNumberBase() {
        displayedFraction = null
        val nextBase = when (numberBase) {
            NumberBase.DEC -> NumberBase.BIN
            NumberBase.BIN -> NumberBase.OCT
            NumberBase.OCT -> NumberBase.HEX
            NumberBase.HEX -> NumberBase.DEC
        }
        val wasCompleted = completedDecimalResult != null || completedIntegerResult != null

        try {
            val convertedExpression = expressionConverter.convert(expression, numberBase, nextBase)
            val sourceDecimal = if (numberBase == NumberBase.DEC) currentDisplayedDecimalResult() else null
            val sourceInteger = if (numberBase == NumberBase.DEC) null else currentDisplayedIntegerResult()
            val convertedInteger = when {
                nextBase == NumberBase.DEC -> null
                sourceInteger != null -> sourceInteger
                sourceDecimal != null -> decimalToInteger(sourceDecimal)
                else -> null
            }
            val convertedDecimal = when {
                nextBase != NumberBase.DEC -> null
                sourceInteger != null -> sourceInteger.toDouble()
                else -> null
            }

            expression = convertedExpression
            numberBase = nextBase
            integerResultOverride = convertedInteger
            decimalResultOverride = convertedDecimal
            completedIntegerResult = if (wasCompleted && nextBase != NumberBase.DEC) convertedInteger else null
            completedDecimalResult = if (wasCompleted && nextBase == NumberBase.DEC) convertedDecimal else null
            errorMessage = null
        } catch (error: ArithmeticException) {
            errorMessage = if (error.message == "Overflow") "Overflow" else "Erreur de calcul"
        } catch (_: IllegalArgumentException) {
            errorMessage = "Syntaxe incorrecte"
        }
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
                        expression[previousIndex] in listOf('+', '−', '×', '÷', '('))

        expression = if (hasUnaryMinus) {
            expression.removeRange(signIndex, signIndex + 1)
        } else {
            expression.substring(0, start) + "−" + expression.substring(start)
        }
    }


    fun endsWithOperand(value: String): Boolean = value.lastOrNull()?.let { character ->
        numberBase.accepts(character.uppercaseChar()) ||
            (numberBase == NumberBase.DEC && character in listOf('π', 'e', '%')) ||
            character in listOf(')', '!')
    } == true

    fun appendExpressionToken(token: String) {
        if (endsWithOperand(expression)) {
            expression += "×"
        }
        expression += token
    }

    fun canInsertPowArgumentSeparator(value: String): Boolean {
        data class FunctionFrame(val name: String?, var hasSeparator: Boolean = false)

        val frames = mutableListOf<FunctionFrame>()
        value.forEachIndexed { index, character ->
            when (character) {
                '(' -> {
                    var nameStart = index
                    while (nameStart > 0 && value[nameStart - 1].isLetter()) {
                        nameStart--
                    }
                    val name = value.substring(nameStart, index)
                        .takeIf { it.isNotEmpty() }
                        ?.lowercase()
                    frames += FunctionFrame(name)
                }

                ')' -> if (frames.isNotEmpty()) frames.removeAt(frames.lastIndex)
                ',' -> frames.lastOrNull()?.hasSeparator = true
            }
        }

        val activeFunction = frames.lastOrNull() ?: return false
        return activeFunction.name == "pow" &&
            !activeFunction.hasSeparator && endsWithOperand(value)
    }

    fun onKey(key: String) {
        val isDisplayShift = key == "LSh" || key == "RSh"
        if (key != "=" && key != "Shift") displayedFraction = null
        if (!isDisplayShift && key != "=" && key != "Shift") {
            val previousDecimal = completedDecimalResult
            val previousInteger = completedIntegerResult
            if (previousDecimal != null || previousInteger != null) {
                val continuesFromResult = key in setOf("+", "−", "×", "÷", "1/x", "x!") ||
                    (key == "x²" && !isShiftActive)
                expression = if (!continuesFromResult) {
                    ""
                } else if (numberBase == NumberBase.DEC && previousDecimal != null) {
                    formatExpressionNumber(previousDecimal)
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

            "STO/RCL" -> {
                if (isShiftActive) {
                    // RCL : rappeler la mémoire dans l'expression
                    val recalledValue = if (numberBase == NumberBase.DEC) {
                        formatExpressionNumber(memoryValue)
                    } else {
                        formatProgrammerResult(memoryIntegerValue ?: memoryValue.toLong(), numberBase)
                    }
                    appendExpressionToken(recalledValue)
                    isShiftActive = false
                } else {
                    // STO : mémoriser le résultat courant
                    if (numberBase == NumberBase.DEC && expression.isNotBlank() && decimalResult != null) {
                        memoryValue = decimalResult
                        memoryIntegerValue = null
                        completedDecimalResult = decimalResult
                        completedIntegerResult = null
                    } else if (numberBase != NumberBase.DEC && expression.isNotBlank() && integerResult != null) {
                        memoryIntegerValue = integerResult
                        memoryValue = integerResult.toDouble()
                        completedIntegerResult = integerResult
                        completedDecimalResult = null
                    }
                }
            }

            "CLM" -> {
                // Effacer la mémoire
                memoryValue = 0.0
                memoryIntegerValue = null
            }

            "Shift" -> {
                isShiftActive = !isShiftActive
            }

            "STO/RCL", "CLM" -> Unit
            "MODE" -> onOpenModeSelector()

            "±" -> toggleSign()

            "%" -> {
                if (numberBase != NumberBase.DEC) return
                val last = expression.lastOrNull()
                if (last?.isDigit() == true || last == ')' || last == '%') {
                    expression += "%"
                }
            }


            "x²" -> {
                if (isShiftActive) {
                    if (numberBase == NumberBase.DEC) {
                        appendExpressionToken("sqrt(")
                        isShiftActive = false
                    }
                } else {
                    val last = expression.lastOrNull()

                    if (last?.let { numberBase.accepts(it.uppercaseChar()) } == true || last == ')' || last == '%') {
                        expression += "^2"
                    }
                }
            }

            "xʸ" -> {
                if (isShiftActive) {
                    appendExpressionToken("pow(")
                    isShiftActive = false
                } else {
                    val last = expression.lastOrNull()
                    if (last?.let { numberBase.accepts(it.uppercaseChar()) } == true || last == ')' || last == '%') {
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
                    if (resultPresentation == ResultPresentation.DECIMAL) {
                        displayedFraction = null
                        isShiftActive = false
                        errorMessage = null
                        return
                    }

                    if (displayedFraction != null) {
                        displayedFraction = null
                        isShiftActive = false
                        errorMessage = null
                        return
                    }

                    val numericResult = currentDisplayedDecimalResult()
                        ?.takeIf { it.isFinite() }
                        ?: return
                    when (val approximation = continuedFractionApproximator.approximate(
                        numericResult,
                        continuedFractionSettings
                    )) {
                        is ApproximationResult.Success -> {
                            displayedFraction = approximation
                            errorMessage = null
                        }

                        is ApproximationResult.Failure -> {
                            displayedFraction = null
                            errorMessage = "Aucune fraction conforme aux limites"
                        }
                    }
                    isShiftActive = false
                    return
                }

                displayedFraction = null
                decimalResultOverride = null
                integerResultOverride = null

                if (expression.isNotBlank()) {
                    try {
                        if (numberBase == NumberBase.DEC) {
                            val sourceExpression = expression
                            val validatedResult = engine.evaluate(sourceExpression, angleUnit)
                            completedDecimalResult = validatedResult
                            completedIntegerResult = null
                            val displayResult = if (isScientific) {
                                formatEngineeringResult(validatedResult)
                            } else {
                                formatResult(validatedResult)
                            }
                            onCalculationValidated(sourceExpression, displayResult, validatedResult)
                        } else {
                            completedIntegerResult = programmerEngine.evaluate(expression, numberBase)
                            completedDecimalResult = null
                        }
                        errorMessage = null

                    } catch (e: ArithmeticException) {
                        completedDecimalResult = null
                        completedIntegerResult = null
                        errorMessage = if (e.message == "Overflow") "Overflow" else "Erreur de calcul"
                    } catch (e: IllegalArgumentException) {
                        completedDecimalResult = null
                        completedIntegerResult = null
                        errorMessage = when (e.message) {
                            "Division par zéro" -> "Division par zéro impossible"
                            else -> "Syntaxe incorrecte"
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


    val decimalKeys = listOf(
        listOf("Shift", "STO/RCL", "CLM", "MODE"),
        listOf("AC", "ln", "Log", "x!"),
        listOf("π", "Sin", "Cos", "Tan"),
        listOf("1/x", "x²", "xʸ", "%"),
        listOf("⌫", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("±", "0", ".", "=")
    )
    val programmerKeys = listOf(
        listOf("Shift", "STO/RCL", "CLM", "MODE"),
        listOf("AC", "ln", "Log", "x!"),
        listOf("AND", "OR", "XOR", "NOT"),
        listOf("1/x", "x²", "xʸ", "%"),
        listOf("⌫", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("±", "0", ".", "=")
    )
    val keys = if (numberBase == NumberBase.DEC) decimalKeys else programmerKeys


    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background
    ) { innerPadding ->

        // Conteneur principal
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // EN-TÊTE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CalcStudio",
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (numberBase == NumberBase.DEC) {
                        Text(
                            text = if (isRadians) "RAD" else "DEG",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            modifier = Modifier
                                .background(
                                    colors.primary.copy(alpha = 0.12f),
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable {
                                    isRadians = !isRadians
                                    onAngleUnitChange(if (isRadians) AngleUnit.RADIANS else AngleUnit.DEGREES)
                                }
                                .testTag("calculator-angle-toggle")
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )

                        Text(
                            text = if (isScientific) "SCI" else "NRM",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            modifier = Modifier
                                .background(
                                    colors.primary.copy(alpha = 0.12f),
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable {
                                    isScientific = !isScientific
                                    onNotationChange(
                                        if (isScientific) CalculatorNotation.SCIENTIFIC else CalculatorNotation.STANDARD
                                    )
                                }
                                .testTag("calculator-number-format-toggle")
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )

                        Text(
                            text = if (resultPresentation == ResultPresentation.FRACTION) "FRAC" else "DEC",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            modifier = Modifier
                                .background(colors.primary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                                .clickable {
                                    onResultPresentationChange(if (resultPresentation == ResultPresentation.FRACTION) ResultPresentation.DECIMAL else ResultPresentation.FRACTION)
                                }
                                .testTag("calculator-result-presentation-toggle")
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }

                    Text(
                        text = numberBase.label,
                        modifier = Modifier
                            .background(
                                colors.primary.copy(alpha = 0.12f),
                                RoundedCornerShape(4.dp)
                            )
                            .clickable { cycleNumberBase() }
                            .testTag("calculator-base-toggle")
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary
                    )
                }
            }

            // AFFICHAGE DE L'EXPRESSION ET DU RÉSULTAT
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = expression.ifEmpty { "0" },
                    modifier = Modifier.testTag("calculator-expression"),
                    fontSize = 22.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 2
                )

                Spacer(modifier = Modifier.height(6.dp))

                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    val resultText = if (numberBase == NumberBase.DEC) {
                        displayedFraction
                            ?.takeIf { resultPresentation == ResultPresentation.FRACTION }
                            ?.let(::formatFraction)
                            ?: currentDisplayedDecimalResult()?.let {
                                if (isScientific) formatEngineeringResult(it) else formatResult(it)
                            }
                    } else {
                        currentDisplayedIntegerResult()?.let { formatProgrammerResultForDisplay(it, numberBase) }
                    } ?: ""

                    val availableWidth = maxWidth.value
                    val calculatedSize = if (resultText.isEmpty()) {
                        32f
                    } else {
                        (availableWidth / (resultText.length * 0.62f))
                            .coerceIn(15f, 32f)
                    }

                    Text(
                        text = resultText,
                        modifier = Modifier
                            .testTag("calculator-result")
                            .then(if (numberBase == NumberBase.DEC) Modifier else Modifier.horizontalScroll(rememberScrollState())),
                        fontSize = calculatedSize.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        modifier = Modifier.fillMaxWidth().testTag("calculator-error"),
                        fontSize = 14.sp,
                        color = colors.error,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        softWrap = true
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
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
                                val isNumber = key.length == 1 && key[0].isDigit()
                                val isEnabled = when {
                                    numberBase != NumberBase.DEC && key in listOf("1/x", "%") -> false
                                    numberBase != NumberBase.DEC && key == "x²" && isShiftActive -> false
                                    numberBase != NumberBase.DEC && key == "ln" -> false
                                    numberBase != NumberBase.DEC && key == "." ->
                                        isShiftActive && canInsertPowArgumentSeparator(expression)
                                    numberBase != NumberBase.DEC && isNumber -> numberBase.accepts(key[0])
                                    else -> true
                                }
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
                                    key == "xʸ" && numberBase != NumberBase.DEC -> "pow"
                                    key == "xʸ" -> "pow"
                                    key == "=" -> "≈"
                                    else -> null
                                }
                                val backgroundColor = when {
                                    isEquals -> colors.primary
                                    isShift && isShiftActive -> Color(0xFFD7A923)
                                    isShift -> Color(0xFFF4CF63)
                                    key == "AC" -> Color(0xFFD95757)
                                    key == "⌫" -> Color(0xFFE9953B)
                                    key == "MODE" -> Color(0xFF65A87A)
                                    !isEnabled -> colors.surfaceVariant.copy(alpha = 0.45f)
                                    isFunction || isOperator -> colors.surfaceVariant
                                    else -> colors.surface
                                }
                                val textColor = when {
                                    isEquals -> colors.onPrimary
                                    isShift -> Color(0xFF342600)
                                    key == "AC" -> Color.White
                                    key == "⌫" -> Color(0xFF382000)
                                    key == "MODE" -> Color(0xFF102B18)
                                    !isEnabled -> colors.onSurface.copy(alpha = 0.38f)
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

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(59.dp)
                                        .offset(y = if (pressed) 2.dp else 0.dp)
                                        .clickable(interactionSource = interactionSource, indication = null, enabled = isEnabled) { onKey(actionKey) }
                                        .testTag(if (isShift) {
                                            "calculator-shift-${if (isShiftActive) "active" else "inactive"}"
                                        } else {
                                            "calculator-key-${if (key == "STO/RCL") key else displayKey}"
                                        }),
                                    shape = RoundedCornerShape(22.dp),
                                    color = backgroundColor,
                                    border = BorderStroke(1.dp, colors.outline.copy(alpha = if (pressed) 0.35f else 0.75f)),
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
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = textColor.copy(alpha = 0.75f)
                                                )
                                                Text(
                                                    text = displayKey,
                                                    fontSize = if (displayKey.length > 1) 16.sp else 22.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = textColor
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
