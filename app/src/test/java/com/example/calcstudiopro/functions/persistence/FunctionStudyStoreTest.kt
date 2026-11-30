package com.example.calcstudiopro.functions.persistence

import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.functions.domain.FunctionColor
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.domain.FunctionStudyId
import com.example.calcstudiopro.functions.domain.FunctionStudyKind
import com.example.calcstudiopro.functions.domain.FunctionStudyRestoreResult
import com.example.calcstudiopro.functions.domain.FunctionStudyRevision
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionAnalysisSettings
import com.example.calcstudiopro.functions.domain.FunctionAnalysisFormSettings
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryEntry
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryType
import com.example.calcstudiopro.functions.table.FunctionValueTableGenerationMode
import com.example.calcstudiopro.functions.table.FunctionValueTableRetainedModeInputs
import com.example.calcstudiopro.functions.table.FunctionValueTableSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.ByteBuffer
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Base64

class FunctionStudyStoreTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val engine = MathExpressionEngine()

    @Test fun readsIndependentCspfV1FixtureWithDefaultsWithoutRewritingIt() {
        val directory = temporaryFolder.newFolder("golden-v1").toPath()
        val file = directory.resolve("working.cspf")
        val fixture = Base64.getDecoder().decode(
            "Q1NQRgAAAAEAAAC/AAAACWdvbGRlbi12MQAAAA9XT1JLSU5HX1NFU1NJT04AAAAAA1JBRAAAAAYAAAACZjEBAAAAA3grMQAAAAN4KzEAAAAEQkxVRQEAAAACZjIAAAAAAAAAAANSRUQBAAAAAmYzAAAAAAAAAAAFR1JFRU4BAAAAAmY0AAAAAAAAAAAFQU1CRVIBAAAAAmY1AAAAAAAAAAAGVklPTEVUAQAAAAJmNgAAAAAAAAAABENZQU4BAAAAAQBhQAQAAAAAAAAAAAAAFbuFWQ=="
        )
        Files.write(file, fixture)
        val loaded = success(FunctionStudyStore(directory, engine).loadWorkingSession())!!
        assertEquals(FunctionStudyId("golden-v1"), loaded.id)
        assertEquals("x+1", loaded.slot(FunctionSlotId.F1).validatedExpression)
        assertEquals(2.5, loaded.parameters.value('a'), 0.0)
        assertEquals(FunctionValueTableSettings(), loaded.valueTableSettings)
        assertEquals(1, ByteBuffer.wrap(fixture).getInt(4))
        assertTrue(fixture.contentEquals(Files.readAllBytes(file)))
        val changed = loaded.withDraft(FunctionSlotId.F2, "x+2")
        success(FunctionStudyStore(directory, engine).saveWorkingSession(changed, loaded.revision()))
        assertEquals(3, ByteBuffer.wrap(Files.readAllBytes(file)).getInt(4))
        val migrated = success(FunctionStudyStore(directory, engine).loadWorkingSession())!!
        assertEquals("x+1", migrated.slot(FunctionSlotId.F1).validatedExpression)
        assertEquals("x+2", migrated.slot(FunctionSlotId.F2).draft)
    }

    @Test fun cspfV3RoundTripsTableSettingsAndAnalysisHistoryWithoutPersistingResults() {
        val directory = temporaryFolder.newFolder("table-v2-round-trip").toPath()
        val store = FunctionStudyStore(directory, engine)
        val source = validate(
            validate(FunctionStudy.newWorkingSession(FunctionStudyId("table-v2")), FunctionSlotId.F1, "a*x"),
            FunctionSlotId.F2, "x+1"
        )
        val retained = FunctionValueTableRetainedModeInputs(
            intervalAndStep = FunctionValueTableGenerationMode.IntervalAndStep(-3.0, 3.0, 0.25),
            intervalAndCount = FunctionValueTableGenerationMode.IntervalAndCount(-5.0, 5.0, 21),
            customValues = FunctionValueTableGenerationMode.CustomValues("2,5; -1; 2,5")
        )
        val settings = FunctionValueTableSettings(
            generationMode = retained.intervalAndCount,
            selectedSlots = setOf(FunctionSlotId.F1),
            decimalPlaces = 12,
            scientificNotation = false,
            retainedModeInputs = retained
        ).selectMode(com.example.calcstudiopro.functions.table.FunctionValueTableModeId.CUSTOM_VALUES)
        val analysisSettings = FunctionAnalysisSettings(
            roots = FunctionAnalysisFormSettings(FunctionSlotId.F1, minimumX = -7.0, maximumX = 9.0, level = com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel.APPROFONDI),
            intersections = FunctionAnalysisFormSettings(FunctionSlotId.F1, FunctionSlotId.F2, -3.0, 4.0, 0.0,
                com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel.RAPIDE),
            functionStudy = FunctionAnalysisFormSettings(FunctionSlotId.F2, minimumX = -2.0, maximumX = 6.0,
                level = com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel.STANDARD),
            derivatives = FunctionAnalysisFormSettings(FunctionSlotId.F1, pointX = 0.125),
            tangentNormal = FunctionAnalysisFormSettings(FunctionSlotId.F2, pointX = -0.75)
        )
        val rootEntry = FunctionAnalysisHistoryEntry(
            id = "history-1", timestampEpochMillis = 123456L, type = FunctionAnalysisHistoryType.ROOTS,
            studyId = source.id, functionSlots = listOf(FunctionSlotId.F1), expressions = mapOf(FunctionSlotId.F1 to "a*x"),
            parameters = mapOf('a' to 2.5), angleMode = FunctionAngleMode.DEG, minimumX = -7.0, maximumX = 9.0,
            level = com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel.STANDARD
        )
        val intersectionEntry = FunctionAnalysisHistoryEntry(
            id = "history-2", timestampEpochMillis = 123455L, type = FunctionAnalysisHistoryType.INTERSECTIONS,
            studyId = source.id, functionSlots = listOf(FunctionSlotId.F1, FunctionSlotId.F2),
            expressions = mapOf(FunctionSlotId.F1 to "a*x", FunctionSlotId.F2 to "x+1"),
            parameters = mapOf('a' to 2.5), angleMode = FunctionAngleMode.DEG, minimumX = -3.0, maximumX = 4.0,
            level = com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel.RAPIDE
        )
        val study = source.withValueTableSettings(settings).withAnalysisSettings(analysisSettings).withAnalysisHistory(listOf(rootEntry, intersectionEntry))
        success(store.saveWorkingSession(study))
        val file = directory.resolve("working.cspf")
        assertEquals(3, ByteBuffer.wrap(Files.readAllBytes(file)).getInt(4))
        val restored = success(store.loadWorkingSession())!!
        assertEquals(settings, restored.valueTableSettings)
        assertEquals(analysisSettings, restored.analysisSettings)
        assertEquals(listOf(rootEntry, intersectionEntry), restored.analysisHistory)
        assertEquals(study.revision(), restored.revision())
        assertEquals(1.0, (restored.evaluate(FunctionSlotId.F1, 1.0) as com.example.calcstudiopro.functions.domain.FunctionEvaluationResult.Value).value, 0.0)
    }

    @Test fun readsIndependentCspfV2FixtureAndDefaultsF45WithoutRewritingUntilSave() {
        val directory = temporaryFolder.newFolder("golden-v2").toPath()
        val file = directory.resolve("working.cspf")
        val fixture = cspfV2Fixture()
        Files.write(file, fixture)
        val store = FunctionStudyStore(directory, engine)
        val loaded = success(store.loadWorkingSession())!!
        assertEquals("golden-v2", loaded.id.value)
        assertEquals(FunctionAnalysisSettings(), loaded.analysisSettings)
        assertTrue(loaded.analysisHistory.isEmpty())
        assertTrue(fixture.contentEquals(Files.readAllBytes(file)))
        val migratedSettings = loaded.analysisSettings.copy(
            derivatives = FunctionAnalysisFormSettings(selectedSlot = FunctionSlotId.F1, pointX = -0.25)
        )
        val changed = loaded.withAnalysisSettings(migratedSettings)
        success(store.saveWorkingSession(changed, loaded.revision()))
        assertEquals(3, ByteBuffer.wrap(Files.readAllBytes(file)).getInt(4))
        val migrated = success(store.loadWorkingSession())!!
        assertEquals(changed.revision(), migrated.revision())
    }

    @Test fun cspfV3RejectsAnOverLimitHistoryCountBeforeReadingEntries() {
        val directory = temporaryFolder.newFolder("oversized-analysis-history").toPath()
        val v2 = cspfV2Fixture()
        val payloadLength = ByteBuffer.wrap(v2).getInt(8)
        val payload = v2.copyOfRange(12, 12 + payloadLength)
        val v3Payload = java.io.ByteArrayOutputStream().use { bytes ->
            java.io.DataOutputStream(bytes).use { out ->
                out.write(payload)
                fun string(value: String) { val encoded = value.toByteArray(Charsets.UTF_8); out.writeInt(encoded.size); out.write(encoded) }
                repeat(5) {
                    string("f1"); string("f2")
                    out.writeDouble(-5.0); out.writeDouble(5.0); out.writeDouble(2.0); string("STANDARD")
                }
                out.writeInt(31)
            }
            bytes.toByteArray()
        }
        val crc = java.util.zip.CRC32().apply { update(v3Payload) }.value
        val malformed = java.io.ByteArrayOutputStream().use { bytes ->
            java.io.DataOutputStream(bytes).use { out ->
                out.writeInt(0x43535046); out.writeInt(3); out.writeInt(v3Payload.size); out.write(v3Payload); out.writeLong(crc)
            }
            bytes.toByteArray()
        }
        Files.write(directory.resolve("working.cspf"), malformed)
        val result = FunctionStudyStore(directory, engine).loadWorkingSession()
        assertEquals(StudyStoreError.CORRUPT_DATA, failure(result).error)
    }

    @Test fun cspfV2SettingsAreIncludedInNamedAndRecoveryStudyRecords() {
        val directory = temporaryFolder.newFolder("table-study-kinds").toPath()
        val store = FunctionStudyStore(directory, engine)
        val settings = FunctionValueTableSettings(
            generationMode = FunctionValueTableGenerationMode.CustomValues("1; -2; 1"),
            selectedSlots = setOf(FunctionSlotId.F1),
            decimalPlaces = 6
        )
        val named = validate(FunctionStudy.newNamedStudy("Table config", FunctionStudyId("named-table")), FunctionSlotId.F1, "x")
            .withValueTableSettings(settings)
        success(store.createNamedStudy(named))
        assertEquals(settings, success(store.loadNamedStudy(named.id)).valueTableSettings)
        val recovery = named.asRecoverySession()
        success(store.saveRecoverySession(recovery))
        assertEquals(settings, success(store.loadRecoverySession())!!.valueTableSettings)
    }

    @Test fun cspfV2RejectsInvalidTableSettingsOnWriteAndRead() {
        val directory = temporaryFolder.newFolder("invalid-table-settings").toPath()
        val store = FunctionStudyStore(directory, engine)
        val source = FunctionStudy.newWorkingSession(FunctionStudyId("invalid-table-settings"))
        val invalid = source.withValueTableSettings(FunctionValueTableSettings(decimalPlaces = 13))
        assertEquals(StudyStoreError.INVALID_STUDY, failure(store.saveWorkingSession(invalid)).error)
        val good = validate(source, FunctionSlotId.F1, "x").withValueTableSettings(
            FunctionValueTableSettings(selectedSlots = setOf(FunctionSlotId.F1))
        )
        success(store.saveWorkingSession(good))
        val path = directory.resolve("working.cspf")
        val bytes = Files.readAllBytes(path)
        val payloadSize = ByteBuffer.wrap(bytes).getInt(8)
        val payloadEnd = 12 + payloadSize
        ByteBuffer.wrap(bytes, payloadEnd - 5, 4).putInt(13)
        val payload = bytes.copyOfRange(12, payloadEnd)
        val checksum = java.util.zip.CRC32().apply { update(payload) }.value
        ByteBuffer.wrap(bytes, payloadEnd, 8).putLong(checksum)
        Files.write(path, bytes)
        assertEquals(StudyStoreError.CORRUPT_DATA, failure(store.loadWorkingSession()).error)
    }

    @Test fun workingSessionRoundTripsAllFieldsAndRebuildsValidatedAsts() {
        val directory = temporaryFolder.newFolder("round-trip").toPath()
        val store = FunctionStudyStore(directory, engine)
        var study = FunctionStudy.newWorkingSession(FunctionStudyId("working-id"))
        study = validate(study, FunctionSlotId.F1, "sin(x)").withDraft(FunctionSlotId.F1, "sin(")
        study = validate(study, FunctionSlotId.F2, "a*x").withDraft(FunctionSlotId.F2, "a*x+")
        study = study.withColor(FunctionSlotId.F1, FunctionColor.CYAN)
            .withColor(FunctionSlotId.F2, FunctionColor.CYAN)
            .withVisibility(FunctionSlotId.F1, false)
            .withVisibility(FunctionSlotId.F5, false)
            .withAngleMode(FunctionAngleMode.DEG)
        study = (study.withParameter('A', 4.0) as com.example.calcstudiopro.functions.domain.StudyParameterUpdate.Updated).study

        assertTrue(store.saveWorkingSession(study) is StudyStoreResult.Success)
        val loaded = success(store.loadWorkingSession())!!
        assertEquals(study.revision(), loaded.revision())
        assertEquals(6, loaded.slots.size)
        assertEquals(listOf("f1", "f2", "f3", "f4", "f5", "f6"), loaded.slots.map { it.id.code })
        assertEquals("sin(x)", loaded.slot(FunctionSlotId.F1).validatedExpression)
        assertEquals("sin(", loaded.slot(FunctionSlotId.F1).draft)
        assertEquals("a*x", loaded.slot(FunctionSlotId.F2).validatedExpression)
        assertEquals("a*x+", loaded.slot(FunctionSlotId.F2).draft)
        assertNull(loaded.slot(FunctionSlotId.F3).validatedExpression)
        assertEquals(FunctionColor.CYAN, loaded.slot(FunctionSlotId.F1).color)
        assertEquals(FunctionColor.CYAN, loaded.slot(FunctionSlotId.F2).color)
        assertFalse(loaded.slot(FunctionSlotId.F1).isVisible)
        assertFalse(loaded.slot(FunctionSlotId.F5).isVisible)
        assertEquals(4.0, loaded.parameters.value('a'), 0.0)
        assertEquals(FunctionAngleMode.DEG, loaded.angleMode)
        assertEquals(1.0, value(loaded.evaluate(FunctionSlotId.F1, 90.0)), 1e-12)
        assertEquals(8.0, value(loaded.evaluate(FunctionSlotId.F2, 2.0)), 0.0)
    }

    @Test fun newlyAddedPaletteColorRoundTripsAndLegacyCspfColorNamesRemainReadable() {
        val directory = temporaryFolder.newFolder("palette-compatibility").toPath()
        val store = FunctionStudyStore(directory, engine)
        var study = FunctionStudy.newWorkingSession(FunctionStudyId("palette-compat"))
            .withColor(FunctionSlotId.F1, FunctionColor.NAVY)
        success(store.saveWorkingSession(study))
        val savedRevision = success(store.loadWorkingSession())!!.also {
            assertEquals(FunctionColor.NAVY, it.slot(FunctionSlotId.F1).color)
        }.revision()

        // CSPF v1 stores enum names; all pre-existing names and ARGB values stay unchanged.
        val legacyColors = listOf(
            FunctionColor.BLUE, FunctionColor.RED, FunctionColor.GREEN,
            FunctionColor.AMBER, FunctionColor.VIOLET, FunctionColor.CYAN
        )
        legacyColors.forEachIndexed { index, color ->
            study = study.withColor(FunctionSlotId.ordered[index], color)
        }
        success(store.saveWorkingSession(study, savedRevision))
        val loaded = success(store.loadWorkingSession())!!
        assertEquals(legacyColors, loaded.slots.map { it.color })
        assertEquals(
            listOf(0xFF2563EB, 0xFFDC2626, 0xFF059669, 0xFFD97706, 0xFF7C3AED, 0xFF0891B2),
            legacyColors.map { it.argb }
        )
    }

    @Test fun absentWorkingSessionReturnsAUsableDefaultWithoutPersistingIt() {
        val directory = temporaryFolder.newFolder("absent-session").toPath()
        val store = FunctionStudyStore(directory, engine)
        val result = success(store.loadOrCreateWorkingSession())
        assertEquals(FunctionStudyKind.WORKING_SESSION, result.kind)
        assertEquals(6, result.slots.size)
        assertFalse(Files.exists(directory.resolve("working.cspf")))
        assertNull(success(store.loadWorkingSession()))
    }

    @Test fun namedStudiesRemainIndependentFromWorkingSessionAndSupportCrud() {
        val directory = temporaryFolder.newFolder("named").toPath()
        val store = FunctionStudyStore(directory, engine)
        var working = FunctionStudy.newWorkingSession(FunctionStudyId("work"))
        working = validate(working, FunctionSlotId.F1, "x+1")
        success(store.saveWorkingSession(working))

        var named = FunctionStudy.newNamedStudy("Courbe A", FunctionStudyId("named-a"))
        named = validate(named, FunctionSlotId.F1, "x+10")
        success(store.createNamedStudy(named))
        assertEquals(StudyStoreError.DUPLICATE_ID, failure(store.createNamedStudy(named)).error)
        assertEquals(listOf(NamedStudySummary(named.id, "Courbe A")), success(store.listNamedStudies()))

        val expectedWorking = working.revision()
        working = validate(working.withDraft(FunctionSlotId.F1, "x+2"), FunctionSlotId.F1, "x+2")
        success(store.saveWorkingSession(working, expectedWorking))
        assertEquals("x+10", success(store.loadNamedStudy(named.id)).slot(FunctionSlotId.F1).validatedExpression)

        val loadedNamed = success(store.loadNamedStudy(named.id))
        named = validate(loadedNamed.withDraft(FunctionSlotId.F1, "x+20"), FunctionSlotId.F1, "x+20")
        success(store.updateNamedStudy(named, loadedNamed.revision()))
        success(store.renameNamedStudy(named.id, "Courbe renommée"))
        val reloaded = success(store.loadNamedStudy(named.id))
        assertEquals("Courbe renommée", reloaded.name)
        assertEquals("x+20", reloaded.slot(FunctionSlotId.F1).validatedExpression)
        assertEquals(1, success(store.listNamedStudies()).size)

        success(store.deleteNamedStudy(named.id))
        assertEquals(StudyStoreError.NOT_FOUND, failure(store.loadNamedStudy(named.id)).error)
        assertEquals(StudyStoreError.NOT_FOUND, failure(store.deleteNamedStudy(named.id)).error)
    }

    @Test fun twoNamedStudiesRoundTripAllSixSlotsWithoutCrossContamination() {
        val store = FunctionStudyStore(temporaryFolder.newFolder("two-named-studies-six-slots").toPath(), engine)
        fun named(id: String, offset: Int, mode: FunctionAngleMode): FunctionStudy {
            var study = FunctionStudy.newNamedStudy("Study $id", FunctionStudyId(id)).withAngleMode(mode)
            FunctionSlotId.ordered.forEach { slot ->
                val expression = "a*x+${offset + slot.number}"
                study = validate(study, slot, expression)
            }
            study = study.withDraft(FunctionSlotId.F5, "sqrt(")
                .withColor(FunctionSlotId.F5, FunctionColor.NAVY)
                .withVisibility(FunctionSlotId.F4, false)
            return (study.withParameter('a', offset.toDouble()) as com.example.calcstudiopro.functions.domain.StudyParameterUpdate.Updated).study
        }
        val first = named("six-a", 2, FunctionAngleMode.RAD)
        val second = named("six-b", 7, FunctionAngleMode.DEG)
        success(store.createNamedStudy(first)); success(store.createNamedStudy(second))

        val restoredFirst = success(store.loadNamedStudy(first.id))
        val restoredSecond = success(store.loadNamedStudy(second.id))
        fun assertStudy(expected: FunctionStudy, actual: FunctionStudy, offset: Int, mode: FunctionAngleMode) {
            assertEquals(expected.revision(), actual.revision())
            assertEquals(FunctionSlotId.ordered, actual.slots.map { it.id })
            assertEquals(mode, actual.angleMode)
            assertEquals(offset.toDouble(), actual.parameters.value('A'), 0.0)
            assertEquals("sqrt(", actual.slot(FunctionSlotId.F5).draft)
            assertEquals("a*x+${offset + 5}", actual.slot(FunctionSlotId.F5).validatedExpression)
            assertEquals(FunctionColor.NAVY, actual.slot(FunctionSlotId.F5).color)
            assertFalse(actual.slot(FunctionSlotId.F4).isVisible)
            assertEquals(offset * 2.0 + 6.0, value(actual.evaluate(FunctionSlotId.F6, 1.0)), 0.0)
        }
        assertStudy(first, restoredFirst, 2, FunctionAngleMode.RAD)
        assertStudy(second, restoredSecond, 7, FunctionAngleMode.DEG)
        assertEquals("a*x+3", restoredFirst.slot(FunctionSlotId.F1).validatedExpression)
        assertEquals("a*x+8", restoredSecond.slot(FunctionSlotId.F1).validatedExpression)
    }

    @Test fun truncatedWorkingRecordIsReportedAndNeverReplacedByLoadOrCreate() {
        val directory = temporaryFolder.newFolder("truncated-working-record").toPath()
        val store = FunctionStudyStore(directory, engine)
        val original = validate(FunctionStudy.newWorkingSession(FunctionStudyId("valid-before-truncation")), FunctionSlotId.F6, "x+6")
        success(store.saveWorkingSession(original))
        val file = directory.resolve("working.cspf")
        val bytes = Files.readAllBytes(file)
        Files.write(file, bytes.copyOf(bytes.size - 3))
        val truncated = Files.readAllBytes(file)

        assertEquals(StudyStoreError.CORRUPT_DATA, failure(store.loadWorkingSession()).error)
        assertEquals(StudyStoreError.CORRUPT_DATA, failure(store.loadOrCreateWorkingSession()).error)
        assertTrue("corrupt record bytes must remain available for diagnosis", truncated.contentEquals(Files.readAllBytes(file)))
    }

    @Test fun recoverySessionIsSeparateAndReplacementRequiresExplicitOptIn() {
        val store = FunctionStudyStore(temporaryFolder.newFolder("recovery").toPath(), engine)
        val named = validate(FunctionStudy.newNamedStudy("Saved", FunctionStudyId("saved")), FunctionSlotId.F1, "x+4")
        success(store.createNamedStudy(named))
        val first = FunctionStudy.newRecoverySession(FunctionStudyId("recovery-1"))
            .withDraft(FunctionSlotId.F1, "sqrt(")
        success(store.saveRecoverySession(first))
        val second = FunctionStudy.newRecoverySession(FunctionStudyId("recovery-2"))
            .withDraft(FunctionSlotId.F2, "a*x+")
        assertEquals(StudyStoreError.RECOVERY_ALREADY_EXISTS, failure(store.saveRecoverySession(second)).error)
        assertEquals("sqrt(", success(store.loadRecoverySession())!!.slot(FunctionSlotId.F1).draft)

        val expectedRecovery = success(store.loadRecoverySession())!!.revision()
        success(store.saveRecoverySession(second, allowReplace = true, expectedRevision = expectedRecovery))
        val recovered = success(store.loadRecoverySession())!!
        assertEquals("a*x+", recovered.slot(FunctionSlotId.F2).draft)
        assertEquals("x+4", success(store.loadNamedStudy(named.id)).slot(FunctionSlotId.F1).validatedExpression)
        success(store.deleteRecoverySession())
        assertNull(success(store.loadRecoverySession()))
    }

    @Test fun unknownVersionIsReportedAndCannotBeOverwritten() {
        val directory = temporaryFolder.newFolder("version").toPath()
        val store = FunctionStudyStore(directory, engine)
        val original = validate(FunctionStudy.newWorkingSession(FunctionStudyId("versioned")), FunctionSlotId.F1, "x+1")
        success(store.saveWorkingSession(original))
        val file = directory.resolve("working.cspf")
        val bytes = Files.readAllBytes(file)
        ByteBuffer.wrap(bytes).putInt(4, 99)
        Files.write(file, bytes)

        assertEquals(StudyStoreError.INCOMPATIBLE_VERSION, failure(store.loadWorkingSession()).error)
        val replacement = validate(original.withDraft(FunctionSlotId.F1, "x+2"), FunctionSlotId.F1, "x+2")
        assertEquals(StudyStoreError.INCOMPATIBLE_VERSION, failure(store.saveWorkingSession(replacement)).error)
        assertEquals(99, ByteBuffer.wrap(Files.readAllBytes(file)).getInt(4))
    }

    @Test fun checksumAndMalformedPayloadAreReportedAsCorruption() {
        val directory = temporaryFolder.newFolder("corrupt").toPath()
        val store = FunctionStudyStore(directory, engine)
        val study = FunctionStudy.newWorkingSession(FunctionStudyId("corruptible"))
        success(store.saveWorkingSession(study))
        val file = directory.resolve("working.cspf")
        val bytes = Files.readAllBytes(file)
        bytes[bytes.lastIndex - 8] = (bytes[bytes.lastIndex - 8].toInt() xor 0x40).toByte()
        Files.write(file, bytes)
        assertEquals(StudyStoreError.CORRUPT_DATA, failure(store.loadWorkingSession()).error)
    }

    @Test fun oversizedWorkingFileIsRejectedWithABoundedReadError() {
        val directory = temporaryFolder.newFolder("oversized").toPath()
        val store = FunctionStudyStore(directory, engine)
        val file = directory.resolve("working.cspf")
        val oversized = ByteArray(4 * 1024 * 1024 + 1)
        Files.write(file, oversized)

        assertEquals(StudyStoreError.FILE_TOO_LARGE, failure(store.loadWorkingSession()).error)
        assertEquals(StudyStoreError.FILE_TOO_LARGE, failure(store.loadOrCreateWorkingSession()).error)
        assertEquals(oversized.size.toLong(), Files.size(file))
    }

    @Test fun inaccessibleSessionIsNotTreatedAsAbsentAndReadFailurePreservesBytes() {
        val directory = temporaryFolder.newFolder("read-access").toPath()
        val normalStore = FunctionStudyStore(directory, engine)
        assertNull(success(normalStore.loadWorkingSession()))
        val saved = validate(FunctionStudy.newWorkingSession(FunctionStudyId("protected")), FunctionSlotId.F1, "x+1")
        success(normalStore.saveWorkingSession(saved))
        val file = directory.resolve("working.cspf")
        val originalBytes = Files.readAllBytes(file)

        val deniedReader = BoundedRecordReader { path ->
            if (path.fileName.toString() == "working.cspf") throw AccessDeniedException(path.toString())
            NioBoundedRecordReader.read(path)
        }
        val inaccessibleStore = FunctionStudyStore(
            directory,
            engine,
            AtomicFileWriter { target, bytes -> Files.write(target, bytes) },
            deniedReader
        )

        assertEquals(StudyStoreError.STORAGE, failure(inaccessibleStore.loadWorkingSession()).error)
        assertEquals(StudyStoreError.STORAGE, failure(inaccessibleStore.loadOrCreateWorkingSession()).error)
        val changed = validate(saved.withDraft(FunctionSlotId.F1, "x+2"), FunctionSlotId.F1, "x+2")
        assertEquals(
            StudyStoreError.STORAGE,
            failure(inaccessibleStore.saveWorkingSession(changed, saved.revision())).error
        )
        assertTrue(originalBytes.contentEquals(Files.readAllBytes(file)))
        assertEquals(saved.revision(), success(normalStore.loadWorkingSession())!!.revision())
    }

    @Test fun namedLoadRejectsRecordWhoseStoredIdDoesNotMatchRequestedId() {
        val directory = temporaryFolder.newFolder("id-mismatch").toPath()
        val store = FunctionStudyStore(directory, engine)
        val stored = FunctionStudy.newNamedStudy("Stored", FunctionStudyId("stored-id"))
        success(store.createNamedStudy(stored))
        val namedDirectory = directory.resolve("named")
        val source = Files.list(namedDirectory).use { it.findFirst().orElseThrow() }
        val requestedId = FunctionStudyId("requested-id")
        val requestedFileName = MessageDigest.getInstance("SHA-256")
            .digest(requestedId.value.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) } + ".cspf"
        Files.copy(source, namedDirectory.resolve(requestedFileName))

        assertEquals(
            StudyStoreError.STUDY_ID_MISMATCH,
            failure(store.loadNamedStudy(requestedId)).error
        )
    }

    @Test fun writeFailureLeavesPreviouslyCommittedRecordReadable() {
        val directory = temporaryFolder.newFolder("write-failure").toPath()
        val goodStore = FunctionStudyStore(directory, engine)
        val old = validate(FunctionStudy.newWorkingSession(FunctionStudyId("stable-session")), FunctionSlotId.F1, "x+1")
        success(goodStore.saveWorkingSession(old))

        val failingStore = FunctionStudyStore(directory, engine, AtomicFileWriter { _, _ -> throw IOException("Injected write failure") })
        val changed = validate(old.withDraft(FunctionSlotId.F1, "x+2"), FunctionSlotId.F1, "x+2")
        val expected = success(failingStore.loadWorkingSession())!!.revision()
        assertEquals(StudyStoreError.STORAGE, failure(failingStore.saveWorkingSession(changed, expected)).error)
        assertEquals(old.revision(), success(goodStore.loadWorkingSession())!!.revision())
    }

    @Test fun staleWriterCannotOverwriteARevisionSavedByAnotherStoreInstance() {
        val directory = temporaryFolder.newFolder("stale-writer").toPath()
        val firstStore = FunctionStudyStore(directory, engine)
        val secondStore = FunctionStudyStore(directory, engine)
        val initial = validate(FunctionStudy.newWorkingSession(FunctionStudyId("shared")), FunctionSlotId.F1, "x+1")
        success(firstStore.saveWorkingSession(initial))
        val firstLoaded = success(firstStore.loadWorkingSession())!!
        val secondLoaded = success(secondStore.loadWorkingSession())!!
        val firstUpdate = validate(firstLoaded.withDraft(FunctionSlotId.F1, "x+2"), FunctionSlotId.F1, "x+2")
        val staleUpdate = validate(secondLoaded.withDraft(FunctionSlotId.F1, "x+3"), FunctionSlotId.F1, "x+3")

        success(firstStore.saveWorkingSession(firstUpdate, firstLoaded.revision()))
        assertEquals(
            StudyStoreError.CONCURRENT_MODIFICATION,
            failure(secondStore.saveWorkingSession(staleUpdate, secondLoaded.revision())).error
        )
        assertEquals("x+2", success(secondStore.loadWorkingSession())!!.slot(FunctionSlotId.F1).validatedExpression)
    }

    @Test fun storageAccessFailureIsReturnedAsAResult() {
        val parentFile = temporaryFolder.newFile("not-a-directory")
        val store = FunctionStudyStore(parentFile.toPath().resolve("child"), engine)
        assertEquals(StudyStoreError.STORAGE, failure(store.loadWorkingSession()).error)
    }

    @Test fun restoreRecompilesValidatedExpressionsButIgnoresInvalidDrafts() {
        val source = validate(FunctionStudy.newWorkingSession(), FunctionSlotId.F1, "x+1")
            .withDraft(FunctionSlotId.F1, "sqrt(")
        val restored = FunctionStudy.restore(source.revision(), engine) as FunctionStudyRestoreResult.Restored
        assertEquals("sqrt(", restored.study.slot(FunctionSlotId.F1).draft)
        assertEquals(3.0, value(restored.study.evaluate(FunctionSlotId.F1, 2.0)), 0.0)
    }

    @Test fun previouslyValidatedExpressionThatNoLongerCompilesIsNotSilentlyReplaced() {
        val source = validate(FunctionStudy.newWorkingSession(), FunctionSlotId.F1, "x+1")
        val revision = source.revision()
        val changedSlots = revision.slots.map { slot ->
            if (slot.id == FunctionSlotId.F1) slot.copy(validatedExpression = "x+") else slot
        }
        val invalidRevision = FunctionStudyRevision(
            revision.studyId, revision.kind, revision.name, changedSlots, revision.parameters, revision.angleMode
        )
        val result = FunctionStudy.restore(invalidRevision, engine)
        assertTrue(result is FunctionStudyRestoreResult.SavedExpressionNoLongerCompiles)
        assertEquals("x+1", source.slot(FunctionSlotId.F1).validatedExpression)
    }

    /** Independent CSPF v2 fixture writer, intentionally does not call the production codec. */
    private fun cspfV2Fixture(): ByteArray {
        val payloadBytes = java.io.ByteArrayOutputStream().use { bytes ->
            java.io.DataOutputStream(bytes).use { out ->
                fun string(value: String) { val encoded = value.toByteArray(Charsets.UTF_8); out.writeInt(encoded.size); out.write(encoded) }
                string("golden-v2"); string("WORKING_SESSION"); out.writeByte(0); string("RAD")
                out.writeInt(6)
                listOf("f1" to "BLUE", "f2" to "RED", "f3" to "GREEN", "f4" to "AMBER", "f5" to "VIOLET", "f6" to "CYAN").forEach { (slot, color) ->
                    string(slot); out.writeByte(0); string(""); string(color); out.writeByte(1)
                }
                out.writeInt(0)
                string("INTERVAL_AND_STEP")
                out.writeDouble(-2.0); out.writeDouble(2.0); out.writeDouble(0.5)
                out.writeDouble(-2.0); out.writeDouble(2.0); out.writeInt(9); string("0")
                repeat(6) { out.writeByte(0) }
                out.writeInt(4); out.writeByte(1)
            }
            bytes.toByteArray()
        }
        val checksum = java.util.zip.CRC32().apply { update(payloadBytes) }.value
        return java.io.ByteArrayOutputStream().use { bytes ->
            java.io.DataOutputStream(bytes).use { out ->
                out.writeInt(0x43535046); out.writeInt(2); out.writeInt(payloadBytes.size); out.write(payloadBytes); out.writeLong(checksum)
            }
            bytes.toByteArray()
        }
    }

    private fun validate(study: FunctionStudy, id: FunctionSlotId, text: String): FunctionStudy {
        val edited = study.withDraft(id, text)
        return when (val result = edited.validateFunction(id, engine)) {
            is com.example.calcstudiopro.functions.domain.StudyValidationResult.Accepted -> result.study
            is com.example.calcstudiopro.functions.domain.StudyValidationResult.Rejected -> throw AssertionError(result.error)
        }
    }

    private fun <T> success(result: StudyStoreResult<T>): T = when (result) {
        is StudyStoreResult.Success -> result.value
        is StudyStoreResult.Failure -> throw AssertionError("Store failed: ${result.error}: ${result.detail}")
    }

    private fun failure(result: StudyStoreResult<*>): StudyStoreResult.Failure = when (result) {
        is StudyStoreResult.Failure -> result
        is StudyStoreResult.Success -> throw AssertionError("Expected store failure, received ${result.value}")
    }

    private fun value(result: com.example.calcstudiopro.functions.domain.FunctionEvaluationResult): Double = when (result) {
        is com.example.calcstudiopro.functions.domain.FunctionEvaluationResult.Value -> result.value
        else -> throw AssertionError("Unexpected evaluation result: $result")
    }
}
