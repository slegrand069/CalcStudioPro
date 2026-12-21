package com.example.calcstudiopro.settings

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.calcstudiopro.domain.CalculationBudget
import com.example.calcstudiopro.ui.theme.CalcStudioProTheme
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.UUID

class CalculationBudgetUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun saveAndResetBudgets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "func04-${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val repository = DataStoreSettingsRepository(PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }))
        val viewModel = SettingsViewModel(repository)
        try {
            rule.setContent { CalcStudioProTheme { SettingsRoute(viewModel, onBack = {}) } }
            rule.onNodeWithTag("settings-func-budget-0").performScrollTo().performTextReplacement("1234")
            rule.onNodeWithTag("settings-func-budget-1").performScrollTo().performTextReplacement("5678")
            rule.onNodeWithTag("settings-func-budget-2").performScrollTo().performTextReplacement("20")
            rule.onNodeWithTag("settings-func-budget-save").performScrollTo().performClick()
            rule.waitUntil(10_000) {
                runBlocking { repository.settings.first().calculationBudget == CalculationBudget(1234, 5678, 20) }
            }
            rule.onNodeWithText("Rétablir les limites par défaut").performScrollTo().performClick()
            rule.waitUntil(10_000) { runBlocking { repository.settings.first().calculationBudget == CalculationBudget() } }
        } finally { scope.cancel(); file.delete() }
    }
}
