package com.example.calcstudiopro.finance

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.time.Instant
import java.util.Base64

/** The envelope keeps the identity and timestamp usable even when the payload version is unknown. */
internal object FinanceHistoryCodec {
    private const val VERSION = 1

    fun encode(entry: FinanceHistoryEntry): String {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(VERSION)
            out.writeUTF(entry.familyId)
            out.writeUTF(entry.toolId)
            out.writeUTF(entry.toolLabel)
            out.writeUTF(entry.inputs.unknownId.orEmpty())
            out.writeValues(entry.inputs.values)
            out.writeInt(entry.inputs.options.size)
            entry.inputs.options.forEach { (key, value) ->
                out.writeUTF(key)
                out.writeUTF(value)
            }
            out.writeInt(entry.inputs.flows.size)
            entry.inputs.flows.forEach {
                out.writeUTF(it.period.toString())
                out.writeUTF(it.amount.toString())
            }
            out.writeValues(entry.result.values)
            out.writeBoolean(entry.result.approximate)
            out.writeUTF(entry.displaySettings.currencySymbol)
            out.writeInt(entry.displaySettings.amountDecimals)
            out.writeInt(entry.displaySettings.rateDecimals)
        }
        return "${entry.id}|${entry.timestamp}|${Base64.getEncoder().encodeToString(bytes.toByteArray())}"
    }

    fun header(line: String): FinanceHistoryRecord? {
        val parts = line.split('|', limit = 3)
        if (parts.size < 2 || parts[0].isBlank()) return null
        val time = runCatching { Instant.parse(parts[1]) }.getOrNull() ?: return null
        return FinanceHistoryRecord(parts[0], time, null)
    }

    fun decode(line: String): FinanceHistoryRecord? {
        val record = header(line) ?: return null
        val entry = try {
            val encoded = line.substringAfter('|').substringAfter('|', "")
            val bytes = Base64.getDecoder().decode(encoded)
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                if (input.readInt() != VERSION) return record
                val family = input.readUTF()
                val tool = input.readUTF()
                val label = input.readUTF()
                val unknown = input.readUTF().ifEmpty { null }
                val values = input.readValues()
                val options = buildMap {
                    repeat(input.readCount()) { put(input.readUTF(), input.readUTF()) }
                }
                val flows = List(input.readCount()) { FinanceFlow(input.readDecimal(), input.readDecimal()) }
                val result = FinanceResult.Available(input.readValues(), input.readBoolean())
                val symbol = input.readUTF()
                val amountDecimals = input.readInt()
                val rateDecimals = input.readInt()
                require(amountDecimals in 0..12 && rateDecimals in 0..12)
                val settings = FinanceSettings(
                    symbol,
                    amountDecimals.coerceAtMost(FinanceSettings.AMOUNT_DECIMALS.last),
                    rateDecimals.coerceAtMost(FinanceSettings.RATE_DECIMALS.last)
                )
                require(input.read() == -1)
                FinanceHistoryEntry(
                    record.id, record.timestamp, family, tool, label,
                    FinanceInputs(unknown, values, options, flows), result, settings
                )
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
        return record.copy(entry = entry)
    }

    private fun DataOutputStream.writeValues(values: Map<String, FinanceValue>) {
        writeInt(values.size)
        values.forEach { (key, value) ->
            writeUTF(key)
            writeUTF(value.number.toString())
            writeUTF(value.unit.id)
        }
    }

    private fun DataInputStream.readValues(): Map<String, FinanceValue> = buildMap {
        repeat(readCount()) {
            val key = readUTF()
            val number = readDecimal()
            val unit = readUTF()
            put(key, FinanceValue(number, FinanceUnit.entries.firstOrNull { it.id == unit }
                ?: throw IOException("Unité financière inconnue")))
        }
    }

    private fun DataInputStream.readDecimal() = readUTF().toBigDecimal()

    private fun DataInputStream.readCount(): Int =
        readInt().also { require(it in 0..available() / 4) }
}
