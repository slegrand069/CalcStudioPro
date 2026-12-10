package com.example.calcstudiopro.finance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.IOException
import com.example.calcstudiopro.finance.interest.interestTool

data class FinanceScreenState(
    val saved: FinanceSavedData? = null,
    val message: String? = null
)

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = FinancePreferences(application)
    internal val sessions = FinanceSessions()

    internal val tools = mapOf(interestTool.id to interestTool)

    private val mutableState = MutableStateFlow(FinanceScreenState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.data.catch { error ->
                if (error !is IOException) throw error
                notify("Impossible de lire les données financières.")
            }.collect { saved -> mutableState.value = mutableState.value.copy(saved = saved) }
        }
    }

    fun saveSettings(settings: FinanceSettings) = write { preferences.updateSettings(settings) }
    fun delete(id: String) = write { preferences.delete(id) }
    fun clearHistory() = write { preferences.clearHistory() }

    internal fun validate(tool: FinanceTool) {
        val calculation = sessions.validatedCalculation(tool) ?: return
        write {
            preferences.record(calculation)
            notify("Calcul ajouté à l’historique.")
        }
    }

    internal fun notify(message: String?) {
        mutableState.value = mutableState.value.copy(message = message)
    }

    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (_: IOException) {
                notify("Impossible d’enregistrer les données financières.")
            }
        }
    }
}
