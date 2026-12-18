package com.example.calcstudiopro

internal class TestCalculatorMemoryStore : CalculatorMemoryStore {
    private var state = CalculatorMemories()
    override fun load() = state
    override fun save(state: CalculatorMemories) { this.state = state }
}
