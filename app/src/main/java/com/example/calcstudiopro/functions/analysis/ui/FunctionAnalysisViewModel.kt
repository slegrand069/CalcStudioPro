package com.example.calcstudiopro.functions.analysis.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calcstudiopro.domain.functions.DerivativeEvaluation
import com.example.calcstudiopro.domain.functions.ExpressionEvaluation
import com.example.calcstudiopro.domain.functions.analysis.CompiledExpressionSearchFunction
import com.example.calcstudiopro.domain.functions.analysis.ExpressionDerivativeSearchFunction
import com.example.calcstudiopro.domain.functions.analysis.ExpressionDifferenceSearchFunction
import com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyEngine
import com.example.calcstudiopro.domain.functions.analysis.RootSearchEngine
import com.example.calcstudiopro.domain.functions.analysis.RootSearchRequestResult
import com.example.calcstudiopro.domain.functions.analysis.SearchCancellation
import com.example.calcstudiopro.domain.functions.analysis.SearchInterval
import com.example.calcstudiopro.domain.functions.analysis.SearchedDerivativeOrder
import com.example.calcstudiopro.domain.functions.analysis.StudyStopReason
import com.example.calcstudiopro.domain.functions.analysis.TangentNormalCancellation
import com.example.calcstudiopro.domain.functions.analysis.TangentNormalEngine
import com.example.calcstudiopro.domain.functions.analysis.TangentNormalRequest
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.max

