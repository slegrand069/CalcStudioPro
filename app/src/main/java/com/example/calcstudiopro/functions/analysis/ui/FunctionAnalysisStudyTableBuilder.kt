package com.example.calcstudiopro.functions.analysis.ui

import com.example.calcstudiopro.domain.functions.analysis.CurvatureKind
import com.example.calcstudiopro.domain.functions.analysis.DifferentiatedOrder
import com.example.calcstudiopro.domain.functions.analysis.DomainBoundaryKind
import com.example.calcstudiopro.domain.functions.analysis.FunctionNumericalStudyResult
import com.example.calcstudiopro.domain.functions.analysis.InflectionKind
import com.example.calcstudiopro.domain.functions.analysis.StudyInterval
import com.example.calcstudiopro.domain.functions.analysis.StudyPointKind
import com.example.calcstudiopro.domain.functions.analysis.StudyValue
import com.example.calcstudiopro.domain.functions.analysis.StudyValueStatus
import com.example.calcstudiopro.domain.functions.analysis.VariationKind
import kotlin.math.abs

/** Presentation columns for independently partitioned mathematical tables. */
data class FunctionAnalysisStudyTables(
    val variation: List<FunctionAnalysisMathColumn>,
    val curvature: List<FunctionAnalysisMathColumn>
)

/** Converts the F4.3 result without changing its classifications or treating evidence as proof. */
object FunctionAnalysisStudyTableBuilder {
    fun build(
        result: FunctionNumericalStudyResult,
        formatNumber: (Double) -> String = Double::toString
    ): FunctionAnalysisStudyTables = FunctionAnalysisStudyTables(
        variation = buildTable(result, TableKind.VARIATION, formatNumber),
        curvature = buildTable(result, TableKind.CURVATURE, formatNumber)
    )

    private enum class TableKind { VARIATION, CURVATURE }

