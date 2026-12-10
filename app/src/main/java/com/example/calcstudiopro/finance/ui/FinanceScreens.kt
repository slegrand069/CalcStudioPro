package com.example.calcstudiopro.finance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.finance.FinanceFamily
import com.example.calcstudiopro.finance.FinanceScreenState
import com.example.calcstudiopro.finance.FinanceSettings
import com.example.calcstudiopro.finance.FinanceTool
import com.example.calcstudiopro.ui.components.bringFocusedFieldIntoView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinanceScaffold(
    title: String,
    onMode: () -> Unit,
    onBack: () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(title, modifier = Modifier.testTag("finance-title")) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Retour") }
                },
                actions = {
                    TextButton(onClick = onMode, modifier = Modifier.testTag("finance-mode")) { Text("MODE") }
                }
            )
        }
    ) { padding -> content(Modifier.fillMaxSize().padding(padding)) }
}

@Composable
internal fun FinancePage(
    title: String,
    onMode: () -> Unit,
    onBack: () -> Unit,
    body: @Composable ColumnScope.() -> Unit
) {
    FinanceScaffold(title, onMode, onBack) { modifier ->
        Column(
            modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = body
        )
    }
}

@Composable
internal fun FinanceLazyPage(
    title: String,
    onMode: () -> Unit,
    onBack: () -> Unit,
    body: LazyListScope.() -> Unit
) {
    FinanceScaffold(title, onMode, onBack) { modifier ->
        LazyColumn(
            modifier, contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = body
        )
    }
}

internal fun FinanceFamily.icon(): ImageVector = when (this) {
    FinanceFamily.INTEREST -> Icons.Outlined.Percent
    FinanceFamily.LOANS -> Icons.Outlined.AccountBalance
    FinanceFamily.SAVINGS -> Icons.Outlined.Savings
    FinanceFamily.RETURN -> Icons.AutoMirrored.Outlined.ShowChart
    FinanceFamily.INFLATION -> Icons.AutoMirrored.Outlined.TrendingUp
    FinanceFamily.COMMERCE -> Icons.Outlined.ShoppingCart
}

@Composable
internal fun FinanceHomeScreen(
    onMode: () -> Unit,
    onBack: () -> Unit,
    onFamily: (FinanceFamily) -> Unit,
    onSettings: () -> Unit,
    onHistory: () -> Unit
) {
    FinancePage("Finances", onMode, onBack) {
        FinanceFamily.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { family ->
                    ElevatedCard(
                        onClick = { onFamily(family) },
                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 104.dp)
                            .testTag("finance-family-${family.id}")
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
                        ) {
                            Icon(family.icon(), null, tint = MaterialTheme.colorScheme.secondary)
                            Text(family.label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                            Text(family.subtitle, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth().testTag("finance-history")) {
            Icon(Icons.Outlined.History, null)
            Text("Historique financier", Modifier.padding(start = 8.dp))
        }
        OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().testTag("finance-settings")) {
            Icon(Icons.Outlined.Settings, null)
            Text("Paramètres financiers", Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
internal fun FinanceFamilyScreen(
    family: FinanceFamily?,
    tools: List<FinanceTool>,
    onMode: () -> Unit,
    onBack: () -> Unit,
    onOpenTool: (String) -> Unit
) {
    FinancePage(family?.label ?: "Famille financière", onMode, onBack) {
        when {
            family == null -> Text("Cette famille financière est indisponible.")
            tools.isEmpty() -> {
                Icon(family.icon(), null, tint = MaterialTheme.colorScheme.secondary)
                Text(family.subtitle, style = MaterialTheme.typography.titleMedium)
                Text("Les outils de cette famille seront disponibles dans un prochain lot.")
            }
            else -> tools.forEach { tool ->
                OutlinedButton(onClick = { onOpenTool(tool.id) }) { Text(tool.label) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun FinanceSettingsScreen(
    state: FinanceScreenState,
    onMode: () -> Unit,
    onBack: () -> Unit,
    onSave: (FinanceSettings) -> Unit,
    onDismissMessage: () -> Unit
) {
    FinancePage("Paramètres financiers", onMode, onBack) {
        FinanceMessage(state.message, onDismissMessage)
        val current = state.saved?.settings
        if (current == null) {
            if (state.message == null) CircularProgressIndicator()
            return@FinancePage
        }
        var symbol by rememberSaveable(current.currencySymbol) { mutableStateOf(current.currencySymbol) }
        var amount by rememberSaveable(current.amountDecimals) { mutableStateOf(current.amountDecimals.toString()) }
        var rate by rememberSaveable(current.rateDecimals) { mutableStateOf(current.rateDecimals.toString()) }
        val cleanSymbol = symbol.trim()
        val validSymbol = FinanceSettings.isValidSymbol(cleanSymbol)
        val amountNumber = amount.toIntOrNull()?.takeIf { it in FinanceSettings.AMOUNT_DECIMALS }
        val rateNumber = rate.toIntOrNull()?.takeIf { it in FinanceSettings.RATE_DECIMALS }
        val edited = if (validSymbol && amountNumber != null && rateNumber != null)
            FinanceSettings(cleanSymbol, amountNumber, rateNumber) else null
        OutlinedTextField(
            symbol, { symbol = it }, Modifier.fillMaxWidth().bringFocusedFieldIntoView().testTag("finance-currency"),
            label = { Text("Symbole monétaire") }, singleLine = true, isError = !validSymbol,
            supportingText = {
                Text(if (validSymbol) "Convention d’affichage des montants." else "Saisissez un symbole de 1 à 8 caractères.")
            }
        )
        DecimalSetting("Décimales des montants", amount, FinanceSettings.AMOUNT_DECIMALS) { amount = it }
        DecimalSetting("Décimales des taux", rate, FinanceSettings.RATE_DECIMALS) { rate = it }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = {
                    edited?.let {
                        symbol = it.currencySymbol
                        amount = it.amountDecimals.toString()
                        rate = it.rateDecimals.toString()
                        onSave(it)
                    }
                },
                enabled = edited != null && edited != current
            ) { Text("Enregistrer") }
            TextButton(onClick = {
                val defaults = FinanceSettings()
                symbol = defaults.currencySymbol
                amount = defaults.amountDecimals.toString()
                rate = defaults.rateDecimals.toString()
                onSave(defaults)
            }) { Text("Restaurer les valeurs par défaut") }
        }
    }
}

@Composable
private fun DecimalSetting(label: String, value: String, allowed: IntRange, edit: (String) -> Unit) {
    val valid = value.toIntOrNull()?.let { it in allowed } == true
    OutlinedTextField(
        value, edit, Modifier.fillMaxWidth().bringFocusedFieldIntoView(),
        label = { Text(label) }, singleLine = true, isError = !valid,
        supportingText = if (valid) null else ({ Text("Choisissez une valeur de ${allowed.first} à ${allowed.last}.") }),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}

@Composable
internal fun FinanceMessage(message: String?, dismiss: () -> Unit) {
    if (message != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
            TextButton(onClick = dismiss) { Text("OK") }
        }
    }
}