/** Owns transient F4 analysis work for the current navigation entry. */
class FunctionAnalysisViewModel(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val rootSearchEngine: RootSearchEngine = RootSearchEngine(),
    private val studyEngine: FunctionNumericalStudyEngine = FunctionNumericalStudyEngine(),
    private val tangentEngine: TangentNormalEngine = TangentNormalEngine(),
    private val scopeOverride: CoroutineScope? = null,
    private val executorOverride: ((FunctionAnalysisRequest, AtomicBoolean) -> FunctionAnalysisResultPayload?)? = null
) : ViewModel() {
    private val ids = FunctionAnalysisRequestIdGenerator()
    private val mutableState = MutableStateFlow<FunctionAnalysisUiState>(FunctionAnalysisUiState.NoResult)
    val state = mutableState.asStateFlow()
    private val lock = Any()
    private val calculationMutex = Mutex()
    private val generation = AtomicLong()
    private var activeJob: Job? = null
    private var cancellation = AtomicBoolean(false)
    private var currentStudyId: String? = null
    private var currentIdentity: String? = null
    private val executionScope get() = scopeOverride ?: viewModelScope

    fun observe(studyId: String, identityKey: String) = synchronized(lock) {
        if (currentStudyId != null && currentStudyId != studyId) {
            invalidateWork()
            mutableState.value = FunctionAnalysisUiState.NoResult
        } else if (currentIdentity != null && currentIdentity != identityKey) {
            invalidateWork()
            val old = mutableState.value
            mutableState.value = when (old) {
                is FunctionAnalysisUiState.Available -> FunctionAnalysisUiState.Stale(old.request, old.result)
                is FunctionAnalysisUiState.Partial -> FunctionAnalysisUiState.Stale(old.request, old.result)
                is FunctionAnalysisUiState.Stale -> old
                else -> FunctionAnalysisUiState.NoResult
            }
        }
        currentStudyId = studyId
        currentIdentity = identityKey
    }

    fun invalidate() = synchronized(lock) {
        invalidateWork()
        val old = mutableState.value
        mutableState.value = when (old) {
            is FunctionAnalysisUiState.Available -> FunctionAnalysisUiState.Stale(old.request, old.result)
            is FunctionAnalysisUiState.Partial -> FunctionAnalysisUiState.Stale(old.request, old.result)
            is FunctionAnalysisUiState.Stale -> old
            else -> FunctionAnalysisUiState.NoResult
        }
    }

    fun search(
        study: FunctionStudy, first: FunctionSlotId, second: FunctionSlotId?,
        minimum: Double, maximum: Double, level: com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
    ) {
        if (!minimum.isFinite() || !maximum.isFinite() || minimum >= maximum || second == first) {
            rejectForm(mapOf("interval" to "Vérifiez les fonctions et les bornes.")); return
        }
        val context = study.analysisContextSnapshot(setOfNotNull(first, second))
        val key = FunctionAnalysisIdentity.search(context, first, second, minimum, maximum, level)
        val request = FunctionAnalysisRequest.Search(ids.next(), context, first, second, minimum, maximum, level, key)
        submit(request)
    }

    fun study(study: FunctionStudy, slot: FunctionSlotId, minimum: Double, maximum: Double,
              level: com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel) {
        if (!minimum.isFinite() || !maximum.isFinite() || minimum >= maximum) {
            rejectForm(mapOf("interval" to "Vérifiez les bornes de l’intervalle.")); return
        }
        val context = study.analysisContextSnapshot(setOf(slot))
        val key = FunctionAnalysisIdentity.study(context, slot, minimum, maximum, level)
        submit(FunctionAnalysisRequest.FunctionStudy(ids.next(), context, slot, minimum, maximum, level, key))
    }

    fun point(study: FunctionStudy, slot: FunctionSlotId, x: Double, tangent: Boolean) {
        if (!x.isFinite()) return
        val context = study.analysisContextSnapshot(setOf(slot))
        val key = FunctionAnalysisIdentity.point(context, slot, x, tangent)
        val request = if (tangent) FunctionAnalysisRequest.TangentNormalAt(ids.next(), context, slot, x, key)
            else FunctionAnalysisRequest.DerivativesAt(ids.next(), context, slot, x, key)
        synchronized(lock) {
            invalidateWork()
            val token = AtomicBoolean(false); cancellation = token
            val requestGeneration = generation.incrementAndGet()
            mutableState.value = FunctionAnalysisUiState.Running(request)
            activeJob = executionScope.launch {
                delay(200)
                execute(request, requestGeneration, token)
            }
        }
    }

    fun cancel() = synchronized(lock) {
        val old = mutableState.value
        if (old is FunctionAnalysisUiState.Running) {
            cancellation.set(true)
            mutableState.value = old.copy(cancellationRequested = true)
        }
    }

    /** Stop work when the analysis route leaves composition while retaining any engine-provided partial result. */
    fun cancelForLeavingScreen() = cancel()

    private fun submit(request: FunctionAnalysisRequest) = synchronized(lock) {
        invalidateWork()
        val token = AtomicBoolean(false); cancellation = token
        val requestGeneration = generation.incrementAndGet()
        currentStudyId = request.context.studyId
        currentIdentity = request.identityKey
        mutableState.value = FunctionAnalysisUiState.Running(request)
        activeJob = executionScope.launch { execute(request, requestGeneration, token) }
    }

    private suspend fun execute(request: FunctionAnalysisRequest, requestGeneration: Long, token: AtomicBoolean) {
        try {
            val payload = withContext(dispatcher) {
                calculationMutex.withLock { executorOverride?.invoke(request, token) ?: calculate(request, token) }
            }
            synchronized(lock) {
                if (generation.get() != requestGeneration || token.get()) {
                    if (generation.get() == requestGeneration && token.get()) {
                        val partial = payload?.takeIf(::isPartial)
                        mutableState.value = if (partial != null) FunctionAnalysisUiState.Partial(request, partial, diagnostics(partial))
                        else FunctionAnalysisUiState.Cancelled
                    }
                } else if (payload != null) {
                    mutableState.value = if (isPartial(payload)) FunctionAnalysisUiState.Partial(request, payload, diagnostics(payload))
                    else FunctionAnalysisUiState.Available(request, payload)
                } else mutableState.value = FunctionAnalysisUiState.Cancelled
                activeJob = null
            }
        } catch (_: CancellationException) {
            synchronized(lock) { if (generation.get() == requestGeneration) mutableState.value = FunctionAnalysisUiState.Cancelled }
        } catch (error: Exception) {
            synchronized(lock) {
                if (generation.get() == requestGeneration) mutableState.value = FunctionAnalysisUiState.TechnicalError(
                    "Le calcul n’a pas pu aboutir.", "${error::class.simpleName}: ${error.message ?: "aucun détail fourni"}"
                )
            }
        }
    }

    private fun calculate(request: FunctionAnalysisRequest, token: AtomicBoolean): FunctionAnalysisResultPayload? {
        if (token.get()) return null
        val functions = request.context.functions.associateBy { it.slotId }
        fun fn(id: FunctionSlotId): FunctionAnalysisInputSnapshot? = functions[id]
        val parameters = request.context.parameters
        val mode = request.context.angleMode
        return when (request) {
            is FunctionAnalysisRequest.Search -> {
                val first = fn(request.firstSlot) ?: return null
                val evaluator = if (request.secondSlot == null) CompiledExpressionSearchFunction(first.compiledExpression, parameters, mode)
                    else ExpressionDifferenceSearchFunction(first.compiledExpression, (fn(request.secondSlot) ?: return null).compiledExpression, parameters, mode)
                val raw = rootSearchEngine.search(evaluator, request.minimumX, request.maximumX, request.level, SearchCancellation { token.get() })
                if (raw !is RootSearchRequestResult.Completed) return null
                val secondId = request.secondSlot
                if (secondId == null) FunctionAnalysisResultPayload.Search(raw.result)
                else {
                    val second = fn(secondId) ?: return null
                    var supplementalEvaluations = 0
                    val points = ArrayList<FunctionAnalysisIntersectionResult>(raw.result.solutions.size)
                    for (solution in raw.result.solutions) {
                        if (token.get()) break
                        supplementalEvaluations += 1
                        val left = first.compiledExpression.evaluate(solution.x, parameters, mode)
                        supplementalEvaluations += 1
                        val right = second.compiledExpression.evaluate(solution.x, parameters, mode)
                        val y1 = (left as? ExpressionEvaluation.Success)?.value
                        val y2 = (right as? ExpressionEvaluation.Success)?.value
                        val scale = max(1.0, max(abs(y1 ?: Double.NaN), abs(y2 ?: Double.NaN)))
                        val tolerance = max(Math.ulp(scale) * 32.0, 1e-8 * scale)
                        points += if (y1 != null && y2 != null && y1.isFinite() && y2.isFinite() && abs(y1 - y2) <= tolerance)
                            FunctionAnalysisIntersectionResult(solution.x, y1 / 2.0 + y2 / 2.0, "Validée numériquement")
                        else FunctionAnalysisIntersectionResult(solution.x, null, "Ordonnée non déterminée", "Les valeurs des deux fonctions ne sont pas suffisamment cohérentes.")
                    }
                    FunctionAnalysisResultPayload.Intersections(raw.result, Collections.unmodifiableList(points), supplementalEvaluations)
                }
            }
            is FunctionAnalysisRequest.FunctionStudy -> {
                val expression = fn(request.slot)?.compiledExpression ?: return null
                val result = studyEngine.analyze(expression, SearchInterval(request.minimumX, request.maximumX), parameters, mode, request.level, SearchCancellation { token.get() })
                FunctionAnalysisResultPayload.Study(result)
            }
            is FunctionAnalysisRequest.DerivativesAt -> {
                val expression = fn(request.slot)?.compiledExpression ?: return null
                FunctionAnalysisResultPayload.Derivatives(expression.evaluateDifferentiated(request.x, parameters, mode).also { if (token.get()) return null })
            }
            is FunctionAnalysisRequest.TangentNormalAt -> {
                val expression = fn(request.slot)?.compiledExpression ?: return null
                val result = tangentEngine.calculate(TangentNormalRequest(expression, request.x, parameters, mode), TangentNormalCancellation { token.get() })
                if (token.get() || result.cancelled) null else FunctionAnalysisResultPayload.TangentNormal(result)
            }
        }
    }

    private fun isPartial(payload: FunctionAnalysisResultPayload): Boolean = when (payload) {
        is FunctionAnalysisResultPayload.Search -> payload.result.isPartial
        is FunctionAnalysisResultPayload.Intersections -> payload.result.isPartial || payload.points.size < payload.result.solutions.size
        is FunctionAnalysisResultPayload.Study -> payload.result.stopReason != StudyStopReason.COMPLETED_NUMERICALLY
        else -> false
    }

    private fun diagnostics(payload: FunctionAnalysisResultPayload): List<String> = when (payload) {
        is FunctionAnalysisResultPayload.Search -> listOf(payload.result.message) + payload.result.unresolvedZones.map { it.reason }
        is FunctionAnalysisResultPayload.Intersections -> listOf(payload.result.message) + payload.result.unresolvedZones.map { it.reason }
        is FunctionAnalysisResultPayload.Study -> payload.result.diagnostics
        else -> emptyList()
    }.distinct()

    private fun invalidateWork() {
        generation.incrementAndGet()
        cancellation.set(true)
        activeJob?.cancel()
        activeJob = null
    }

    private fun rejectForm(errors: Map<String, String>) = synchronized(lock) {
        invalidateWork()
        mutableState.value = FunctionAnalysisUiState.InvalidForm(errors.toMap())
    }

    override fun onCleared() {
        synchronized(lock) { invalidateWork() }
    }
}
