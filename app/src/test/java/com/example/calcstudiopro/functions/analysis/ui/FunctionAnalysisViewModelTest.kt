package com.example.calcstudiopro.functions.analysis.ui

import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.domain.functions.analysis.CandidateValidation
import com.example.calcstudiopro.domain.functions.analysis.NonIsolatedSolutions
import com.example.calcstudiopro.domain.functions.analysis.RootDiscoveryMethod
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import com.example.calcstudiopro.domain.functions.analysis.RootSearchResult
import com.example.calcstudiopro.domain.functions.analysis.RootSearchStatistics
import com.example.calcstudiopro.domain.functions.analysis.RootSolution
import com.example.calcstudiopro.domain.functions.analysis.SearchInterval
import com.example.calcstudiopro.domain.functions.analysis.SearchStopReason
import com.example.calcstudiopro.functions.domain.FunctionColor
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.domain.StudyParameterUpdate
import com.example.calcstudiopro.functions.domain.StudyValidationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class FunctionAnalysisViewModelTest {
    private val engine = MathExpressionEngine()

    @Test fun mathIdentityIgnoresDraftAndGraphPresentationButTracksRelevantInputs() {
        val base = study(FunctionSlotId.F1 to "sin(a*x)")
        fun identity(source: FunctionStudy) = FunctionAnalysisIdentity.point(
            source.analysisContextSnapshot(setOf(FunctionSlotId.F1)), FunctionSlotId.F1, 2.0, false
        )
        val original = identity(base)
        val presentationOnly = base.withColor(FunctionSlotId.F1, FunctionColor.GREEN)
            .withVisibility(FunctionSlotId.F1, false)
            .withDraft(FunctionSlotId.F1, "x^2")
        assertEquals(original, identity(presentationOnly))
        val parameterChanged = (base.withParameter('a', 3.0) as StudyParameterUpdate.Updated).study
        assertTrue(original != identity(parameterChanged))
        assertTrue(original != identity(base.withAngleMode(com.example.calcstudiopro.domain.functions.FunctionAngleMode.DEG)))
    }

    @Test fun rootAndIntersectionRequestsUseRealCompiledExpressionsAndReturnCoordinates() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            var study = study(FunctionSlotId.F1 to "x^2-4", FunctionSlotId.F2 to "2")
            vm.search(study, FunctionSlotId.F1, null, -5.0, 5.0, RootSearchLevel.STANDARD)
            val roots = awaitAvailable(vm) as FunctionAnalysisResultPayload.Search
            assertEquals(2, roots.result.solutions.size)
            assertEquals(-2.0, roots.result.solutions[0].x, 1e-7)
            assertEquals(2.0, roots.result.solutions[1].x, 1e-7)

            study = study(FunctionSlotId.F1 to "x^2", FunctionSlotId.F2 to "2")
            vm.search(study, FunctionSlotId.F1, FunctionSlotId.F2, -3.0, 3.0, RootSearchLevel.STANDARD)
            val intersections = awaitAvailable(vm) as FunctionAnalysisResultPayload.Intersections
            assertEquals(2, intersections.points.size)
            assertEquals(-kotlin.math.sqrt(2.0), intersections.points[0].x, 1e-7)
            assertEquals(2.0, intersections.points[0].y!!, 1e-7)
            assertEquals(kotlin.math.sqrt(2.0), intersections.points[1].x, 1e-7)
            assertEquals(2.0, intersections.points[1].y!!, 1e-7)
        } finally { scope.cancel() }
    }

    @Test fun functionStudyAndPointwiseEnginesPublishTheirTypedResults() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val cubic = study(FunctionSlotId.F1 to "x^3-3x")
            vm.study(cubic, FunctionSlotId.F1, -5.0, 5.0, RootSearchLevel.STANDARD)
            val studyResult = awaitAvailable(vm) as FunctionAnalysisResultPayload.Study
            assertEquals(-5.0, studyResult.result.interval.minimum, 0.0)
            assertTrue(studyResult.result.points.any { it.x == -1.0 })
            assertTrue(studyResult.result.points.any { it.x == 1.0 })

            val square = study(FunctionSlotId.F1 to "x^2")
            vm.point(square, FunctionSlotId.F1, 2.0, tangent = false)
            val derivatives = awaitAvailable(vm) as FunctionAnalysisResultPayload.Derivatives
            assertEquals(4.0, (derivatives.result.value as com.example.calcstudiopro.domain.functions.ExpressionEvaluation.Success).value, 0.0)
            assertEquals(4.0, (derivatives.result.firstDerivative as com.example.calcstudiopro.domain.functions.DerivativeEvaluation.Value).value, 0.0)
            assertEquals(2.0, (derivatives.result.secondDerivative as com.example.calcstudiopro.domain.functions.DerivativeEvaluation.Value).value, 0.0)

            vm.point(square, FunctionSlotId.F1, 2.0, tangent = true)
            val tangent = awaitAvailable(vm) as FunctionAnalysisResultPayload.TangentNormal
            assertEquals(4.0, tangent.result.contactPoint!!.y, 0.0)
            assertEquals(4.0, tangent.result.tangent.slope!!, 0.0)
            assertEquals(-0.25, tangent.result.normal.slope!!, 0.0)
        } finally { scope.cancel() }
    }

    @Test fun replacedRequestCannotPublishAndLatestRequestWins() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val startedFirst = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val calls = AtomicInteger()
        val vm = FunctionAnalysisViewModel(scopeOverride = scope, executorOverride = { request, _ ->
            if (calls.incrementAndGet() == 1) {
                startedFirst.countDown()
                releaseFirst.await(5, TimeUnit.SECONDS)
            }
            FunctionAnalysisResultPayload.Search(fakeSearch(request as FunctionAnalysisRequest.Search, SearchStopReason.COMPLETED_NUMERICALLY))
        })
        try {
            val source = study(FunctionSlotId.F1 to "x")
            vm.search(source, FunctionSlotId.F1, null, -2.0, 2.0, RootSearchLevel.STANDARD)
            assertTrue(startedFirst.await(5, TimeUnit.SECONDS))
            vm.search(source, FunctionSlotId.F1, null, -1.0, 1.0, RootSearchLevel.RAPIDE)
            releaseFirst.countDown()
            val accepted = awaitAvailable(vm)
            val acceptedRequest = (vm.state.value as FunctionAnalysisUiState.Available).request
            assertEquals(RootSearchLevel.RAPIDE, (acceptedRequest as FunctionAnalysisRequest.Search).level)
            assertTrue(accepted is FunctionAnalysisResultPayload.Search)
            assertEquals(acceptedRequest.requestId, (vm.state.value as FunctionAnalysisUiState.Available).request.requestId)
        } finally { releaseFirst.countDown(); scope.cancel() }
    }

    @Test fun changingStudyCancelsAndIsolatesAnInFlightResult() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope, executorOverride = { request, _ ->
            started.countDown()
            try {
                release.await(5, TimeUnit.SECONDS)
                FunctionAnalysisResultPayload.Search(fakeSearch(request as FunctionAnalysisRequest.Search, SearchStopReason.COMPLETED_NUMERICALLY))
            } finally { finished.countDown() }
        })
        try {
            val previousStudy = study(FunctionSlotId.F1 to "x")
            vm.search(previousStudy, FunctionSlotId.F1, null, -1.0, 1.0, RootSearchLevel.STANDARD)
            assertTrue(started.await(5, TimeUnit.SECONDS))
            val nextStudy = study(FunctionSlotId.F1 to "x^2")
            vm.observe(nextStudy.id.toString(), "new-study-context")
            release.countDown()
            assertTrue(finished.await(5, TimeUnit.SECONDS))
            assertTrue(vm.state.value is FunctionAnalysisUiState.NoResult)
        } finally { release.countDown(); scope.cancel() }
    }

    @Test fun cancellationKeepsOnlyPartialResultsActuallyReturnedByTheEngine() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope, executorOverride = { request, token ->
            started.countDown()
            release.await(5, TimeUnit.SECONDS)
            val search = request as FunctionAnalysisRequest.Search
            val stop = if (token.get()) SearchStopReason.CANCELLED else SearchStopReason.COMPLETED_NUMERICALLY
            FunctionAnalysisResultPayload.Search(fakeSearch(search, stop))
        })
        try {
            vm.search(study(FunctionSlotId.F1 to "x"), FunctionSlotId.F1, null, -1.0, 1.0, RootSearchLevel.STANDARD)
            assertTrue(started.await(5, TimeUnit.SECONDS))
            vm.cancel()
            release.countDown()
            val partial = withTimeout(5_000) { vm.state.first { it is FunctionAnalysisUiState.Partial } }
            assertEquals(SearchStopReason.CANCELLED, ((partial as FunctionAnalysisUiState.Partial).result as FunctionAnalysisResultPayload.Search).result.stopReason)
        } finally { release.countDown(); scope.cancel() }
    }

    private suspend fun awaitAvailable(vm: FunctionAnalysisViewModel): FunctionAnalysisResultPayload =
        withTimeout(10_000) { vm.state.first { it is FunctionAnalysisUiState.Available || it is FunctionAnalysisUiState.Partial } }
            .let { state -> when (state) {
                is FunctionAnalysisUiState.Available -> state.result
                is FunctionAnalysisUiState.Partial -> state.result
                else -> error("Unexpected analysis state: $state")
            } }

    private fun study(vararg expressions: Pair<FunctionSlotId, String>): FunctionStudy {
        var study = FunctionStudy.newWorkingSession()
        expressions.forEach { (slot, source) ->
            val candidate = study.withDraft(slot, source).validateFunction(slot, engine)
            study = (candidate as StudyValidationResult.Accepted).study
        }
        return study
    }

    private fun fakeSearch(request: FunctionAnalysisRequest.Search, stop: SearchStopReason): RootSearchResult = RootSearchResult(
        interval = SearchInterval(request.minimumX, request.maximumX),
        solutions = listOf(RootSolution(0.0, 0.0, CandidateValidation.VALIDATED_NUMERICALLY, RootDiscoveryMethod.EXACT_SAMPLE)),
        uncertainCandidates = emptyList(), unresolvedZones = emptyList(), stopReason = stop,
        nonIsolatedSolutions = NonIsolatedSolutions.NOT_SUSPECTED,
        statistics = RootSearchStatistics(1, 3, request.level.workBudget, 1, 1, 1), message = "résultat contrôlé"
    )
}