    private fun buildTable(
        result: FunctionNumericalStudyResult,
        tableKind: TableKind,
        formatNumber: (Double) -> String
    ): List<FunctionAnalysisMathColumn> {
        val points = result.points.sortedBy { it.x }
        val forced = linkedSetOf(result.interval.minimum, result.interval.maximum)
        result.domainBoundaries.forEach { forced += it.x }
        result.domainComponentsObserved.forEach { forced += it.minimum; forced += it.maximum }
        result.uncertainDomainZones.forEach { forced += it.interval.minimum; forced += it.interval.maximum }
        result.unresolvedAnalysisZones.forEach { forced += it.interval.minimum; forced += it.interval.maximum }

        when (tableKind) {
            TableKind.VARIATION -> {
                points.forEach { forced += it.x }
                result.derivativeZeroRegions.filter { it.order == DifferentiatedOrder.FIRST }
                    .forEach { forced += it.interval.minimum; forced += it.interval.maximum }
            }
            TableKind.CURVATURE -> {
                result.inflections.forEach { forced += it.x }
                points.filter { point ->
                    point.kind == StudyPointKind.NON_DIFFERENTIABLE_CANDIDATE ||
                        point.kind == StudyPointKind.INDETERMINATE || point.secondDerivative.status != StudyValueStatus.FINITE
                }.forEach { forced += it.x }
                result.derivativeZeroRegions.filter { it.order == DifferentiatedOrder.SECOND }
                    .forEach { forced += it.interval.minimum; forced += it.interval.maximum }
            }
        }

        val allCuts = (forced + result.intervals.flatMap { listOf(it.interval.minimum, it.interval.maximum) })
            .filter { it.isFinite() && it in result.interval.minimum..result.interval.maximum }
            .distinct().sorted()
        val cuts = allCuts.filterIndexed { index, x ->
            index == 0 || index == allCuts.lastIndex || x in forced || !canMergeAcross(result.intervals, x, tableKind)
        }

        return buildList {
            cuts.forEachIndexed { index, x ->
                val point = points.firstOrNull { it.x.toBits() == x.toBits() }
                val boundary = result.domainBoundaries.firstOrNull { it.x.toBits() == x.toBits() }
                val inflection = result.inflections.firstOrNull { it.x.toBits() == x.toBits() }
                val observed = result.observedFunctionValues.firstOrNull { it.x.toBits() == x.toBits() }
                val value = point?.functionValue ?: boundary?.functionValue ?: inflection?.functionValue
                    ?: observed?.let { StudyValue(it.value, it.status) }
                val firstDerivative = point?.firstDerivative ?: inflection?.firstDerivative
                val secondDerivative = point?.secondDerivative ?: secondDerivativeAt(result, x)
                val excluded = boundary?.kind == DomainBoundaryKind.EXCLUDED || boundary?.kind == DomainBoundaryKind.DISCONTINUITY
                val inflectionConfirmed = inflection != null && inflection.kind != InflectionKind.INDETERMINATE
                val pointClass = when {
                    excluded -> FunctionAnalysisPointClassification.DOMAIN_BREAK
                    boundary?.kind == DomainBoundaryKind.UNCERTAIN -> FunctionAnalysisPointClassification.UNCERTAIN
                    inflectionConfirmed -> FunctionAnalysisPointClassification.INFLECTION
                    inflection != null -> FunctionAnalysisPointClassification.UNCERTAIN
                    point?.position == com.example.calcstudiopro.domain.functions.analysis.ExtremaPosition.DOMAIN_BOUNDARY -> FunctionAnalysisPointClassification.DOMAIN_BOUNDARY
                    point?.kind == StudyPointKind.INDETERMINATE -> FunctionAnalysisPointClassification.UNCERTAIN
                    point?.kind == StudyPointKind.NON_DIFFERENTIABLE_CANDIDATE ||
                        (tableKind == TableKind.VARIATION && point?.firstDerivative?.status != null && point.firstDerivative.status != StudyValueStatus.FINITE) ||
                        (tableKind == TableKind.CURVATURE && point?.secondDerivative?.status != null && point.secondDerivative.status != StudyValueStatus.FINITE) -> FunctionAnalysisPointClassification.INDETERMINATE
                    else -> FunctionAnalysisPointClassification.REGULAR
                }
                val inflectionText = when {
                    inflectionConfirmed -> "Inflexion*"
                    inflection != null -> "Candidat ?"
                    else -> ""
                }
                val diagnostic = when {
                    inflection != null -> buildString {
                        append(if (inflectionConfirmed) "Inflexion détectée numériquement" else "Candidat d’inflexion incertain")
                        append(" · confiance : ").append(inflection.confidence.name)
                        inflection.diagnostic?.let { append(" · ").append(it) }
                    }
                    else -> boundary?.diagnostic ?: point?.diagnostic
                }

                add(FunctionAnalysisMathColumn(
                    kind = FunctionAnalysisMathColumnKind.POINT,
                    xLabel = formatNumber(x),
                    derivative = firstDerivative?.let(::displayDerivative).orEmpty(),
                    secondDerivative = secondDerivative?.let(::displayDerivative).orEmpty(),
                    functionValue = if (excluded) "∅" else value?.let { displayStudyValue(it, formatNumber) }.orEmpty(),
                    curvature = if (tableKind == TableKind.CURVATURE) inflectionText else "",
                    pointClassification = pointClass,
                    accessibleStatus = diagnostic
                ))

                if (index < cuts.lastIndex) {
                    val next = cuts[index + 1]
                    val component = result.domainComponentsObserved.any { x >= it.minimum && next <= it.maximum }
                    val domainUncertain = result.uncertainDomainZones.any { it.interval.minimum < next && it.interval.maximum > x }
                    val analysisUncertain = result.unresolvedAnalysisZones.any { it.interval.minimum < next && it.interval.maximum > x }
                    when {
                        !component -> add(FunctionAnalysisMathColumn(
                            kind = FunctionAnalysisMathColumnKind.DOMAIN_BREAK,
                            xLabel = if (domainUncertain) "Domaine ?" else "Domaine",
                            pointClassification = FunctionAnalysisPointClassification.DOMAIN_BREAK,
                            accessibleStatus = if (domainUncertain) "Composantes du domaine observé séparées; appartenance à la zone intermédiaire incertaine" else "Composantes du domaine observé séparées"
                        ))
                        domainUncertain -> add(intervalColumn(tableKind, FunctionAnalysisIntervalClassification.UNCERTAIN, "Domaine incertain"))
                        else -> {
                            val models = result.intervals.filter { it.interval.minimum < next && it.interval.maximum > x }
                                .sortedBy { it.interval.minimum }
                            val model = models.firstOrNull()
                            val classification = if (analysisUncertain) FunctionAnalysisIntervalClassification.UNCERTAIN
                                else model?.let { it.classification(tableKind) } ?: FunctionAnalysisIntervalClassification.UNCERTAIN
                            val compatible = covers(models, x, next) && models.all {
                                it.classification(tableKind) == model?.classification(tableKind) &&
                                    it.confidence == model?.confidence && it.diagnostic == model?.diagnostic
                            }
                            val finalClassification = if (compatible) classification else FunctionAnalysisIntervalClassification.UNCERTAIN
                            val status = when {
                                analysisUncertain -> "Classification numérique incertaine"
                                !compatible -> "Couverture ou classifications incompatibles dans cet intervalle"
                                else -> model?.diagnostic
                            }
                            add(intervalColumn(tableKind, finalClassification, status))
                        }
                    }
                }
            }
        }
    }

