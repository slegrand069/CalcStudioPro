package com.example.calcstudiopro.history.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.Base64

class HistoryStructuredDataCodecTest {
    @Test fun payloadRoundTripsInputsResultsAndFullDetailsWithoutLosingNumbers() {
        val original = HistoryStructuredData(
            "Triangle",
            inputs = listOf(HistoryDatum("a", "5,0", 5.0)),
            results = listOf(HistoryDatum("Aire", "12,5", 12.5)),
            details = listOf(HistoryDatum("Formule", "S = ab sin(C)/2"), HistoryDatum("X", "-0", -0.0))
        )
        assertEquals(original, HistoryStructuredDataCodec.decode(HistoryStructuredDataCodec.encode(original)))
    }

    @Test fun oldAndCorruptedPayloadsAreIgnoredWithoutThrowing() {
        assertNull(HistoryStructuredDataCodec.decode("{\"version\":1,\"old\":true}"))
        assertNull(HistoryStructuredDataCodec.decode("csp-history-v2:not-base64!"))
        assertNull(HistoryStructuredDataCodec.decode(null))
    }

    @Test fun numericListsPreserveEveryValueIncludingEmptyAndNegativeZero() {
        for (values in listOf(emptyList(), listOf(-0.0, 1.0 / 3), List(10_000) { it.toDouble() })) {
            val source = HistoryStructuredData("Liste", numericList = values)
            val decoded = HistoryStructuredDataCodec.decode(HistoryStructuredDataCodec.encode(source))!!
            assertEquals(source, decoded)
            assertEquals(values.map(Double::toRawBits), decoded.numericList!!.map(Double::toRawBits))
        }
    }

    @Test fun legacyBinaryVersionIsStillReadable() {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(1)
            output.writeUTF("Calculatrice")
            output.writeInt(0)
            output.writeInt(1)
            output.writeUTF("Résultat")
            output.writeUTF("2")
            output.writeBoolean(true)
            output.writeDouble(2.0)
            output.writeInt(0)
        }
        val legacy = "csp-history-v2:" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray())
        val decoded = HistoryStructuredDataCodec.decode(legacy)!!
        assertEquals(2.0, decoded.results.single().numericValue!!, 0.0)
        assertNull(decoded.numericList)
    }

    @Test fun longExpressionsAreStoredAndInvalidListsAreRejected() {
        val source = HistoryStructuredData("Liste", inputs = listOf(HistoryDatum("Expression", "x".repeat(100_000))), numericList = listOf(1.0))
        assertEquals(source, HistoryStructuredDataCodec.decode(HistoryStructuredDataCodec.encode(source)))
        assertTrue(runCatching { HistoryStructuredDataCodec.encode(HistoryStructuredData("Liste", numericList = List(10_001) { 0.0 })) }.isFailure)
        assertTrue(runCatching { HistoryStructuredDataCodec.encode(HistoryStructuredData("Liste", numericList = listOf(Double.NaN))) }.isFailure)
        val valid = HistoryStructuredDataCodec.encode(source)
        assertNull(HistoryStructuredDataCodec.decode(valid.dropLast(10)))
    }
}
