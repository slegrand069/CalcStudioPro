package com.example.calcstudiopro.domain

/** Persistent indexed trie. APPEND copies fourteen branches, never the existing list. */
internal class NumericList private constructor(private val root: Node?, override val size: Int) : AbstractList<Double>() {
    private class Node(val left: Node? = null, val right: Node? = null, val value: ScientificValue = ScientificValue.Number(0.0))

    override fun get(index: Int): Double = scalar(index).number()

    fun scalar(index: Int): ScientificValue {
        require(index in 0 until size) { "GET : indice hors limites" }
        var node = root!!
        for (bit in 13 downTo 0) node = if (index and (1 shl bit) == 0) node.left!! else node.right!!
        return node.value
    }

    fun appended(value: Double, control: CalculationControl): NumericList = appended(ScientificValue.Number(value), control)

    fun appended(value: ScientificValue, control: CalculationControl): NumericList {
        if (size >= MAX_SIZE) throw PersonalCalculationException("Taille maximale de liste dépassée (10000)")
        require(value is ScientificValue.Number || value is ScientificValue.ComplexValue) { "Élément numérique attendu" }
        value.checked()
        control.allocateListNodes(15)
        fun put(node: Node?, bit: Int): Node {
            if (bit < 0) return Node(value = value)
            return if (size and (1 shl bit) == 0) Node(put(node?.left, bit - 1), node?.right)
                else Node(node?.left, put(node?.right, bit - 1))
        }
        return NumericList(put(root, 13), size + 1)
    }

    companion object {
        const val MAX_SIZE = 10_000
        val EMPTY = NumericList(null, 0)
    }
}

internal object ListPrimitives {
    val names = setOf("LIST", "APPEND", "GET", "SIZE")
    val reserved = names + setOf("LET", "COLLECT", "WHILE")

    fun evaluate(name: String, args: List<ScientificValue>, control: CalculationControl): ScientificValue {
        fun arity(count: Int) {
            if (args.size != count) throw PersonalCalculationException("$name : $count paramètres attendus")
        }
        fun list(): NumericList = (args[0] as? ScientificValue.ListValue)?.values
            ?: throw PersonalCalculationException("$name : liste attendue")
        fun element(value: ScientificValue): ScientificValue = value.takeIf {
            it is ScientificValue.Number || it is ScientificValue.ComplexValue
        }?.checked() ?: throw PersonalCalculationException("$name : élément numérique attendu")
        return when (name) {
            "LIST" -> {
                if (args.size > NumericList.MAX_SIZE) throw PersonalCalculationException("Taille maximale de liste dépassée (10000)")
                var result = NumericList.EMPTY
                for (value in args) result = result.appended(element(value), control)
                ScientificValue.ListValue(result)
            }
            "APPEND" -> { arity(2); ScientificValue.ListValue(list().appended(element(args[1]), control)) }
            "SIZE" -> { arity(1); ScientificValue.Number(list().size.toDouble()) }
            "GET" -> {
                arity(2)
                val values = list()
                val index = element(args[1]).number()
                if (index % 1.0 != 0.0 || index < 1 || index > values.size)
                    throw PersonalCalculationException("GET : indice entier hors limites (1..${values.size})")
                values.scalar(index.toInt() - 1)
            }
            else -> error("Primitive inconnue")
        }
    }
}
