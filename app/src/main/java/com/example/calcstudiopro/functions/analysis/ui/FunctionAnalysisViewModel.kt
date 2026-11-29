package com.example.calcstudiopro.functions.analysis.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calcstudiopro.domain.functions.DerivativeEvaluation
import com.example.calcstudiopro.domain.functions.ExpressionEvaluation
import com.example.calcstudiopro.domain.functions.analysis.CompiledExpressionSearchFunction
import com.example.calcstudiopro.domain.functions.analysis.ExpressionDerivativeSearchFunction
import com.example.calcstudiopro.domain.functions.analysis.ExpressionDifferenceSearchFunction
import com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyEngine
import com.example.calcstudiopro.domain.functions.analysis.GlobalConclusionKind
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
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisReference
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisType
import com.example.calcstudiopro.functions.graph.FunctionGraphOpenContext
import com.example.calcstudiopro.functions.graph.FunctionGraphMode
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory
import com.example.calcstudiopro.functions.graph.FunctionGraphOverlayState
import com.example.calcstudiopro.functions.graph.render.FunctionGraphAnalysisLine
import com.example.calcstudiopro.functions.graph.render.FunctionGraphAnalysisOverlays
import com.example.calcstudiopro.functions.graph.render.FunctionGraphAnalysisPoint
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayConfidence
import com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus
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
import java.util.LinkedHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.max

