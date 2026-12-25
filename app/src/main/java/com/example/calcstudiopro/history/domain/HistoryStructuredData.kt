package com.example.calcstudiopro.history.domain

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Base64
import com.example.calcstudiopro.domain.ComplexNumber

/** Immutable snapshot of the inputs and outputs that were available when an operation was saved. */
data class HistoryStructuredData(
    val operation: String,
    val inputs: List<HistoryDatum> = emptyList(),
    val results: List<HistoryDatum> = emptyList(),
    val details: List<HistoryDatum> = emptyList(),
    val numericList: List<Double>? = null,
    val complexResult: ComplexNumber? = null,
    val complexList: List<ComplexNumber>? = null,
    val numericDomain: String? = null,
    val angleUnit: String? = null
)

/** [numericValue] is the original finite value, never parsed back from rounded display text. */
data class HistoryDatum(val label: String, val displayValue: String, val numericValue: Double? = null)

/** Versioned, bounded storage codec. Older JSON details safely decode as null and keep their legacy card. */
object HistoryStructuredDataCodec {
    private const val PREFIX = "csp-history-v2:"
    private const val VERSION = 3
    private const val MAX_ENCODED_CHARS = 8_000_000
    private const val MAX_ITEMS_PER_GROUP = 100_000

    fun encode(data: HistoryStructuredData): String = buildString {
        append(PREFIX)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(VERSION)
            writeText(output, data.operation)
            writeItems(output, data.inputs)
            writeItems(output, data.results)
            writeItems(output, data.details)
            output.writeBoolean(data.numericList != null)
            data.numericList?.let { values ->
                require(values.size <= 10_000)
                output.writeInt(values.size)
                values.forEach { require(it.isFinite()); output.writeDouble(it) }
            }
            output.writeBoolean(data.complexResult != null)
            data.complexResult?.let { output.writeDouble(it.re); output.writeDouble(it.im) }
            output.writeBoolean(data.complexList != null)
            data.complexList?.let { values ->
                require(values.size <= 10_000)
                output.writeInt(values.size)
                values.forEach { output.writeDouble(it.re); output.writeDouble(it.im) }
            }
            writeText(output, data.numericDomain.orEmpty())
            writeText(output, data.angleUnit.orEmpty())
        }
        append(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray()))
        require(length <= MAX_ENCODED_CHARS) { "Historique trop volumineux" }
    }

    fun decode(stored: String?): HistoryStructuredData? {
        if (stored == null || !stored.startsWith(PREFIX) || stored.length > MAX_ENCODED_CHARS) return null
        return runCatching {
            val bytes = Base64.getUrlDecoder().decode(stored.substring(PREFIX.length))
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val version = input.readInt()
                require(version in 1..VERSION)
                val operation = readText(input, version)
                val inputs = readItems(input, version)
                val results = readItems(input, version)
                val details = readItems(input, version)
                val values = if (version >= 2 && input.readBoolean()) {
                    val count = input.readInt()
                    require(count in 0..10_000)
                    List(count) { input.readDouble().also { require(it.isFinite()) } }
                } else null
                val complex = if (version >= 3 && input.readBoolean())
                    ComplexNumber(input.readDouble(), input.readDouble()) else null
                val complexList = if (version >= 3 && input.readBoolean()) {
                    val count = input.readInt()
                    require(count in 0..10_000)
                    List(count) { ComplexNumber(input.readDouble(), input.readDouble()) }
                } else null
                val domain = if (version >= 3) readText(input, version).ifEmpty { null } else null
                val angle = if (version >= 3) readText(input, version).ifEmpty { null } else null
                val data = HistoryStructuredData(operation, inputs, results, details, values, complex, complexList, domain, angle)
                require(input.available() == 0)
                data
            }
        }.getOrNull()
    }

    private fun writeText(output: DataOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size <= 400_000)
        output.writeInt(bytes.size)
        output.write(bytes)
    }

    private fun readText(input: DataInputStream, version: Int): String {
        if (version == 1) return input.readUTF()
        val length = input.readInt()
        require(length in 0..400_000 && length <= input.available())
        return ByteArray(length).also(input::readFully).toString(Charsets.UTF_8)
    }

    private fun writeItems(output: DataOutputStream, items: List<HistoryDatum>) {
        require(items.size <= MAX_ITEMS_PER_GROUP)
        output.writeInt(items.size)
        items.forEach { item ->
            writeText(output, item.label)
            writeText(output, item.displayValue)
            output.writeBoolean(item.numericValue != null)
            item.numericValue?.let { value -> require(value.isFinite()); output.writeDouble(value) }
        }
    }

    private fun readItems(input: DataInputStream, version: Int): List<HistoryDatum> {
        val count = input.readInt()
        require(count in 0..MAX_ITEMS_PER_GROUP)
        return List(count) {
            val label = readText(input, version)
            val display = readText(input, version)
            val numeric = if (input.readBoolean()) input.readDouble().also { require(it.isFinite()) } else null
            HistoryDatum(label, display, numeric)
        }
    }
}