    private fun canMergeAcross(intervals: List<StudyInterval>, x: Double, kind: TableKind): Boolean {
        val left = intervals.filter { it.interval.maximum == x }.maxByOrNull { it.interval.minimum } ?: return false
        val right = intervals.filter { it.interval.minimum == x }.minByOrNull { it.interval.maximum } ?: return false
        return left.classification(kind) == right.classification(kind) &&
            left.confidence == right.confidence && left.diagnostic == right.diagnostic
    }

    private fun covers(models: List<StudyInterval>, minimum: Double, maximum: Double): Boolean {
        if (models.isEmpty()) return false
        var coveredThrough = minimum
        for (model in models) {
            if (model.interval.minimum > coveredThrough) return false
            if (model.interval.maximum > coveredThrough) coveredThrough = model.interval.maximum
            if (coveredThrough >= maximum) return true
        }
        return false
    }

    private fun StudyInterval.classification(kind: TableKind): FunctionAnalysisIntervalClassification = when (kind) {
        TableKind.VARIATION -> when (variation) {
            VariationKind.STRICTLY_INCREASING, VariationKind.NON_DECREASING -> FunctionAnalysisIntervalClassification.INCREASING
            VariationKind.STRICTLY_DECREASING, VariationKind.NON_INCREASING -> FunctionAnalysisIntervalClassification.DECREASING
            VariationKind.CONSTANT -> FunctionAnalysisIntervalClassification.CONSTANT
            VariationKind.UNDEFINED -> FunctionAnalysisIntervalClassification.OUT_OF_DOMAIN
            VariationKind.INDETERMINATE -> FunctionAnalysisIntervalClassification.INDETERMINATE
        }
        TableKind.CURVATURE -> when (curvature) {
            CurvatureKind.CONVEX -> FunctionAnalysisIntervalClassification.CONVEX
            CurvatureKind.CONCAVE -> FunctionAnalysisIntervalClassification.CONCAVE
            CurvatureKind.AFFINE -> FunctionAnalysisIntervalClassification.AFFINE
            CurvatureKind.UNDEFINED -> FunctionAnalysisIntervalClassification.OUT_OF_DOMAIN
            CurvatureKind.INDETERMINATE -> FunctionAnalysisIntervalClassification.INDETERMINATE
        }
    }