private const val MAX_RETAINED_ANALYSIS_RESULTS = 30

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
    /** Bounded, transient cache of accepted analysis results, keyed by complete request identity. */
    private val retainedResults = LinkedHashMap<String, RetainedAnalysisResult>(16, 0.75f, true)
    private val executionScope get() = scopeOverride ?: viewModelScope

    fun observe(study: FunctionStudy, identityKey: String) = synchronized(lock) {
        val studyId = study.id.toString()
        retainedResults.entries.removeAll { (_, retained) ->
            retained.request.context.studyId == studyId &&
                !retained.request.context.matchesCurrent(study, retained.request.functionSlots().toSet())
        }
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

    /** Removes cached payloads invalidated by edits while the graph route is active. */
    fun pruneIncompatibleOverlayResults(study: FunctionStudy) = synchronized(lock) {
        val studyId = study.id.toString()
        retainedResults.entries.removeAll { (_, retained) ->
            retained.request.context.studyId == studyId &&
                !retained.request.context.matchesCurrent(study, retained.request.functionSlots().toSet())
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
            currentStudyId = request.context.studyId
            currentIdentity = request.identityKey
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

    /** Creates a lightweight graph handoff only for a current, validated result kept in this ViewModel. */
    fun graphOpenContext(study: FunctionStudy): FunctionGraphOpenContext? = synchronized(lock) {
        val (request, payload, partial) = currentResult() ?: return@synchronized null
        if (currentStudyId != study.id.toString() || currentIdentity != request.identityKey) return@synchronized null
        val slots = request.functionSlots()
        if (slots.isEmpty() || !request.context.matchesCurrent(study, slots.toSet())) return@synchronized null
        val type = when {
            request is FunctionAnalysisRequest.Search && request.secondSlot == null && payload is FunctionAnalysisResultPayload.Search -> FunctionGraphAnalysisType.ROOTS
            request is FunctionAnalysisRequest.Search && request.secondSlot != null && payload is FunctionAnalysisResultPayload.Intersections -> FunctionGraphAnalysisType.INTERSECTIONS
            request is FunctionAnalysisRequest.FunctionStudy && payload is FunctionAnalysisResultPayload.Study -> FunctionGraphAnalysisType.FUNCTION_STUDY
            request is FunctionAnalysisRequest.DerivativesAt && payload is FunctionAnalysisResultPayload.Derivatives -> FunctionGraphAnalysisType.DERIVATIVES
            request is FunctionAnalysisRequest.TangentNormalAt && payload is FunctionAnalysisResultPayload.TangentNormal -> FunctionGraphAnalysisType.TANGENT_NORMAL
            else -> return@synchronized null
        }
        FunctionGraphOpenContext.analysis(
            study.id, slots,
            FunctionGraphAnalysisReference(request.requestId.value, request.identityKey, type, partial),
            request.context.identityToken,
            interval = when (request) {
                is FunctionAnalysisRequest.Search -> SearchInterval(request.minimumX, request.maximumX)
                is FunctionAnalysisRequest.FunctionStudy -> SearchInterval(request.minimumX, request.maximumX)
                else -> null
            },
            pointX = when (request) {
                is FunctionAnalysisRequest.DerivativesAt -> request.x
                is FunctionAnalysisRequest.TangentNormalAt -> request.x
                else -> null
            }
        )
    }

    /** A context remains valid while its source result is retained and still matches the live study. */
    fun isGraphContextCurrent(context: FunctionGraphOpenContext, study: FunctionStudy): Boolean = synchronized(lock) {
        if (context.mode != FunctionGraphMode.ANALYSIS || context.studyId != study.id) return@synchronized false
        val reference = context.analysis ?: return@synchronized false
        retainedResults.values.any { retained ->
            val request = retained.request
            request.requestId.value == reference.requestId && request.identityKey == reference.identityKey &&
                request.context.identityToken == context.mathIdentityToken && retained.partial == reference.partial &&
                request.functionSlots() == context.functionIds && request.analysisType() == reference.type &&
                request.context.matchesCurrent(study, context.functionIds.toSet()) &&
                request.interval() == context.interval && request.pointX() == context.pointX
        }
    }

    fun graphOverlayState(context: FunctionGraphOpenContext, study: FunctionStudy): FunctionGraphOverlayState = synchronized(lock) {
        if (!isGraphContextCurrent(context, study)) return@synchronized FunctionGraphOverlayState.incompatible(context.analysis)
        val availability = FunctionGraphOverlayCategory.entries.associateWith { FunctionGraphOverlayAvailability.NO_USABLE_RESULT }.toMutableMap()
        compatibleOverlayResults(context, study).forEach { retained ->
            fun mark(category: FunctionGraphOverlayCategory, hasValues: Boolean) {
                if (!hasValues) return
                val resultAvailability = if (retained.partial) FunctionGraphOverlayAvailability.PARTIAL else FunctionGraphOverlayAvailability.AVAILABLE
                if (availability[category] != FunctionGraphOverlayAvailability.AVAILABLE || resultAvailability == FunctionGraphOverlayAvailability.AVAILABLE) {
                    availability[category] = resultAvailability
                }
            }
            when (val payload = retained.payload) {
                is FunctionAnalysisResultPayload.Search -> mark(FunctionGraphOverlayCategory.ROOTS,
                    payload.result.solutions.isNotEmpty() || payload.result.uncertainCandidates.isNotEmpty())
                is FunctionAnalysisResultPayload.Intersections -> mark(FunctionGraphOverlayCategory.INTERSECTIONS,
                    payload.points.any { it.x.isFinite() && it.y?.isFinite() == true })
                is FunctionAnalysisResultPayload.Study -> {
                    mark(FunctionGraphOverlayCategory.EXTREMA, hasUsableExtrema(payload.result))
                    mark(FunctionGraphOverlayCategory.INFLECTIONS, payload.result.inflections.any {
                        it.x.isFinite() && it.functionValue.status == com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.FINITE
                    })
                }
                is FunctionAnalysisResultPayload.TangentNormal -> {
                    mark(FunctionGraphOverlayCategory.TANGENT, isUsableLine(payload.result.tangent.equation, payload.result.tangent.availability))
                    mark(FunctionGraphOverlayCategory.NORMAL, isUsableLine(payload.result.normal.equation, payload.result.normal.availability))
                }
                is FunctionAnalysisResultPayload.Derivatives -> Unit
            }
        }
        FunctionGraphOverlayState(context.analysis, availability)
    }

    fun graphOverlayRenderModel(context: FunctionGraphOpenContext, study: FunctionStudy): FunctionGraphAnalysisOverlays? = synchronized(lock) {
        if (!isGraphContextCurrent(context, study)) return@synchronized null
        val reference = context.analysis ?: return@synchronized null
        val points = ArrayList<FunctionGraphAnalysisPoint>()
        val lines = ArrayList<FunctionGraphAnalysisLine>()
        compatibleOverlayResults(context, study).forEach { retained ->
            appendOverlayResult(reference, retained, points, lines)
        }
        FunctionGraphAnalysisOverlays(reference, points, lines)
    }

    private fun appendOverlayResult(
        reference: FunctionGraphAnalysisReference,
        retained: RetainedAnalysisResult,
        points: MutableList<FunctionGraphAnalysisPoint>,
        lines: MutableList<FunctionGraphAnalysisLine>
    ) {
        val request = retained.request
        val payload = retained.payload
        fun point(category: FunctionGraphOverlayCategory, index: Int, x: Double, y: Double,
                  status: FunctionGraphOverlayPointStatus, confidence: FunctionGraphOverlayConfidence,
                  diagnostic: String? = null, partial: Boolean = retained.partial, detailLabel: String? = null) {
            if (x.isFinite() && y.isFinite()) points += FunctionGraphAnalysisPoint(
                "${request.requestId.value}:${category.name}:$index:${x.toBits()}", category,
                request.functionSlots(), x, y, status, confidence, diagnostic, partial, detailLabel, request.interval()
            )
        }
        when (payload) {
            is FunctionAnalysisResultPayload.Search -> {
                payload.result.solutions.forEachIndexed { index, solution ->
                    val valid = solution.validation == com.example.calcstudiopro.domain.functions.analysis.CandidateValidation.VALIDATED_NUMERICALLY
                    point(FunctionGraphOverlayCategory.ROOTS, index, solution.x, 0.0,
                        if (valid) FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY else FunctionGraphOverlayPointStatus.UNCERTAIN,
                        if (valid) FunctionGraphOverlayConfidence.NUMERICALLY_VALIDATED else FunctionGraphOverlayConfidence.INDETERMINATE,
                        "Résidu : ${solution.residual}")
                }
                payload.result.uncertainCandidates.forEachIndexed { index, candidate ->
                    point(FunctionGraphOverlayCategory.ROOTS, payload.result.solutions.size + index, candidate.x, 0.0,
                        FunctionGraphOverlayPointStatus.UNCERTAIN, FunctionGraphOverlayConfidence.INDETERMINATE,
                        "Candidat incertain · résidu ${candidate.residual}")
                }
            }
            is FunctionAnalysisResultPayload.Intersections -> payload.result.solutions.forEachIndexed { index, solution ->
                val found = payload.points.firstOrNull { it.x.toBits() == solution.x.toBits() }
                val y = found?.y
                if (y != null && y.isFinite()) {
                    val valid = solution.validation == com.example.calcstudiopro.domain.functions.analysis.CandidateValidation.VALIDATED_NUMERICALLY && found.diagnostic == null
                    point(FunctionGraphOverlayCategory.INTERSECTIONS, index, solution.x, y,
                        if (valid) FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY else FunctionGraphOverlayPointStatus.UNCERTAIN,
                        if (valid) FunctionGraphOverlayConfidence.NUMERICALLY_VALIDATED else FunctionGraphOverlayConfidence.INDETERMINATE,
                        found.diagnostic ?: found.status, retained.partial || payload.result.isPartial)
                }
            }
            is FunctionAnalysisResultPayload.Study -> {
                val partial = payload.result.stopReason != StudyStopReason.COMPLETED_NUMERICALLY
                payload.result.points.forEachIndexed { index, p ->
                    if (p.kind in setOf(com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MINIMUM,
                            com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MAXIMUM) &&
                        p.functionValue.status == com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.FINITE
                    ) point(FunctionGraphOverlayCategory.EXTREMA, index, p.x, p.functionValue.value!!,
                        FunctionGraphOverlayPointStatus.DETECTED_NUMERICALLY, p.confidence.toOverlayConfidence(), p.diagnostic, partial,
                        when (p.kind) {
                            com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MINIMUM -> "Minimum local"
                            com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MAXIMUM -> "Maximum local"
                            else -> null
                        })
                }
                listOf(payload.result.globalMinimum, payload.result.globalMaximum).forEachIndexed { index, global ->
                    val x = global.x; val y = global.value
                    if (global.kind == GlobalConclusionKind.ESTABLISHED_GLOBAL && x != null && y != null &&
                        points.none { it.category == FunctionGraphOverlayCategory.EXTREMA && it.x.toBits() == x.toBits() && it.y.toBits() == y.toBits() }
                    ) point(FunctionGraphOverlayCategory.EXTREMA, payload.result.points.size + index, x, y,
                        FunctionGraphOverlayPointStatus.DETECTED_NUMERICALLY, global.confidence.toOverlayConfidence(), global.diagnostic, partial)
                }
                payload.result.inflections.forEachIndexed { index, inflection ->
                    val y = inflection.functionValue.value
                    if (inflection.functionValue.status == com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.FINITE && y != null) {
                        val candidate = inflection.kind != com.example.calcstudiopro.domain.functions.analysis.InflectionKind.INDETERMINATE
                        point(FunctionGraphOverlayCategory.INFLECTIONS, index, inflection.x, y,
                            if (candidate) FunctionGraphOverlayPointStatus.DETECTED_NUMERICALLY else FunctionGraphOverlayPointStatus.UNCERTAIN,
                            inflection.confidence.toOverlayConfidence(), inflection.diagnostic, partial, "Point d’inflexion")
                    }
                }
            }
            is FunctionAnalysisResultPayload.TangentNormal -> {
                val slot = (request as? FunctionAnalysisRequest.TangentNormalAt)?.slot ?: return
                fun line(category: FunctionGraphOverlayCategory, suffix: String,
                         equation: com.example.calcstudiopro.domain.functions.analysis.LineEquation?,
                         availability: com.example.calcstudiopro.domain.functions.analysis.LineAvailability,
                         diagnostic: String?) {
                    if (equation != null && availability == com.example.calcstudiopro.domain.functions.analysis.LineAvailability.AVAILABLE) {
                        lines += FunctionGraphAnalysisLine("${request.requestId.value}:$suffix", category, slot, equation, availability, diagnostic)
                    }
                }
                line(FunctionGraphOverlayCategory.TANGENT, "tangent", payload.result.tangent.equation, payload.result.tangent.availability, payload.result.tangent.diagnostic)
                line(FunctionGraphOverlayCategory.NORMAL, "normal", payload.result.normal.equation, payload.result.normal.availability, payload.result.normal.diagnostic)
            }
            is FunctionAnalysisResultPayload.Derivatives -> Unit
        }
    }

    private fun compatibleOverlayResults(context: FunctionGraphOpenContext, study: FunctionStudy): List<RetainedAnalysisResult> =
        retainedResults.values.filter { retained ->
            val request = retained.request
            if (request.context.studyId != study.id.toString() ||
                !request.context.matchesCurrent(study, request.functionSlots().toSet())
            ) return@filter false
            val graphSlots = context.functionIds.toSet()
            when {
                request.analysisType() == FunctionGraphAnalysisType.INTERSECTIONS ->
                    graphSlots.size == 2 && request.functionSlots().toSet() == graphSlots
                request.analysisType() in setOf(FunctionGraphAnalysisType.ROOTS,
                    FunctionGraphAnalysisType.FUNCTION_STUDY, FunctionGraphAnalysisType.TANGENT_NORMAL) ->
                    request.functionSlots().singleOrNull() in graphSlots
                else -> false
            }
        }

    private fun hasUsableExtrema(result: com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyResult) =
        result.points.any { it.kind in setOf(com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MINIMUM,
            com.example.calcstudiopro.domain.functions.analysis.StudyPointKind.LOCAL_MAXIMUM) && it.x.isFinite() &&
            it.functionValue.status == com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus.FINITE } ||
            listOf(result.globalMinimum, result.globalMaximum).any { it.kind == GlobalConclusionKind.ESTABLISHED_GLOBAL && it.x?.isFinite() == true && it.value?.isFinite() == true }

    private fun isUsableLine(equation: com.example.calcstudiopro.domain.functions.analysis.LineEquation?,
                             availability: com.example.calcstudiopro.domain.functions.analysis.LineAvailability) =
        equation != null && availability == com.example.calcstudiopro.domain.functions.analysis.LineAvailability.AVAILABLE

    private data class RetainedAnalysisResult(val request: FunctionAnalysisRequest, val payload: FunctionAnalysisResultPayload, val partial: Boolean)

    private fun com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.toOverlayConfidence() = when (this) {
        com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.SAMPLED_EVIDENCE -> FunctionGraphOverlayConfidence.SAMPLED_EVIDENCE
        com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.INDETERMINATE -> FunctionGraphOverlayConfidence.INDETERMINATE
        com.example.calcstudiopro.domain.functions.analysis.StudyConfidence.STRUCTURALLY_ESTABLISHED -> FunctionGraphOverlayConfidence.STRUCTURALLY_ESTABLISHED
    }

    private fun currentResult(): Triple<FunctionAnalysisRequest, FunctionAnalysisResultPayload, Boolean>? = when (val value = mutableState.value) {
        is FunctionAnalysisUiState.Available -> Triple(value.request, value.result, false)
        is FunctionAnalysisUiState.Partial -> Triple(value.request, value.result, true)
        else -> null
    }

    private fun retainResult(request: FunctionAnalysisRequest, payload: FunctionAnalysisResultPayload) {
        // Point derivatives do not feed a graph category; keeping each automatic x update would evict useful analyses.
        if (payload is FunctionAnalysisResultPayload.Derivatives) return
        // Keep the latest request for each family/function/math-context; interval or point changes replace that family entry.
        val key = listOf(request.context.studyId, request.analysisType().name,
            request.functionSlots().joinToString(",") { it.code }, request.context.identityToken).joinToString("|")
        retainedResults.remove(key)
        retainedResults[key] = RetainedAnalysisResult(request, payload, isPartial(payload))
        while (retainedResults.size > MAX_RETAINED_ANALYSIS_RESULTS) {
            retainedResults.remove(retainedResults.keys.first())
        }
    }

    private fun FunctionAnalysisRequest.functionSlots(): List<FunctionSlotId> = when (this) {
        is FunctionAnalysisRequest.Search -> listOfNotNull(firstSlot, secondSlot)
        is FunctionAnalysisRequest.FunctionStudy -> listOf(slot)
        is FunctionAnalysisRequest.DerivativesAt -> listOf(slot)
        is FunctionAnalysisRequest.TangentNormalAt -> listOf(slot)
    }

    private fun FunctionAnalysisRequest.analysisType(): FunctionGraphAnalysisType = when (this) {
        is FunctionAnalysisRequest.Search -> if (secondSlot == null) FunctionGraphAnalysisType.ROOTS else FunctionGraphAnalysisType.INTERSECTIONS
        is FunctionAnalysisRequest.FunctionStudy -> FunctionGraphAnalysisType.FUNCTION_STUDY
        is FunctionAnalysisRequest.DerivativesAt -> FunctionGraphAnalysisType.DERIVATIVES
        is FunctionAnalysisRequest.TangentNormalAt -> FunctionGraphAnalysisType.TANGENT_NORMAL
    }

    private fun FunctionAnalysisRequest.interval(): SearchInterval? = when (this) {
        is FunctionAnalysisRequest.Search -> SearchInterval(minimumX, maximumX)
        is FunctionAnalysisRequest.FunctionStudy -> SearchInterval(minimumX, maximumX)
        else -> null
    }

    private fun FunctionAnalysisRequest.pointX(): Double? = when (this) {
        is FunctionAnalysisRequest.DerivativesAt -> x
        is FunctionAnalysisRequest.TangentNormalAt -> x
        else -> null
    }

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
                        if (partial != null) retainResult(request, partial)
                        mutableState.value = if (partial != null) FunctionAnalysisUiState.Partial(request, partial, diagnostics(partial))
                        else FunctionAnalysisUiState.Cancelled
                    }
                } else if (payload != null) {
                    retainResult(request, payload)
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
