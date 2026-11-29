package com.example.calcstudiopro.functions.graph

import androidx.lifecycle.ViewModel
import java.util.Collections
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.calcstudiopro.domain.functions.analysis.SearchInterval
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudyId

enum class FunctionGraphMode { GENERAL, ANALYSIS }

enum class FunctionGraphAnalysisType {
    ROOTS, FUNCTION_STUDY, INTERSECTIONS, DERIVATIVES, TANGENT_NORMAL
}

/** Identifies the live result held by FunctionAnalysisViewModel without copying it here. */
data class FunctionGraphAnalysisReference(
    val requestId: Long,
    val identityKey: String,
    val type: FunctionGraphAnalysisType,
    val partial: Boolean
) {
    init {
        require(requestId > 0)
        require(identityKey.isNotBlank())
    }
}

/** Transient navigation context. It contains no compiled expression or numerical result. */
class FunctionGraphOpenContext(
    val mode: FunctionGraphMode,
    val studyId: FunctionStudyId? = null,
    functionIds: List<FunctionSlotId> = emptyList(),
    val analysis: FunctionGraphAnalysisReference? = null,
    val mathIdentityToken: String? = null,
    val interval: SearchInterval? = null,
    val pointX: Double? = null
) {
    val functionIds: List<FunctionSlotId> = Collections.unmodifiableList(ArrayList(functionIds))

    init {
        if (mode == FunctionGraphMode.GENERAL) {
            require(studyId == null && functionIds.isEmpty() && analysis == null && mathIdentityToken == null)
            require(interval == null && pointX == null)
        } else {
            require(studyId != null && functionIds.isNotEmpty())
            require(functionIds.size <= 2 && functionIds.distinct().size == functionIds.size)
            require(analysis != null && !mathIdentityToken.isNullOrBlank())
            when (analysis.type) {
                FunctionGraphAnalysisType.ROOTS, FunctionGraphAnalysisType.FUNCTION_STUDY ->
                    require(functionIds.size == 1 && interval != null && pointX == null)
                FunctionGraphAnalysisType.INTERSECTIONS ->
                    require(functionIds.size == 2 && interval != null && pointX == null)
                FunctionGraphAnalysisType.DERIVATIVES, FunctionGraphAnalysisType.TANGENT_NORMAL ->
                    require(functionIds.size == 1 && interval == null && pointX?.isFinite() == true)
            }
        }
        require(interval == null || pointX == null)
    }

    companion object {
        val GENERAL = FunctionGraphOpenContext(FunctionGraphMode.GENERAL)

        fun analysis(
            studyId: FunctionStudyId,
            functionIds: List<FunctionSlotId>,
            reference: FunctionGraphAnalysisReference,
            mathIdentityToken: String,
            interval: SearchInterval? = null,
            pointX: Double? = null
        ) = FunctionGraphOpenContext(
            FunctionGraphMode.ANALYSIS, studyId, functionIds, reference,
            mathIdentityToken, interval, pointX
        )
    }
}

enum class FunctionGraphOverlayCategory { ROOTS, INTERSECTIONS, EXTREMA, INFLECTIONS, TANGENT, NORMAL }

enum class FunctionGraphOverlayAvailability {
    AVAILABLE, PARTIAL, NO_USABLE_RESULT, INCOMPATIBLE_CONTEXT
}

/** Prepared UI state for later overlay controls. Nothing is enabled when this state is created. */
class FunctionGraphOverlayState(
    val analysisReference: FunctionGraphAnalysisReference? = null,
    availability: Map<FunctionGraphOverlayCategory, FunctionGraphOverlayAvailability> =
        FunctionGraphOverlayCategory.entries.associateWith { FunctionGraphOverlayAvailability.NO_USABLE_RESULT },
    enabled: Set<FunctionGraphOverlayCategory> = emptySet()
) {
    val availability: Map<FunctionGraphOverlayCategory, FunctionGraphOverlayAvailability> = Collections.unmodifiableMap(availability.toMap())
    val enabled: Set<FunctionGraphOverlayCategory> = Collections.unmodifiableSet(enabled.toSet())

    init {
        require(availability.keys.containsAll(FunctionGraphOverlayCategory.entries))
        require(enabled.all { availability[it] in setOf(FunctionGraphOverlayAvailability.AVAILABLE, FunctionGraphOverlayAvailability.PARTIAL) })
    }

    companion object {
        fun incompatible(reference: FunctionGraphAnalysisReference?) = FunctionGraphOverlayState(
            analysisReference = reference,
            availability = FunctionGraphOverlayCategory.entries.associateWith { FunctionGraphOverlayAvailability.INCOMPATIBLE_CONTEXT }
        )
    }
}

/** Explicit handoff prevents a direct graph opening from inheriting an older analysis context. */
class FunctionGraphNavigationViewModel : ViewModel() {
    private val mutableContext = MutableStateFlow(FunctionGraphOpenContext.GENERAL)
    val context = mutableContext.asStateFlow()
    private val mutableOverlayState = MutableStateFlow(FunctionGraphOverlayState())
    val overlayState = mutableOverlayState.asStateFlow()

    fun openGeneral() {
        mutableOverlayState.value = FunctionGraphOverlayState()
        mutableContext.value = FunctionGraphOpenContext.GENERAL
    }
    fun openAnalysis(context: FunctionGraphOpenContext) {
        require(context.mode == FunctionGraphMode.ANALYSIS)
        mutableOverlayState.value = FunctionGraphOverlayState(context.analysis)
        mutableContext.value = context
    }

    fun updateOverlayAvailability(
        reference: FunctionGraphAnalysisReference?,
        availability: Map<FunctionGraphOverlayCategory, FunctionGraphOverlayAvailability>,
        compatible: Boolean
    ) {
        val contextReference = mutableContext.value.analysis
        if (mutableContext.value.mode != FunctionGraphMode.ANALYSIS || reference != contextReference) return
        val effective = if (compatible) availability else FunctionGraphOverlayCategory.entries.associateWith {
            FunctionGraphOverlayAvailability.INCOMPATIBLE_CONTEXT
        }
        val old = mutableOverlayState.value
        val retained = if (old.analysisReference == reference && compatible) old.enabled else emptySet()
        val enabled = retained.filterTo(mutableSetOf()) { effective[it] in setOf(
            FunctionGraphOverlayAvailability.AVAILABLE, FunctionGraphOverlayAvailability.PARTIAL
        ) }
        mutableOverlayState.value = FunctionGraphOverlayState(reference, effective, enabled)
    }

    fun setOverlayEnabled(category: FunctionGraphOverlayCategory, enabled: Boolean) {
        val current = mutableOverlayState.value
        val available = current.availability[category] in setOf(
            FunctionGraphOverlayAvailability.AVAILABLE, FunctionGraphOverlayAvailability.PARTIAL
        )
        val next = current.enabled.toMutableSet()
        if (enabled && available) next += category else next -= category
        mutableOverlayState.value = FunctionGraphOverlayState(current.analysisReference, current.availability, next)
    }
}
