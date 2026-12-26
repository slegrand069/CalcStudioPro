package com.example.calcstudiopro.complex

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.*
import com.example.calcstudiopro.domain.*
import com.example.calcstudiopro.personal.*
import com.example.calcstudiopro.PreferencesCalculatorMemoryStore
import com.example.calcstudiopro.CalculatorMemoryCodec
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

internal class ComplexWorkspace(application: Application) : AndroidViewModel(application) {
    private val store = ComplexSceneStore(application.filesDir.toPath().resolve("complex-scenes.json"))
    private val writes = Channel<SceneArchive>(Channel.CONFLATED)
    var archive by mutableStateOf(SceneArchive())
        private set
    var ready by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var resolutionTab by mutableIntStateOf(0)
        private set
    val scene get() = archive.session
    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { runCatching { store.load() } }
            loaded.onSuccess { archive = it; ready = true }.onFailure { error = "Lecture des scènes impossible. Fichier conservé." }
            val prefs = application.getSharedPreferences("complex_ui", 0)
            resolutionTab = prefs.getInt("resolution_tab", 0).coerceIn(0, 2)
            if (ready) for (first in writes) {
                delay(400)
                var snapshot = first
                while (true) snapshot = writes.tryReceive().getOrNull() ?: break
                val saved = withContext(Dispatchers.IO) { runCatching { store.save(snapshot) } }
                saved.onFailure { error = "Enregistrement impossible : ${it.message}" }
            }
        }
    }
    fun dismissError() { error = null }
    fun selectResolutionTab(index: Int) {
        resolutionTab = index.coerceIn(0, 2)
        getApplication<Application>().getSharedPreferences("complex_ui", 0).edit().putInt("resolution_tab", resolutionTab).apply()
    }
    fun canAdd(points: Int): Boolean {
        val reason = when {
            scene.series.size >= 16 -> "Limite de 16 séries atteinte"
            points > 10_000 - scene.series.sumOf { it.points.size } -> "Limite de 10000 points atteinte"
            else -> null
        }
        if (reason != null) error = reason
        return reason == null
    }
    fun change(updated: SceneArchive) {
        if (!ready) return
        if (updated.named.size > 50 || updated.named.keys.any { it.isBlank() || it.length > 100 }) {
            error = "Maximum de 50 scènes nommées, avec des noms de 1 à 100 caractères."
            return
        }
        archive = updated
        writes.trySend(updated)
    }
    fun update(scene: ComplexScene) = change(archive.copy(session = scene))
    fun add(series: ComplexSeries): Boolean {
        if (!canAdd(series.points.size)) return false
        return runCatching { update(scene.add(series)); true }.onFailure { error = it.message }.getOrDefault(false)
    }
    fun transfer(values: List<ComplexNumber>, label: String) {
        val source = "$label · " + if (values.size == 1) com.example.calcstudiopro.complexDisplay(values.first()) else "${values.size} valeurs"
        add(SceneOperations.values(label, values, SceneSource("import", source),
            if (values.size > 1) SeriesStyle.POINTS else SeriesStyle.POINTS))
    }
    fun sample(name: String, from: Double, to: Double, count: Int, angle: AngleUnit,
        runner: com.example.calcstudiopro.CalculationRunner) {
        val app = getApplication<Application>()
        runner.start(CalculationBudget(), { control ->
            val library = PersonalFunctionStore(app.filesDir.resolve("personal-functions.json")).load()
            val function = library.findByName(name) ?: error("Fonction inconnue : $name")
            SceneOperations.sample(function, PersonalFunctionEvaluationContext(library, PreferencesCalculatorMemoryStore(app).load().values, angle,
                domain = NumericDomain.CPLX), from, to, count, control)
        }) { result -> result.onSuccess { add(it) }.onFailure { error = it.message } }
    }
    fun refresh(series: ComplexSeries, runner: com.example.calcstudiopro.CalculationRunner) {
        val s = series.source
        if (s.kind != "fonction" || s.functionName == null) return
        val app = getApplication<Application>()
        runner.start(CalculationBudget(), { control ->
            val library = PersonalFunctionStore(app.filesDir.resolve("personal-functions.json")).load()
            val f = library.functions.firstOrNull { it.id == s.functionId } ?: error("Fonction source supprimée")
            val memories = if (s.memoryState.isEmpty()) emptyMap() else CalculatorMemoryCodec.decode(s.memoryState).values
            SceneOperations.sample(f, PersonalFunctionEvaluationContext(library, memories, s.angle,
                domain = NumericDomain.CPLX), s.from, s.to, s.count, control)
        }) { result -> result.onSuccess { fresh ->
            val old = scene.series.firstOrNull { it.id == series.id }
            if (old != null && old == series) update(scene.update(old.copy(points = fresh.points, source = fresh.source)))
        }.onFailure { error = it.message } }
    }
    suspend fun changedFunctions(): Set<String> {
        val app = getApplication<Application>()
        val library = withContext(Dispatchers.IO) { runCatching { PersonalFunctionStore(app.filesDir.resolve("personal-functions.json")).load() }.getOrNull() }
            ?: return emptySet()
        return scene.series.filter { s -> s.source.kind == "fonction" &&
            library.functions.firstOrNull { it.id == s.source.functionId }?.definition != s.source.definition
        }.map { it.id }.toSet()
    }
}
