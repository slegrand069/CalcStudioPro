package com.example.calcstudiopro.personal

import com.example.calcstudiopro.CalculatorValue
import com.example.calcstudiopro.domain.AngleUnit
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.ScientificValue

/** Contracts for FUNC02. No parser or evaluation is installed in FUNC01. */
internal interface PersonalFunctionDependencies {
    fun analyze(functionId: String): DependencyAnalysis
}

internal data class DependencyAnalysis(
    val dependents: List<PersonalFunction>,
    val uncertain: List<PersonalFunction>
)

internal class ParsedFunctionDependencies(
    private val library: FunctionLibrary,
    private val context: PersonalFunctionEvaluationContext
) : PersonalFunctionDependencies {
    private val engine = CalculatorEngine()

    private fun calls(function: PersonalFunction): List<CalculatorEngine.CallSite>? {
        if (function.parameters.any { it in logicReservedNames }) return null
        val calls = engine.analyzeCalls(function.definition, function.parameters, context) ?: return null
        val native = setOf("ln", "log", "exp", "sqrt", "sin", "cos", "tan", "asin", "acos", "atan", "pow", "IF", "APPROX")
        return calls.takeIf { list -> list.all { it.name in native || library.findByName(it.name) != null } }
    }

    override fun analyze(functionId: String): DependencyAnalysis {
        val target = library.functions.firstOrNull { it.id == functionId } ?: return DependencyAnalysis(emptyList(), emptyList())
        val dependents = mutableListOf<PersonalFunction>()
        val uncertain = mutableListOf<PersonalFunction>()
        library.functions.forEach { f ->
            val references = calls(f)
            if (references == null) uncertain.add(f)
            else if (target.name !in logicReservedNames && references.any { it.name == target.name } && f.id != functionId) dependents.add(f)
        }
        return DependencyAnalysis(dependents.sortedBy { it.name }, uncertain.sortedBy { it.name })
    }

    /** Only parsed call-name spans are changed. Uncertain definitions are left untouched. */
    fun rename(updated: PersonalFunction, updateReferences: Boolean): FunctionLibrary {
        val old = library.functions.firstOrNull { it.id == updated.id } ?: return library.save(updated)
        val renamed = library.save(updated)
        if (!updateReferences || old.name == updated.name) return renamed
        return FunctionLibrary(renamed.functions.map { f ->
            val source = if (f.id == updated.id) updated else f
            val sites = calls(source) ?: return@map source
            val text = StringBuilder(source.definition)
            sites.filter { old.name !in logicReservedNames && it.name == old.name }.sortedByDescending { it.start }.forEach {
                text.replace(it.start, it.end, updated.name)
            }
            source.copy(definition = text.toString())
        })
    }
}

internal data class PersonalFunctionEvaluationContext(
    val functions: PersonalFunctionLookup,
    val memories: Map<Char, CalculatorValue>,
    val angleUnit: AngleUnit
)

internal interface PersonalFunctionEvaluator {
    /** Also accepts an unsaved draft. Implementations must leave ANS and memories unchanged. */
    suspend fun evaluate(
        function: PersonalFunction,
        arguments: List<Double>,
        context: PersonalFunctionEvaluationContext
    ): Result<Double>
}

internal class ScientificPersonalFunctionEvaluator : PersonalFunctionEvaluator {
    override suspend fun evaluate(
        function: PersonalFunction, arguments: List<Double>, context: PersonalFunctionEvaluationContext
    ): Result<Double> = evaluateTyped(function, arguments, context).mapCatching { it.number() }

    fun evaluateTyped(
        function: PersonalFunction, arguments: List<Double>, context: PersonalFunctionEvaluationContext
    ): Result<ScientificValue> = runCatching {
        // The working definition shadows its saved revision by ID during a test.
        val original = (context.functions as? FunctionLibrary)?.functions?.firstOrNull { it.id == function.id }
        val overlay = object : PersonalFunctionLookup {
            override fun findByName(name: String): PersonalFunction? = when {
                name == function.name -> function
                original?.name == name -> null
                else -> context.functions.findByName(name)
            }
        }
        CalculatorEngine().evaluatePersonalTyped("", context.copy(functions = overlay), function, arguments).scalar
    }
}

internal fun personalCallInsertion(function: PersonalFunction): Pair<String, Int> {
    val count = function.parameters.size
    val text = function.name + "(" + ",".repeat((count - 1).coerceAtLeast(0)) + ")"
    return text to if (count == 0) text.length else function.name.length + 1
}

/** Find the innermost personal call containing the cursor, including incomplete calls. */
internal fun contextualSignature(text: String, cursor: Int, library: PersonalFunctionLookup): String? {
    val frames = mutableListOf<PersonalFunction?>()
    val end = cursor.coerceIn(0, text.length)
    for (index in 0 until end) {
        when (text[index]) {
            '(' -> {
                var start = index
                while (start > 0 && text[start - 1].isWhitespace()) start--
                val finish = start
                while (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_')) start--
                frames.add(library.findByName(text.substring(start, finish)))
            }
            ')' -> if (frames.isNotEmpty()) frames.removeAt(frames.lastIndex)
        }
    }
    return frames.asReversed().firstNotNullOfOrNull { it?.signature }
}
