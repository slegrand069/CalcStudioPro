package com.example.calcstudiopro.complex

import com.example.calcstudiopro.domain.*
import com.example.calcstudiopro.personal.PersonalFunction
import com.example.calcstudiopro.personal.PersonalFunctionEvaluationContext
import com.example.calcstudiopro.CalculatorMemories
import com.example.calcstudiopro.CalculatorMemoryCodec
import java.util.UUID
import kotlin.math.*

internal fun sceneId() = UUID.randomUUID().toString()
internal enum class SeriesStyle { POINTS, LINE, VECTORS }
internal data class SceneSource(
    val kind: String = "manuel", val label: String = "Manuel", val functionId: String? = null,
    val functionName: String? = null, val from: Double = 0.0, val to: Double = 1.0,
    val count: Int = 200, val angle: AngleUnit = AngleUnit.DEGREES, val memoryState: String = "",
    val definition: String? = null
)
internal fun SceneSource.provenance(): String = when (kind) {
    "manuel" -> "Point manuel"
    "fonction" -> "FUNC $functionName · [$from, $to] · $count échantillons"
    "import", "résolution", "transformation", "opération", "export" -> label
    else -> label.ifBlank { "Source ancienne" }
}
internal data class ScenePoint(val id: String = sceneId(), val value: ComplexNumber?,
    val error: String? = null, val diagnostic: String? = null)
internal data class ComplexSeries(
    val id: String = sceneId(), val label: String, val points: List<ScenePoint>,
    val style: SeriesStyle = SeriesStyle.POINTS, val color: Int = 0, val visible: Boolean = true,
    val source: SceneSource = SceneSource()
)
internal data class ComplexViewport(val re: Double = 0.0, val im: Double = 0.0, val unitsPerPixel: Double = 0.025) {
    init { require(re.isFinite() && im.isFinite() && unitsPerPixel in 1e-12..1e12) }
    fun world(x: Double, y: Double, width: Double, height: Double) =
        ComplexNumber(re + (x - width / 2) * unitsPerPixel, im - (y - height / 2) * unitsPerPixel)
    fun screen(z: ComplexNumber, width: Double, height: Double) =
        Pair(width / 2 + (z.re - re) / unitsPerPixel, height / 2 - (z.im - im) / unitsPerPixel)
    fun pan(dx: Double, dy: Double) = copy(re = re - dx * unitsPerPixel, im = im + dy * unitsPerPixel)
    fun zoom(factor: Double, x: Double, y: Double, width: Double, height: Double): ComplexViewport {
        require(factor.isFinite() && factor > 0)
        val anchor = world(x, y, width, height)
        val u = (unitsPerPixel / factor).coerceIn(1e-12, 1e12)
        return ComplexViewport(anchor.re - (x - width / 2) * u, anchor.im + (y - height / 2) * u, u)
    }
    companion object {
        fun fit(series: List<ComplexSeries>, width: Double, height: Double): ComplexViewport {
            val points = series.filter { it.visible }.flatMap { it.points }.mapNotNull { it.value }
            if (points.isEmpty() || width <= 0 || height <= 0) return ComplexViewport()
            val x0 = points.minOf { it.re }; val x1 = points.maxOf { it.re }
            val y0 = points.minOf { it.im }; val y1 = points.maxOf { it.im }
            val usefulWidth = max(1.0, width - 40.0)
            val usefulHeight = max(1.0, height - 40.0)
            val scale = max((x1 / usefulWidth - x0 / usefulWidth), (y1 / usefulHeight - y0 / usefulHeight)) / 0.6
            return ComplexViewport(x0 / 2 + x1 / 2, y0 / 2 + y1 / 2,
                if (scale.isFinite() && scale > 0) scale.coerceIn(1e-12, 1e12) else 0.025)
        }
    }
}
internal data class ComplexScene(val series: List<ComplexSeries> = emptyList(), val view: ComplexViewport = ComplexViewport()) {
    fun add(item: ComplexSeries): ComplexScene {
        require(series.size < 16) { "Limite de 16 séries" }
        require(series.sumOf { it.points.size } + item.points.size <= 10_000) { "Limite de 10000 points" }
        return copy(series = series + item)
    }
    fun update(item: ComplexSeries): ComplexScene = copy(series = series.map { if (it.id == item.id) item else it })
    fun hits(x: Double, y: Double, width: Double, height: Double, radius: Double): List<Pair<ComplexSeries, ScenePoint>> =
        series.filter { it.visible }.flatMap { s -> s.points.mapNotNull { p ->
            p.value?.let { val (px, py) = view.screen(it, width, height)
                if (hypot(px - x, py - y) <= radius) s to p else null }
        } }
}

internal object SceneOperations {
    fun values(label: String, values: List<ComplexNumber>, source: SceneSource,
        style: SeriesStyle = SeriesStyle.POINTS) = ComplexSeries(label = label,
        points = values.map { ScenePoint(value = it) }, style = style, source = source)
    fun transform(series: ComplexSeries, op: String, parameter: ComplexNumber): ComplexSeries {
        val points = series.points.map { p ->
            val z = p.value?.let { when (op) {
                "Translation" -> it.operation(parameter, "+")
                "Multiplication" -> it.operation(parameter, "*")
                "Conjugaison" -> ComplexNumber(it.re, -it.im)
                else -> error("Transformation inconnue")
            } }
            ScenePoint(value = z, error = p.error)
        }
        return ComplexSeries(label = "${series.label} · $op", points = points, style = series.style,
            color = (series.color + 1) % 6, source = SceneSource("transformation",
                if (op == "Conjugaison") "$op de ${series.label}" else "$op de ${series.label} · ${parameter.re}, ${parameter.im}"))
    }
    fun sample(function: PersonalFunction, context: PersonalFunctionEvaluationContext, from: Double, to: Double,
        count: Int, control: CalculationControl): ComplexSeries {
        require(function.parameters.size == 1) { "Une fonction à un paramètre est requise" }
        require(from.isFinite() && to.isFinite() && count in 2..10_000) { "Intervalle ou nombre de points invalide" }
        val frozen = context.copy(domain = NumericDomain.CPLX)
        val engine = CalculatorEngine()
        val points = List(count) { i ->
            control.iteration()
            val t = from * (1.0 - i.toDouble() / (count - 1)) + to * (i.toDouble() / (count - 1))
            try {
                val value = engine.evaluatePersonalTyped("", frozen, function,
                    control = control, typedArguments = listOf(ScientificValue.Number(t))).scalar.complex()
                ScenePoint(value = value)
            } catch (e: IllegalArgumentException) {
                control.check()
                ScenePoint(value = null, error = e.message ?: "Erreur de calcul")
            }
        }
        return ComplexSeries(label = function.name, points = points, style = SeriesStyle.LINE,
            source = SceneSource("fonction", function.name, function.id, function.name, from, to, count, context.angleUnit,
                CalculatorMemoryCodec.encode(CalculatorMemories(values = CalculatorMemories().values + context.memories)), function.definition))
    }
}
