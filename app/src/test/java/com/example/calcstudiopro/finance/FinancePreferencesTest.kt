package com.example.calcstudiopro.finance

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant
import java.nio.ByteBuffer
import java.util.Base64

class FinancePreferencesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun settingsPersistRestoreDefaultsAndDoNotRoundTheEngineNumber() = runBlocking {
        val path = folder.root.resolve("settings.preferences_pb")
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        try {
            val first = FinancePreferences(PreferenceDataStoreFactory.create(scope = CoroutineScope(firstJob + Dispatchers.IO)) { path })
            assertEquals(FinanceSettings("€", 2, 4), first.data.first().settings)
            val chosen = FinanceSettings("CHF", 1, 3)
            first.updateSettings(chosen)
            firstJob.cancelAndJoin()
            val restarted = FinancePreferences(PreferenceDataStoreFactory.create(scope = CoroutineScope(secondJob + Dispatchers.IO)) { path })
            assertEquals(chosen, restarted.data.first().settings)
            val number = "12.123456789".toBigDecimal()
            assertEquals("12,1 CHF", formatFinanceValue(FinanceValue(number, FinanceUnit.AMOUNT), chosen))
            assertEquals("12,123 %", formatFinanceValue(FinanceValue(number, FinanceUnit.EFFECTIVE_RATE), chosen))
            assertEquals("12.123456789", number.toPlainString())
            restarted.updateSettings(FinanceSettings())
            assertEquals(FinanceSettings(), restarted.data.first().settings)
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
        }
    }

    @Test fun previousDisplaySettingsAreClampedWhenRead() = runBlocking {
        val scope = SupervisorJob()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(scope + Dispatchers.IO)) {
                folder.root.resolve("legacy.preferences_pb")
            }
            store.edit {
                it[intPreferencesKey("amount_decimals")] = 12
                it[intPreferencesKey("rate_decimals")] = 9
            }
            assertEquals(FinanceSettings(), FinancePreferences(store).data.first().settings)
        } finally {
            scope.cancelAndJoin()
        }
    }

    @Test fun previousHistoryDisplaySettingsAreClampedWithoutChangingSavedValues() {
        val sessions = FinanceSessions()
        val tool = testTool()
        sessions.edit(tool, "a", "1.234567890123")
        sessions.edit(tool, "b", "2.2")
        val entry = FinanceHistoryEntry.create(requireNotNull(sessions.validatedCalculation(tool)),
            FinanceSettings(), Instant.EPOCH)
        val encoded = FinanceHistoryCodec.encode(entry)
        val payload = Base64.getDecoder().decode(encoded.substringAfterLast('|'))
        ByteBuffer.wrap(payload).apply {
            putInt(payload.size - 8, 12)
            putInt(payload.size - 4, 8)
        }
        val legacy = encoded.substringBeforeLast('|') + "|" + Base64.getEncoder().encodeToString(payload)
        assertEquals(entry, FinanceHistoryCodec.decode(legacy)?.entry)
    }

    @Test fun onlyExplicitValidationWritesAndHistorySurvivesReopeningWithinItsLimit() = runBlocking {
        val path = folder.root.resolve("history.preferences_pb")
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        try {
            val first = FinancePreferences(PreferenceDataStoreFactory.create(scope = CoroutineScope(firstJob + Dispatchers.IO)) { path })
            val tool = testTool()
            val sessions = FinanceSessions()
            sessions.edit(tool, "a", "1,123456789")
            sessions.edit(tool, "b", "2")
            sessions.setOptions(tool, mapOf("option" to "second"))
            assertTrue(first.data.first().history.isEmpty())
            val approved = sessions.validatedCalculation(tool)!!
            first.record(approved, Instant.ofEpochSecond(1))
            for (second in 105 downTo 2) first.record(approved, Instant.ofEpochSecond(second.toLong()))
            firstJob.cancelAndJoin()

            val restarted = FinancePreferences(PreferenceDataStoreFactory.create(scope = CoroutineScope(secondJob + Dispatchers.IO)) { path })
            val history = restarted.data.first().history
            assertEquals(100, history.size)
            assertEquals((105L downTo 6L).toList(), history.map { it.timestamp.epochSecond })
            assertEquals(100, history.map { it.id }.distinct().size)
            val recalled = FinanceSessions()
            assertEquals(FinanceRecall.Open(tool), recallFinanceEntry(history.first(), mapOf(tool.id to tool), recalled))
            assertEquals("1,123456789", recalled.state(tool).drafts["a"])
            assertEquals("second", recalled.state(tool).options["option"])
            assertEquals("c", recalled.state(tool).unknownId)
            assertEquals("3.123456789".toBigDecimal(), recalled.state(tool).availableResult!!.values.getValue("c").number)
            assertEquals(history, restarted.data.first().history)
            restarted.delete(history.first().id)
            assertEquals(history.drop(1), restarted.data.first().history)
            restarted.clearHistory()
            assertTrue(restarted.data.first().history.isEmpty())
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
        }
    }

    @Test fun codecRoundTripsFlowsAndKeepsUnknownVersionsVisibleAndDeletable() = runBlocking {
        val scope = SupervisorJob()
        try {
            val path = folder.root.resolve("incompatible.preferences_pb")
            val ds = PreferenceDataStoreFactory.create(scope = CoroutineScope(scope + Dispatchers.IO)) { path }
            val repo = FinancePreferences(ds)
            val tool = testTool()
            val sessions = FinanceSessions()
            sessions.edit(tool, "a", "1")
            sessions.edit(tool, "b", "2")
            val time = Instant.parse("2026-12-05T22:52:15.123456789Z")
            val entry = FinanceHistoryEntry.create(sessions.validatedCalculation(tool)!!, FinanceSettings("£"), time)
            val withFlows = entry.copy(inputs = entry.inputs.copy(flows = listOf(FinanceFlow("1.5".toBigDecimal(), "-12.3456".toBigDecimal()))))
            assertEquals(withFlows, FinanceHistoryCodec.decode(FinanceHistoryCodec.encode(withFlows))?.entry)
            assertEquals(FinanceRecall.Unavailable, recallFinanceEntry(FinanceHistoryRecord(entry.id, time, entry), emptyMap(), sessions))
            assertEquals(
                FinanceRecall.Incompatible,
                recallFinanceEntry(FinanceHistoryRecord(entry.id, time, withFlows), mapOf(tool.id to tool), sessions)
            )
            val unknown = Base64.getEncoder().encodeToString(byteArrayOf(0, 0, 0, 2))
            ds.edit { it[stringPreferencesKey("history")] = "${entry.id}|$time|$unknown" }
            val incompatible = repo.data.first().history.single()
            assertNull(incompatible.entry)
            assertEquals(time, incompatible.timestamp)
            assertEquals(FinanceRecall.Incompatible, recallFinanceEntry(incompatible, mapOf(tool.id to tool), sessions))
            repo.delete(incompatible.id)
            assertTrue(repo.data.first().history.isEmpty())
        } finally {
            scope.cancelAndJoin()
        }
    }
}
