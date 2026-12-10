package com.example.calcstudiopro.finance

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import java.time.Instant

private val Context.financeDataStore by preferencesDataStore(name = "finance")

data class FinanceSavedData(
    val settings: FinanceSettings = FinanceSettings(),
    val history: List<FinanceHistoryRecord> = emptyList()
)

class FinancePreferences(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.financeDataStore)

    val data = store.data.map { preferences ->
        FinanceSavedData(
            preferences.toSettings(),
            preferences.lines().mapNotNull(FinanceHistoryCodec::decode)
        )
    }

    suspend fun updateSettings(settings: FinanceSettings) {
        store.edit {
            it[SYMBOL] = settings.currencySymbol
            it[AMOUNT_DECIMALS] = settings.amountDecimals
            it[RATE_DECIMALS] = settings.rateDecimals
        }
    }

    /** Only the explicit validation action calls this method. The limit is enforced in one transaction. */
    suspend fun record(calculation: FinanceCalculation, now: Instant = Instant.now()) {
        store.edit { preferences ->
            val entry = FinanceHistoryEntry.create(calculation, preferences.toSettings(), now)
            val newest = (listOf(FinanceHistoryCodec.encode(entry)) + preferences.lines())
                .mapNotNull { line -> FinanceHistoryCodec.header(line)?.let { it.timestamp to line } }
                .sortedByDescending { it.first }
                .take(HISTORY_LIMIT)
                .joinToString("\n") { it.second }
            preferences[HISTORY] = newest
        }
    }

    suspend fun delete(id: String) {
        store.edit { preferences ->
            preferences[HISTORY] = preferences.lines()
                .filterNot { FinanceHistoryCodec.header(it)?.id == id }
                .joinToString("\n")
        }
    }

    suspend fun clearHistory() {
        store.edit { it.remove(HISTORY) }
    }

    private fun Preferences.lines(): List<String> = get(HISTORY).orEmpty().lines().filter(String::isNotBlank)

    private fun Preferences.toSettings(): FinanceSettings {
        val defaults = FinanceSettings()
        return FinanceSettings(
            get(SYMBOL)?.takeIf(FinanceSettings::isValidSymbol) ?: defaults.currencySymbol,
            get(AMOUNT_DECIMALS)?.takeIf { it >= 0 }?.coerceAtMost(FinanceSettings.AMOUNT_DECIMALS.last) ?: defaults.amountDecimals,
            get(RATE_DECIMALS)?.takeIf { it >= 0 }?.coerceAtMost(FinanceSettings.RATE_DECIMALS.last) ?: defaults.rateDecimals
        )
    }

    private companion object {
        const val HISTORY_LIMIT = 100
        val SYMBOL = stringPreferencesKey("currency_symbol")
        val AMOUNT_DECIMALS = intPreferencesKey("amount_decimals")
        val RATE_DECIMALS = intPreferencesKey("rate_decimals")
        val HISTORY = stringPreferencesKey("history")
    }
}