    private fun intervalColumn(
        kind: TableKind,
        classification: FunctionAnalysisIntervalClassification,
        diagnostic: String?
    ): FunctionAnalysisMathColumn = when (kind) {
        TableKind.VARIATION -> FunctionAnalysisMathColumn(
            kind = FunctionAnalysisMathColumnKind.INTERVAL,
            derivative = when (classification) {
                FunctionAnalysisIntervalClassification.INCREASING -> "+"
                FunctionAnalysisIntervalClassification.DECREASING -> "−"
                FunctionAnalysisIntervalClassification.CONSTANT -> "0"
                FunctionAnalysisIntervalClassification.OUT_OF_DOMAIN -> "∅"
                else -> "?"
            },
            variation = when (classification) {
                FunctionAnalysisIntervalClassification.INCREASING -> "↗"
                FunctionAnalysisIntervalClassification.DECREASING -> "↘"
                FunctionAnalysisIntervalClassification.CONSTANT -> "→"
                FunctionAnalysisIntervalClassification.OUT_OF_DOMAIN -> "∅"
                else -> "?"
            },
            intervalClassification = classification,
            accessibleStatus = diagnostic
        )
        TableKind.CURVATURE -> FunctionAnalysisMathColumn(
            kind = FunctionAnalysisMathColumnKind.INTERVAL,
            secondDerivative = when (classification) {
                FunctionAnalysisIntervalClassification.CONVEX -> "+"
                FunctionAnalysisIntervalClassification.CONCAVE -> "−"
                FunctionAnalysisIntervalClassification.AFFINE -> "0"
                FunctionAnalysisIntervalClassification.OUT_OF_DOMAIN -> "∅"
                else -> "?"
            },
            curvature = when (classification) {
                FunctionAnalysisIntervalClassification.CONVEX -> "Convexe"
                FunctionAnalysisIntervalClassification.CONCAVE -> "Concave"
                FunctionAnalysisIntervalClassification.AFFINE -> "Affine"
                FunctionAnalysisIntervalClassification.OUT_OF_DOMAIN -> "∅"
                else -> "Indéterminée"
            },
            intervalClassification = classification,
            accessibleStatus = diagnostic
        )
    }

    private fun secondDerivativeAt(result: FunctionNumericalStudyResult, x: Double): StudyValue? {
        val search = result.secondDerivativeSearch ?: return null
        val exact = search.solutions.firstOrNull { it.x.toBits() == x.toBits() }
        if (exact != null && exact.residual.isFinite()) return StudyValue(exact.residual, StudyValueStatus.FINITE)
        val uncertain = search.uncertainCandidates.firstOrNull { it.x.toBits() == x.toBits() }
        if (uncertain != null && uncertain.residual.isFinite()) return StudyValue(uncertain.residual, StudyValueStatus.FINITE)
        return null
    }

    private fun displayDerivative(value: StudyValue): String = when (value.status) {
        StudyValueStatus.FINITE -> when {
            value.value!! > 0.0 -> "+"
            value.value < 0.0 -> "−"
            else -> "0"
        }
        StudyValueStatus.OUT_OF_DOMAIN -> "∅"
        StudyValueStatus.NON_FINITE, StudyValueStatus.DERIVATIVE_NON_FINITE -> "Num."
        StudyValueStatus.DERIVATIVE_NOT_DEFINED -> "n.d."
        StudyValueStatus.DERIVATIVE_INDETERMINATE, StudyValueStatus.UNAVAILABLE -> "?"
        StudyValueStatus.DERIVATIVE_UNSUPPORTED -> "n.p."
        StudyValueStatus.DERIVATIVE_NUMERICALLY_UNSTABLE -> "inst."
        StudyValueStatus.EVALUATION_ERROR -> "erreur"
    }

    private fun displayStudyValue(value: StudyValue, formatNumber: (Double) -> String): String = when (value.status) {
        StudyValueStatus.FINITE -> formatNumber(value.value!!)
        StudyValueStatus.OUT_OF_DOMAIN -> "∅"
        StudyValueStatus.NON_FINITE, StudyValueStatus.DERIVATIVE_NON_FINITE -> "Num."
        StudyValueStatus.DERIVATIVE_NOT_DEFINED -> "n.d."
        StudyValueStatus.DERIVATIVE_INDETERMINATE, StudyValueStatus.UNAVAILABLE -> "?"
        StudyValueStatus.DERIVATIVE_UNSUPPORTED -> "n.p."
        StudyValueStatus.DERIVATIVE_NUMERICALLY_UNSTABLE -> "inst."
        StudyValueStatus.EVALUATION_ERROR -> "erreur"
    }
}
