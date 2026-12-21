package com.example.calcstudiopro

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.domain.CalculationBudget
import com.example.calcstudiopro.domain.CalculationControl
import com.example.calcstudiopro.domain.CalculationProgress
import kotlinx.coroutines.*

internal class CalculationRunner(private val scope: CoroutineScope) {
    private var job: Job? = null
    var running by mutableStateOf(false)
        private set
    var visible by mutableStateOf(false)
        private set
    var progress by mutableStateOf(CalculationProgress(0))
        private set

    fun cancel() {
        job?.cancel()
        job = null
        running = false
        visible = false
        progress = CalculationProgress(0)
    }

    fun <T> start(budget: CalculationBudget, work: (CalculationControl) -> T, result: (Result<T>) -> Unit) {
        cancel()
        running = true
        job = scope.launch {
            val ownJob = coroutineContext[Job]!!
            val timer = launch { delay(500); if (ownJob.isActive) visible = true }
            try {
                val outcome = withContext(Dispatchers.Default) {
                    val control = CalculationControl(budget, cancelled = { !ownJob.isActive || Thread.currentThread().isInterrupted },
                        progress = { update -> scope.launch { if (ownJob.isActive) progress = update } })
                    runCatching { control.check(); work(control).also { control.check() } }
                }
                if (ownJob.isActive) result(outcome)
            } finally {
                timer.cancel()
                if (job === ownJob) {
                    job = null
                    running = false
                    visible = false
                }
            }
        }
    }
}

@Composable
internal fun rememberCalculationRunner(): CalculationRunner {
    val scope = rememberCoroutineScope()
    val runner = remember(scope) { CalculationRunner(scope) }
    DisposableEffect(runner) { onDispose { runner.cancel() } }
    return runner
}

@Composable
internal fun CalculationProgressDialog(runner: CalculationRunner, onCancel: () -> Unit = {}) {
    if (!runner.visible) return
    val cancel = { runner.cancel(); onCancel() }
    AlertDialog(onDismissRequest = cancel, title = { Text("Calcul en cours") },
        text = {
            Column {
                val progress = runner.progress
                if (progress.total != null && progress.total > 0) {
                    LinearProgressIndicator(progress = { (progress.iterations.toDouble() / progress.total).toFloat().coerceIn(0f, 1f) })
                } else CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("${progress.iterations} itération(s) réalisée(s)")
            }
        }, confirmButton = { TextButton(onClick = cancel) { Text("Annuler") } })
}
