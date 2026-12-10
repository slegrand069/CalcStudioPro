package com.example.calcstudiopro.finance.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.example.calcstudiopro.finance.FinanceFamily
import com.example.calcstudiopro.finance.FinanceRecall
import com.example.calcstudiopro.finance.FinanceSettings
import com.example.calcstudiopro.finance.FinanceViewModel
import com.example.calcstudiopro.finance.recallFinanceEntry
import com.example.calcstudiopro.finance.interest.InterestOptions
import com.example.calcstudiopro.finance.interest.interestTool

internal fun NavGraphBuilder.financeDestinations(
    navController: NavHostController,
    viewModel: FinanceViewModel,
    educationByTool: Map<String, Map<FinanceEducationTopic, List<FinanceEducationBlock>>> = emptyMap(),
    onMode: () -> Unit
) {
    val back: () -> Unit = { navController.popBackStack() }
    val interestRoute = "finance/family/${FinanceFamily.INTEREST.id}"
    val openTool: (String) -> Unit = {
        navController.navigate(if (it == interestTool.id) interestRoute else "finance/tool/$it")
    }

    composable("finance") {
        FinanceHomeScreen(
            onMode = onMode,
            onBack = back,
            onFamily = { navController.navigate("finance/family/${it.id}") },
            onSettings = { navController.navigate("finance/settings") },
            onHistory = { navController.navigate("finance/history") }
        )
    }

    composable("finance/family/{familyId}") { entry ->
        val family = FinanceFamily.entries.firstOrNull { it.id == entry.arguments?.getString("familyId") }
        if (family == FinanceFamily.INTEREST) {
            InterestToolScreen(
                viewModel, onMode, back,
                onTable = { navController.navigate("$interestRoute/table") },
                onGraph = { navController.navigate("$interestRoute/graph") },
                onUnderstand = { navController.navigate("$interestRoute/understand") }
            )
        } else FinanceFamilyScreen(family, viewModel.tools.values.filter { it.family == family }, onMode, back, openTool)
    }

    composable("$interestRoute/table") { InterestTableRoute(viewModel, onMode, back) }
    composable("$interestRoute/graph") { InterestGraphRoute(viewModel, onMode, back) }
    composable("$interestRoute/understand") {
        val state by viewModel.state.collectAsState()
        val option = InterestOptions.read(viewModel.sessions.state(interestTool).options)
        FinanceEducationScreen(interestEducation(option), state.saved?.settings ?: FinanceSettings(), onMode, back) {
            it.load(interestTool, viewModel.sessions) != null
        }
    }

    composable("finance/settings") {
        val state by viewModel.state.collectAsState()
        FinanceSettingsScreen(state, onMode, back, viewModel::saveSettings, { viewModel.notify(null) })
    }

    composable("finance/history") {
        val state by viewModel.state.collectAsState()
        FinanceHistoryScreen(
            state, onMode, back, viewModel::clearHistory,
            onOpen = { navController.navigate("finance/history/$it") },
            onDismissMessage = { viewModel.notify(null) }
        )
    }

    composable("finance/history/{entryId}") { entry ->
        val state by viewModel.state.collectAsState()
        val id = entry.arguments?.getString("entryId")
        val record = state.saved?.history?.firstOrNull { it.id == id }
        FinanceHistoryDetails(
            record, state, onMode, back,
            onDelete = { record?.let { viewModel.delete(it.id) } },
            onRecall = {
                if (record != null) {
                    when (val recalled = recallFinanceEntry(record, viewModel.tools, viewModel.sessions)) {
                        is FinanceRecall.Open -> {
                            viewModel.notify(null)
                            openTool(recalled.tool.id)
                        }
                        FinanceRecall.Incompatible -> viewModel.notify("Les données de ce calcul sont incompatibles.")
                        FinanceRecall.Unavailable -> viewModel.notify("L’outil de ce calcul est indisponible.")
                    }
                }
            },
            onDismissMessage = { viewModel.notify(null) }
        )
    }

    composable("finance/tool/{toolId}") { entry ->
        val tool = viewModel.tools[entry.arguments?.getString("toolId")]
        if (tool == null) {
            FinancePage("Outil financier", onMode, back) {
                Text("Cet outil financier est indisponible.")
            }
        } else {
            val onUnderstand: (() -> Unit)? = if (tool.id in educationByTool) {
                { navController.navigate("finance/tool/${tool.id}/understand") }
            } else null
            FinanceToolScreen(tool, viewModel, onMode, back, onUnderstand)
        }
    }

    composable("finance/tool/{toolId}/understand") { entry ->
        val tool = viewModel.tools[entry.arguments?.getString("toolId")]
        val sections = educationByTool[tool?.id]
        if (tool == null || sections == null) {
            FinancePage("Comprendre", onMode, back) { Text("Ce contenu pédagogique est indisponible.") }
        } else {
            val state by viewModel.state.collectAsState()
            FinanceEducationScreen(sections, state.saved?.settings ?: FinanceSettings(), onMode, back) { example ->
                example.load(tool, viewModel.sessions) != null
            }
        }
    }
}
