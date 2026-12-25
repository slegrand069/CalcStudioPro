package com.example.calcstudiopro

import android.content.Context
import java.math.BigDecimal

internal enum class MemoryPanel { STO, RCL, CLM }

internal data class CalculatorMemories(
    val values: Map<Char, CalculatorValue> = permanent.associateWith { CalculatorValue.Integer(0) },
    val ans: CalculatorValue? = null
) {
    val letters: List<Char> get() = permanent + optional.filter(values::containsKey)
    val available: List<Char> get() = optional.filterNot(values::containsKey)

    fun store(letter: Char, value: CalculatorValue): CalculatorMemories {
        require(letter in 'a'..'z')
        require(value.isValid())
        return copy(values = values + (letter to value))
    }

    fun reset(letter: Char): CalculatorMemories =
        if (letter in values) store(letter, CalculatorValue.Integer(0)) else this

    fun delete(letter: Char): CalculatorMemories =
        if (letter in optional) copy(values = values - letter) else this

    fun resetAll(): CalculatorMemories = copy(values = values.mapValues { CalculatorValue.Integer(0) })
    fun deleteOptional(): CalculatorMemories = copy(values = values.filterKeys { it in permanent })
    fun withAns(value: CalculatorValue): CalculatorMemories {
        require(value.isValid())
        return copy(ans = value)
    }

    companion object {
        val permanent = listOf('x', 'y', 'z')
        val optional = ('a'..'w').toList()
    }
}

private fun CalculatorValue.isValid(): Boolean = this !is CalculatorValue.Decimal || value.isFinite()

/** Storage uses integer digits and the raw IEEE 754 bits of decimal values. */
internal object CalculatorMemoryCodec {
    fun encode(state: CalculatorMemories): String = buildList {
        add("2")
        state.letters.forEach { add("$it=${encodeValue(state.values.getValue(it))}") }
        state.ans?.let { add("ans=${encodeValue(it)}") }
    }.joinToString("\n")

    fun decode(text: String): CalculatorMemories {
        val lines = text.lineSequence().map(String::trim).filter(String::isNotEmpty).iterator()
        require(lines.hasNext() && lines.next() in setOf("1", "2")) { "Version des mémoires inconnue" }
        var state = CalculatorMemories()
        val seen = mutableSetOf<String>()
        while (lines.hasNext()) {
            val line = lines.next().split('=', limit = 2)
            require(line.size == 2 && seen.add(line[0])) { "Mémoire invalide" }
            val value = decodeValue(line[1])
            state = if (line[0] == "ans") state.withAns(value)
                else {
                    require(line[0].length == 1)
                    state.store(line[0][0], value)
                }
        }
        return state
    }

    private fun encodeValue(value: CalculatorValue): String = when (value) {
        is CalculatorValue.Integer -> "i:${value.value}"
        is CalculatorValue.Decimal -> "d:${java.lang.Double.doubleToRawLongBits(value.value)}"
        is CalculatorValue.Complex -> "c:${value.value.re.toRawBits()}:${value.value.im.toRawBits()}"
    }

    private fun decodeValue(text: String): CalculatorValue = when {
        text.startsWith("i:") -> CalculatorValue.Integer(text.substring(2).toLong())
        text.startsWith("d:") -> CalculatorValue.Decimal(java.lang.Double.longBitsToDouble(text.substring(2).toLong()))
        text.startsWith("c:") -> {
            val parts = text.split(':')
            require(parts.size == 3)
            CalculatorValue.Complex(com.example.calcstudiopro.domain.ComplexNumber(
                Double.fromBits(parts[1].toLong()), Double.fromBits(parts[2].toLong())))
        }
        else -> throw IllegalArgumentException("Valeur de mémoire invalide")
    }
}

internal interface CalculatorMemoryStore {
    fun load(): CalculatorMemories
    fun save(state: CalculatorMemories)
}

internal class PreferencesCalculatorMemoryStore(context: Context) : CalculatorMemoryStore {
    private val preferences = context.applicationContext.getSharedPreferences("calculator_memories", Context.MODE_PRIVATE)
    override fun load(): CalculatorMemories {
        val saved = preferences.getString("state", null) ?: return CalculatorMemories()
        val state = CalculatorMemoryCodec.decode(saved)
        val canonical = CalculatorMemoryCodec.encode(state)
        if (saved != canonical) preferences.edit().putString("state", canonical).apply()
        return state
    }

    override fun save(state: CalculatorMemories) {
        preferences.edit().putString("state", CalculatorMemoryCodec.encode(state)).apply()
    }
}

/** Produces editable input from the stored value, with no display rounding. */
internal fun memoryInsertion(value: CalculatorValue, base: com.example.calcstudiopro.domain.NumberBase): String? {
    if (base == com.example.calcstudiopro.domain.NumberBase.DEC && value is CalculatorValue.Decimal &&
        java.lang.Double.doubleToRawLongBits(value.value) == java.lang.Double.doubleToRawLongBits(-0.0)) {
        return "(-0.0)"
    }
    val input = continuationExpression(value, base) ?: return null
    return "($input)"
}

internal fun memoryDisplay(value: CalculatorValue): String = when (value) {
    is CalculatorValue.Integer -> value.value.toString()
    is CalculatorValue.Decimal -> BigDecimal.valueOf(value.value).stripTrailingZeros().toString().replace('.', ',')
    is CalculatorValue.Complex -> complexDisplay(value.value)
}
