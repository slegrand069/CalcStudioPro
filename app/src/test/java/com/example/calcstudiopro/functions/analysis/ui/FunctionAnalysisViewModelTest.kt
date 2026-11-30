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
import com.example.calcstudiopro.functions.graph.FunctionGraphAnalysisType
import com.example.calcstudiopro.functions.graph.FunctionGraphMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun graphHandoffExistsOnlyForCurrentAvailableOrPartialAnalysisContext() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val source = study(FunctionSlotId.F1 to "sin(a*x)", FunctionSlotId.F2 to "0")
            vm.search(source, FunctionSlotId.F1, null, -5.0, 5.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val roots = vm.graphOpenContext(source)!!
            assertEquals(FunctionGraphMode.ANALYSIS, roots.mode)
            assertEquals(listOf(FunctionSlotId.F1), roots.functionIds)
            assertEquals(FunctionGraphAnalysisType.ROOTS, roots.analysis!!.type)
            assertTrue(vm.isGraphContextCurrent(roots, source))
            val rootOverlays = vm.graphOverlayRenderModel(roots, source)!!
            assertEquals(setOf(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.ROOTS), rootOverlays.points.map { it.category }.toSet())
            assertTrue(rootOverlays.points.all { it.y == 0.0 && it.status == com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY })

            vm.search(source, FunctionSlotId.F1, FunctionSlotId.F2, -5.0, 5.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val intersections = vm.graphOpenContext(source)!!
            assertEquals(listOf(FunctionSlotId.F1, FunctionSlotId.F2), intersections.functionIds)
            assertEquals(FunctionGraphAnalysisType.INTERSECTIONS, intersections.analysis!!.type)
            assertTrue(vm.isGraphContextCurrent(intersections, source))
            assertFalse(vm.isGraphContextCurrent(intersections, source.withAngleMode(com.example.calcstudiopro.domain.functions.FunctionAngleMode.DEG)))
            assertFalse(vm.isGraphContextCurrent(intersections, study(FunctionSlotId.F1 to "sin(a*x)", FunctionSlotId.F2 to "1")))
            assertFalse(vm.isGraphContextCurrent(intersections,
                (source.withParameter('a', 2.0) as StudyParameterUpdate.Updated).study))

            val overlays = vm.graphOverlayState(intersections, source)
            assertTrue(overlays.enabled.isEmpty())
            assertTrue(overlays.availability[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.INTERSECTIONS]
                in setOf(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                    com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.PARTIAL))
            val intersectionMarkers = vm.graphOverlayRenderModel(intersections, source)!!
            assertEquals(6, intersectionMarkers.points.size)
            assertEquals(3, intersectionMarkers.points.count { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.ROOTS })
            assertEquals(3, intersectionMarkers.points.count { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.INTERSECTIONS })
            assertTrue(vm.isGraphContextCurrent(roots, source)) // The earlier result remains retained for this compatible context.
        } finally { scope.cancel() }
    }

    @Test fun realStudyAndTangentResultsFeedExtremaInflectionAndHorizontalVerticalLines() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val cubic = study(FunctionSlotId.F1 to "x^3-3x")
            vm.study(cubic, FunctionSlotId.F1, -4.0, 4.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val studyContext = vm.graphOpenContext(cubic)!!
            val studyOverlays = vm.graphOverlayRenderModel(studyContext, cubic)!!
            assertTrue(studyOverlays.points.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.EXTREMA && it.x == -1.0 && it.y == 2.0 &&
                it.status == com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus.DETECTED_NUMERICALLY &&
                it.confidence == com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayConfidence.SAMPLED_EVIDENCE })
            assertTrue(studyOverlays.points.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.EXTREMA && it.x == 1.0 && it.y == -2.0 &&
                it.status == com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus.DETECTED_NUMERICALLY &&
                it.confidence == com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayConfidence.SAMPLED_EVIDENCE })
            assertTrue(studyOverlays.points.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.INFLECTIONS && it.x == 0.0 && it.y == 0.0 && it.confidence == com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayConfidence.SAMPLED_EVIDENCE })

            val cube = study(FunctionSlotId.F1 to "x^3")
            vm.point(cube, FunctionSlotId.F1, 0.0, tangent = true)
            awaitAvailable(vm)
            val tangentContext = vm.graphOpenContext(cube)!!
            val tangentOverlays = vm.graphOverlayRenderModel(tangentContext, cube)!!
            assertTrue(tangentOverlays.lines.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.TANGENT && it.equation is com.example.calcstudiopro.domain.functions.analysis.LineEquation.Horizontal })
            assertTrue(tangentOverlays.lines.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.NORMAL && it.equation is com.example.calcstudiopro.domain.functions.analysis.LineEquation.Vertical })
        } finally { scope.cancel() }
    }

    @Test fun retainedAnalysisResultCacheIsBounded() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope, executorOverride = { request, _ ->
            FunctionAnalysisResultPayload.Search(fakeSearch(request as FunctionAnalysisRequest.Search, SearchStopReason.COMPLETED_NUMERICALLY))
        })
        try {
            repeat(31) { index ->
                val extent = index + 1.0
                val source = study(FunctionSlotId.F1 to "x")
                vm.search(source, FunctionSlotId.F1, null, -extent, extent, RootSearchLevel.RAPIDE)
                awaitAvailable(vm)
            }
            val field = FunctionAnalysisViewModel::class.java.getDeclaredField("retainedResults").apply { isAccessible = true }
            assertEquals(30, (field.get(vm) as Map<*, *>).size)
        } finally { scope.cancel() }
    }

    @Test fun compatibleRootSearchAndFunctionStudyResultsRemainAvailableTogether() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val cubic = study(FunctionSlotId.F1 to "x^3-3x", FunctionSlotId.F2 to "x")
            vm.search(cubic, FunctionSlotId.F1, null, -3.0, 3.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val contextOpenedFromRoots = vm.graphOpenContext(cubic)!!
            vm.study(cubic, FunctionSlotId.F1, -3.0, 3.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)

            val contextOpenedFromStudy = vm.graphOpenContext(cubic)!!
            val availability = vm.graphOverlayState(contextOpenedFromStudy, cubic).availability
            assertEquals(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                availability[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.ROOTS])
            assertEquals(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                availability[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.EXTREMA])
            val renderModel = vm.graphOverlayRenderModel(contextOpenedFromStudy, cubic)!!
            assertTrue(renderModel.points.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.ROOTS && it.x == 0.0 })
            assertTrue(renderModel.points.first { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.ROOTS }.analyzedInterval == SearchInterval(-3.0, 3.0))
            assertTrue(renderModel.points.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.EXTREMA && it.x == -1.0 && it.y == 2.0 })
            assertTrue(renderModel.points.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.EXTREMA && it.x == 1.0 && it.y == -2.0 })
            assertTrue(vm.isGraphContextCurrent(contextOpenedFromRoots, cubic))

            vm.point(cubic, FunctionSlotId.F1, 2.0, tangent = true)
            awaitAvailable(vm)
            vm.search(cubic, FunctionSlotId.F1, null, -3.0, 3.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val contextAfterReturningToRoots = vm.graphOpenContext(cubic)!!
            val allAvailable = vm.graphOverlayState(contextAfterReturningToRoots, cubic).availability
            assertEquals(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                allAvailable[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.ROOTS])
            assertEquals(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                allAvailable[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.EXTREMA])
            assertEquals(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                allAvailable[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.INFLECTIONS])
            assertEquals(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                allAvailable[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.TANGENT])
            assertEquals(com.example.calcstudiopro.functions.graph.FunctionGraphOverlayAvailability.AVAILABLE,
                allAvailable[com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.NORMAL])
            val combined = vm.graphOverlayRenderModel(contextAfterReturningToRoots, cubic)!!
            assertTrue(combined.lines.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.TANGENT })
            assertTrue(combined.lines.any { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.NORMAL })

        } finally { scope.cancel() }
    }

    @Test fun changedMathContextPurgesRetainedOverlayResultsAndDoesNotReuseThemAfterRevert() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val original = study(FunctionSlotId.F1 to "x^2-1")
            vm.search(original, FunctionSlotId.F1, null, -2.0, 2.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val oldGraphContext = vm.graphOpenContext(original)!!
            val changed = (original.withDraft(FunctionSlotId.F1, "x^2-2").validateFunction(FunctionSlotId.F1, engine)
                as StudyValidationResult.Accepted).study
            vm.observe(changed, "new-math")
            assertFalse(vm.isGraphContextCurrent(oldGraphContext, changed))
            vm.observe(original, "restored-math")
            assertFalse(vm.isGraphContextCurrent(oldGraphContext, original))
        } finally { scope.cancel() }
    }

    @Test fun changingOnlyTangentAbscissaReplacesThePreviousGraphLine() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val cubic = study(FunctionSlotId.F1 to "x^3-3x")
            vm.point(cubic, FunctionSlotId.F1, 0.0, tangent = true)
            awaitAvailable(vm)
            vm.point(cubic, FunctionSlotId.F1, 1.0, tangent = true)
            awaitAvailable(vm)
            val context = vm.graphOpenContext(cubic)!!
            val tangentLines = vm.graphOverlayRenderModel(context, cubic)!!.lines
                .filter { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.TANGENT }
            assertEquals(1, tangentLines.size)
            assertTrue(tangentLines.single().equation is com.example.calcstudiopro.domain.functions.analysis.LineEquation.Horizontal)
            assertEquals(-2.0, (tangentLines.single().equation as com.example.calcstudiopro.domain.functions.analysis.LineEquation.Horizontal).y, 0.0)
        } finally { scope.cancel() }
    }

    @Test fun changingOneFunctionInvalidatesItsResultsButPreservesTheOtherFunctionResults() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val original = study(FunctionSlotId.F1 to "x^2-1", FunctionSlotId.F2 to "x")
            vm.search(original, FunctionSlotId.F2, null, -2.0, 2.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val secondFunctionContext = vm.graphOpenContext(original)!!
            vm.search(original, FunctionSlotId.F1, null, -2.0, 2.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val firstFunctionContext = vm.graphOpenContext(original)!!
            vm.search(original, FunctionSlotId.F1, FunctionSlotId.F2, -2.0, 2.0, RootSearchLevel.STANDARD)
            awaitAvailable(vm)
            val intersectionContext = vm.graphOpenContext(original)!!

            val changed = (original.withDraft(FunctionSlotId.F1, "x^2-2").validateFunction(FunctionSlotId.F1, engine)
                as StudyValidationResult.Accepted).study
            vm.observe(changed, "changed-f1")

            assertTrue(vm.isGraphContextCurrent(secondFunctionContext, changed))
            assertFalse(vm.isGraphContextCurrent(firstFunctionContext, changed))
            assertFalse(vm.isGraphContextCurrent(intersectionContext, changed))
            val preserved = vm.graphOverlayRenderModel(secondFunctionContext, changed)!!
            assertTrue(preserved.points.all { it.functionIds == listOf(FunctionSlotId.F2) })
        } finally { scope.cancel() }
    }

    @Test fun changingAnUnrelatedThirdFunctionKeepsIntersectionAnalysisCompatible() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val original = study(FunctionSlotId.F1 to "x^2", FunctionSlotId.F2 to "2", FunctionSlotId.F3 to "x")
            vm.search(original, FunctionSlotId.F1, FunctionSlotId.F2, -3.0, 3.0, RootSearchLevel.STANDARD)
            val intersections = awaitAvailable(vm) as FunctionAnalysisResultPayload.Intersections
            assertEquals(2, intersections.points.size)
            val context = vm.graphOpenContext(original)!!

            val changedThird = (original.withDraft(FunctionSlotId.F3, "x+1").validateFunction(FunctionSlotId.F3, engine)
                as StudyValidationResult.Accepted).study
            vm.observe(changedThird, "unrelated-f3-edit")

            assertTrue(vm.isGraphContextCurrent(context, changedThird))
            val overlays = vm.graphOverlayRenderModel(context, changedThird)!!
            val points = overlays.points.filter { it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.INTERSECTIONS }
            assertEquals(2, points.size)
            assertTrue(points.all { it.functionIds == listOf(FunctionSlotId.F1, FunctionSlotId.F2) })
        } finally { scope.cancel() }
    }

    @Test fun uncertainEndpointRootsReachAnalysisGraphAsPartialUncertainMarkers() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope)
        try {
            val source = study(FunctionSlotId.F1 to "sin(20*x)")
            vm.search(source, FunctionSlotId.F1, null, -kotlin.math.PI, kotlin.math.PI, RootSearchLevel.STANDARD)
            val payload = awaitAvailable(vm) as FunctionAnalysisResultPayload.Search
            assertTrue(payload.result.isPartial)
            assertEquals(2, payload.result.uncertainCandidates.count { kotlin.math.abs(kotlin.math.abs(it.x) - kotlin.math.PI) < 1e-7 })

            val context = vm.graphOpenContext(source)!!
            assertTrue(context.analysis!!.partial)
            val endpointMarkers = vm.graphOverlayRenderModel(context, source)!!.points.filter {
                it.category == com.example.calcstudiopro.functions.graph.FunctionGraphOverlayCategory.ROOTS &&
                    kotlin.math.abs(kotlin.math.abs(it.x) - kotlin.math.PI) < 1e-7
            }
            assertEquals(2, endpointMarkers.size)
            assertTrue(endpointMarkers.all {
                it.status == com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus.UNCERTAIN && it.searchPartial
            })
        } finally { scope.cancel() }
    }

    @Test fun aValidatedRootRemainsValidatedInsideAPartialSearchOverlay() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = FunctionAnalysisViewModel(scopeOverride = scope, executorOverride = { request, _ ->
            if (request is FunctionAnalysisRequest.Search) {
                FunctionAnalysisResultPayload.Search(fakeSearch(request, SearchStopReason.BUDGET_EXHAUSTED))
            } else null
        })
        try {
            val source = study(FunctionSlotId.F1 to "x")
            vm.search(source, FunctionSlotId.F1, null, -1.0, 1.0, RootSearchLevel.RAPIDE)
            awaitAvailable(vm)
            val context = vm.graphOpenContext(source)!!
            val overlays = vm.graphOverlayRenderModel(context, source)!!
            assertTrue(context.analysis!!.partial)
            assertEquals(1, overlays.points.size)
            assertEquals(com.example.calcstudiopro.functions.graph.render.FunctionGraphOverlayPointStatus.VALIDATED_NUMERICALLY,
                overlays.points.single().status)
            assertTrue(overlays.points.single().searchPartial)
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
            vm.observe(nextStudy, "new-study-context")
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
