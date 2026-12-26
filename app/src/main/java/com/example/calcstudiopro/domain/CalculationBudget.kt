package com.example.calcstudiopro.domain

data class CalculationBudget(
    val iterations: Long = 100_000,
    val steps: Long = 1_000_000,
    val seconds: Int = 10
) {
    init {
        require(iterations in 1..10_000_000 && steps in 1..100_000_000 && seconds in 1..120)
    }
}

internal data class CalculationProgress(val iterations: Long, val total: Long? = null)

/** One instance per evaluation, shared by every call and primitive. */
internal class CalculationControl(
    private val budget: CalculationBudget = CalculationBudget(),
    private val now: () -> Long = System::nanoTime,
    private val cancelled: () -> Boolean = { Thread.currentThread().isInterrupted },
    private val progress: (CalculationProgress) -> Unit = {}
) {
    private val start = now()
    private var lastUpdate = start
    private var steps = 0L
    private var iterations = 0L
    private var total: Long? = null
    private var listNodes = 0
    private val rootResults = mutableListOf<PolynomialResult>()
    val diagnostics: List<PolynomialResult> get() = rootResults.toList()
    fun recordRoots(result: PolynomialResult) { if (rootResults.size < 16) rootResults.add(result) }
    val iterationsPerformed: Long get() = iterations
    val stepsPerformed: Long get() = steps

    fun step() {
        if (++steps > budget.steps) throw PersonalCalculationException("Limite de calcul dépassée")
        if (steps and 255L == 1L) check()
    }

    fun check() {
        if (cancelled()) throw PersonalCalculationException("Calcul annulé")
        val time = now()
        if (time - start >= budget.seconds * 1_000_000_000L)
            throw PersonalCalculationException("Durée maximale dépassée")
        if (time - lastUpdate >= 100_000_000L) {
            progress(CalculationProgress(iterations, total))
            lastUpdate = time
        }
    }

    fun iteration() {
        if (++iterations > budget.iterations) throw PersonalCalculationException("Limite d’itérations dépassée")
        step()
    }

    fun knownTotal(count: Long) { total = count }

    /** Cumulative allocations also bound lists retained in nested local bindings. */
    fun allocateListNodes(count: Int) {
        if (count < 0 || count > 1_000_000 - listNodes)
            throw PersonalCalculationException("Budget mémoire des listes dépassé")
        listNodes += count
        step()
    }
}
