package com.example.calcstudiopro.functions

import com.example.calcstudiopro.domain.functions.MathExpressionEngine
import com.example.calcstudiopro.functions.domain.FunctionSlotId
import com.example.calcstudiopro.functions.domain.FunctionStudy
import com.example.calcstudiopro.functions.domain.FunctionStudyId
import com.example.calcstudiopro.functions.domain.FunctionAnalysisFormSettings
import com.example.calcstudiopro.functions.domain.FunctionAnalysisSettings
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryEntry
import com.example.calcstudiopro.functions.domain.FunctionAnalysisHistoryType
import com.example.calcstudiopro.domain.functions.FunctionAngleMode
import com.example.calcstudiopro.domain.functions.analysis.RootSearchLevel
import com.example.calcstudiopro.functions.persistence.FunctionStudyStore
import com.example.calcstudiopro.functions.persistence.StudyStoreError
import com.example.calcstudiopro.functions.persistence.StudyStoreResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean

class FunctionStudyManagementViewModelTest {
    @get:Rule val temporaryFolder = TemporaryFolder()
    private val engine = MathExpressionEngine()

    private fun store(name: String = "management") =
        FunctionStudyStore(temporaryFolder.newFolder(name).toPath(), engine)

    @Test fun newStudyCreatesSixEmptyOrderedSlotsAndAutosavesTheNewWorkingCopy() {
        val store = store("new-study")
        val viewModel = FunctionStudyViewModel(store)
        val oldId = viewModel.state.value.study!!.id

        assertEquals(StudyManagementResult.Completed, viewModel.createNewStudy())

        val created = viewModel.state.value.study!!
        assertTrue(created.id != oldId)
        assertEquals(listOf("f1", "f2", "f3", "f4", "f5", "f6"), created.slots.map { it.id.code })
        assertTrue(created.slots.all { it.validatedExpression == null && it.draft.isEmpty() })
        assertEquals(created.revision(), success(store.loadWorkingSession())!!.revision())
        assertFalse(viewModel.state.value.hasUnsavedChanges)
    }

    @Test fun saveAsAndExplicitSaveUpdateOnlyTheNamedStudy() {
        val store = store("save-as")
        val viewModel = FunctionStudyViewModel(store)
        viewModel.updateDraft(FunctionSlotId.F1, "x+1")
        assertTrue(viewModel.validateDraft(FunctionSlotId.F1) is com.example.calcstudiopro.functions.domain.StudyValidationResult.Accepted)
        viewModel.updateDraft(FunctionSlotId.F1, "x+")

        assertEquals(StudyManagementResult.Completed, viewModel.saveAs("Courbe A"))
        val summary = success(store.listNamedStudies()).single()
        val namedRevision = success(store.loadNamedStudy(summary.id))!!.revision()
        assertEquals("x+1", success(store.loadNamedStudy(summary.id))!!.slot(FunctionSlotId.F1).validatedExpression)
        assertEquals("x+", success(store.loadNamedStudy(summary.id))!!.slot(FunctionSlotId.F1).draft)
        assertFalse(viewModel.state.value.hasUnsavedChanges)

        viewModel.updateDraft(FunctionSlotId.F1, "x+2")
        assertTrue(viewModel.state.value.hasUnsavedChanges)
        assertEquals(StudyManagementResult.Completed, viewModel.saveCurrent())
        assertFalse(viewModel.state.value.hasUnsavedChanges)
        assertEquals("x+2", success(store.loadNamedStudy(summary.id))!!.slot(FunctionSlotId.F1).draft)
        assertTrue(namedRevision != success(store.loadNamedStudy(summary.id))!!.revision())
    }

    @Test fun saveAsReassociatesEveryHistoryTypeAndPreservesTheSourceAndStudySettings() {
        val store = store("save-as-analysis-history")
        val viewModel = FunctionStudyViewModel(store)
        viewModel.updateDraft(FunctionSlotId.F1, "a*x")
        assertTrue(viewModel.validateDraft(FunctionSlotId.F1) is com.example.calcstudiopro.functions.domain.StudyValidationResult.Accepted)
        viewModel.updateDraft(FunctionSlotId.F2, "x+1")
        assertTrue(viewModel.validateDraft(FunctionSlotId.F2) is com.example.calcstudiopro.functions.domain.StudyValidationResult.Accepted)
        assertTrue(viewModel.setParameter('a', 2.5))
        viewModel.setAngleMode(FunctionAngleMode.DEG)
        val settings = FunctionAnalysisSettings(
            roots = FunctionAnalysisFormSettings(FunctionSlotId.F1, minimumX = -8.0, maximumX = 9.0, level = RootSearchLevel.APPROFONDI),
            intersections = FunctionAnalysisFormSettings(FunctionSlotId.F1, FunctionSlotId.F2, -3.0, 4.0, level = RootSearchLevel.RAPIDE),
            functionStudy = FunctionAnalysisFormSettings(FunctionSlotId.F2, minimumX = -2.0, maximumX = 6.0, level = RootSearchLevel.STANDARD),
            derivatives = FunctionAnalysisFormSettings(FunctionSlotId.F1, pointX = 0.25),
            tangentNormal = FunctionAnalysisFormSettings(FunctionSlotId.F2, pointX = -0.5)
        )
        assertTrue(viewModel.updateAnalysisSettings(settings))
        val sourceStudy = viewModel.state.value.study!!
        val sourceId = sourceStudy.id
        val parameterSnapshot = mapOf('a' to 2.5)
        val entries = listOf(
            FunctionAnalysisHistoryEntry("roots", 500L, FunctionAnalysisHistoryType.ROOTS, sourceId,
                listOf(FunctionSlotId.F1), mapOf(FunctionSlotId.F1 to "a*x"), parameterSnapshot,
                FunctionAngleMode.DEG, -8.0, 9.0, level = RootSearchLevel.STANDARD),
            FunctionAnalysisHistoryEntry("intersections", 400L, FunctionAnalysisHistoryType.INTERSECTIONS, sourceId,
                listOf(FunctionSlotId.F1, FunctionSlotId.F2), mapOf(FunctionSlotId.F1 to "a*x", FunctionSlotId.F2 to "x+1"),
                parameterSnapshot, FunctionAngleMode.DEG, -3.0, 4.0, level = RootSearchLevel.RAPIDE),
            FunctionAnalysisHistoryEntry("study", 300L, FunctionAnalysisHistoryType.FUNCTION_STUDY, sourceId,
                listOf(FunctionSlotId.F2), mapOf(FunctionSlotId.F2 to "x+1"), emptyMap(), FunctionAngleMode.DEG,
                -2.0, 6.0, level = RootSearchLevel.STANDARD),
            FunctionAnalysisHistoryEntry("derivatives", 200L, FunctionAnalysisHistoryType.DERIVATIVES, sourceId,
                listOf(FunctionSlotId.F1), mapOf(FunctionSlotId.F1 to "a*x"), parameterSnapshot, FunctionAngleMode.DEG,
                pointX = 0.25),
            FunctionAnalysisHistoryEntry("tangent", 100L, FunctionAnalysisHistoryType.TANGENT_NORMAL, sourceId,
                listOf(FunctionSlotId.F2), mapOf(FunctionSlotId.F2 to "x+1"), emptyMap(), FunctionAngleMode.DEG,
                pointX = -0.5)
        )
        entries.forEach { assertTrue("Could not add ${it.id}", viewModel.addAnalysisHistoryEntry(it)) }
        val sourceAfterHistory = viewModel.state.value.study!!
        val sourceRevision = sourceAfterHistory.revision()

        assertEquals(StudyManagementResult.Completed, viewModel.saveAs("Analyse sauvegardée"))
        val namedSummary = success(store.listNamedStudies()).single()
        val named = success(store.loadNamedStudy(namedSummary.id))!!
        assertTrue(named.id != sourceId)
        assertEquals(settings, named.analysisSettings)
        assertEquals(entries.map { it.id }.toSet(), named.analysisHistory.map { it.id }.toSet())
        assertTrue(named.analysisHistory.all { it.studyId == named.id })
        entries.forEach { expected ->
            assertEquals(expected.withStudyId(named.id), named.analysisHistory.first { it.id == expected.id })
        }

        // The immutable working source still refers to its original study ID and original history snapshots.
        assertEquals(sourceId, sourceAfterHistory.id)
        assertEquals(sourceRevision, sourceAfterHistory.revision())
        assertTrue(sourceAfterHistory.analysisHistory.all { it.studyId == sourceId })

        // A named study can be saved again without changing its identity or detaching its history.
        viewModel.updateDraft(FunctionSlotId.F1, "a*x+1")
        assertEquals(StudyManagementResult.Completed, viewModel.saveCurrent())
        val savedAgain = success(store.loadNamedStudy(named.id))!!
        assertEquals(named.id, savedAgain.id)
        assertEquals(named.analysisHistory, savedAgain.analysisHistory)
        assertTrue(savedAgain.analysisHistory.all { it.studyId == savedAgain.id })
    }

    @Test fun saveAsWriteFailureWithAnalysisHistoryIsReturnedWithoutChangingTheActiveStudy() {
        val directory = temporaryFolder.newFolder("save-as-history-write-failure").toPath()
        val normalStore = FunctionStudyStore(directory, engine)
        val initial = FunctionStudyViewModel(normalStore)
        initial.updateDraft(FunctionSlotId.F1, "x^2")
        assertTrue(initial.validateDraft(FunctionSlotId.F1) is com.example.calcstudiopro.functions.domain.StudyValidationResult.Accepted)
        val sourceId = initial.state.value.study!!.id
        val entry = FunctionAnalysisHistoryEntry(
            id = "history-write-failure", timestampEpochMillis = 123L, type = FunctionAnalysisHistoryType.ROOTS,
            studyId = sourceId, functionSlots = listOf(FunctionSlotId.F1), expressions = mapOf(FunctionSlotId.F1 to "x^2"),
            parameters = emptyMap(), angleMode = FunctionAngleMode.RAD, minimumX = -1.0, maximumX = 1.0,
            level = RootSearchLevel.STANDARD
        )
        assertTrue(initial.addAnalysisHistoryEntry(entry))

        val failWrites = AtomicBoolean(false)
        val controlledStore = FunctionStudyStore(directory, engine,
            com.example.calcstudiopro.functions.persistence.AtomicFileWriter { target, bytes ->
                if (failWrites.get()) throw IOException("Injected write failure")
                Files.write(target, bytes)
            })
        val viewModel = FunctionStudyViewModel(controlledStore)
        assertEquals(entry, viewModel.state.value.study!!.analysisHistory.single())
        failWrites.set(true)

        val result = viewModel.saveAs("Ne doit pas être créée")

        assertTrue(result is StudyManagementResult.Failed)
        assertNotNull(viewModel.state.value.operationError)
        assertEquals(sourceId, viewModel.state.value.study!!.id)
        assertEquals(entry, viewModel.state.value.study!!.analysisHistory.single())
        assertTrue(success(normalStore.listNamedStudies()).isEmpty())
    }

    @Test fun openingNamedStudyLoadsSlotsAndDraftsIntoAnIndependentWorkingSession() {
        val store = store("open-named")
        var named = FunctionStudy.newNamedStudy("Saved", FunctionStudyId("saved-id"))
            .withDraft(FunctionSlotId.F1, "sin(")
            .withColor(FunctionSlotId.F2, com.example.calcstudiopro.functions.domain.FunctionColor.NAVY)
        success(store.createNamedStudy(named))
        val viewModel = FunctionStudyViewModel(store)

        assertEquals(StudyManagementResult.Completed, viewModel.openNamedStudy(named.id))
        assertEquals("Saved", viewModel.state.value.displayName)
        assertEquals("sin(", viewModel.state.value.study!!.slot(FunctionSlotId.F1).draft)
        assertEquals(com.example.calcstudiopro.functions.domain.FunctionColor.NAVY, viewModel.state.value.study!!.slot(FunctionSlotId.F2).color)

        viewModel.updateDraft(FunctionSlotId.F1, "cos(")
        assertEquals("sin(", success(store.loadNamedStudy(named.id))!!.slot(FunctionSlotId.F1).draft)
        assertEquals("cos(", success(store.loadWorkingSession())!!.slot(FunctionSlotId.F1).draft)
    }

    @Test fun renameAndDeleteUseStableIdAndDeletionRequiresConfirmation() {
        val store = store("rename-delete")
        val original = FunctionStudy.newNamedStudy("Before", FunctionStudyId("stable-study-id"))
        success(store.createNamedStudy(original))
        val viewModel = FunctionStudyViewModel(store)
        assertEquals(StudyManagementResult.Completed, viewModel.openNamedStudy(original.id))

        assertEquals(StudyManagementResult.Completed, viewModel.renameCurrentStudy("After"))
        assertEquals(original.id, success(store.listNamedStudies()).single().id)
        assertEquals("After", success(store.loadNamedStudy(original.id))!!.name)
        assertEquals(StudyManagementResult.RequiresDeleteConfirmation, viewModel.deleteCurrentStudy())
        assertNotNull(success(store.loadNamedStudy(original.id)))
        assertEquals(StudyManagementResult.Completed, viewModel.deleteCurrentStudy(confirmDelete = true))
        assertEquals(StudyStoreError.NOT_FOUND, failure(store.loadNamedStudy(original.id)).error)
        assertNull(viewModel.state.value.study!!.name)
    }

    @Test fun unsavedChangesAreDistinctFromAutosaveAndRecoveryProtectsThemOnStudyChange() {
        val store = store("recovery-on-switch")
        val namedBase = FunctionStudy.newNamedStudy("A", FunctionStudyId("study-a")).withDraft(FunctionSlotId.F1, "x+1")
        val namedA = (namedBase.validateFunction(FunctionSlotId.F1, engine) as com.example.calcstudiopro.functions.domain.StudyValidationResult.Accepted)
            .study.withDraft(FunctionSlotId.F1, "x+")
        val namedB = FunctionStudy.newNamedStudy("B", FunctionStudyId("study-b"))
        success(store.createNamedStudy(namedA))
        success(store.createNamedStudy(namedB))
        val viewModel = FunctionStudyViewModel(store)
        successOpen(viewModel, namedA.id)
        viewModel.updateDraft(FunctionSlotId.F1, "sin(")
        assertTrue(viewModel.state.value.hasUnsavedChanges)

        assertEquals(StudyManagementResult.RequiresDiscardConfirmation, viewModel.openNamedStudy(namedB.id))
        assertEquals(StudyManagementResult.Completed, viewModel.openNamedStudy(namedB.id, confirmDiscard = true))
        val recovered = success(store.loadRecoverySession())!!
        assertEquals("sin(", recovered.slot(FunctionSlotId.F1).draft)
        assertEquals("x+1", recovered.slot(FunctionSlotId.F1).validatedExpression)
        assertEquals("B", viewModel.state.value.displayName)
    }

    @Test fun refusingRecoveryReplacementLeavesCurrentStudyAndExistingRecoveryUntouched() {
        val store = store("recovery-refusal")
        val first = FunctionStudy.newWorkingSession(FunctionStudyId("first"))
        val second = FunctionStudy.newRecoverySession(FunctionStudyId("existing-recovery"))
            .withDraft(FunctionSlotId.F3, "sqrt(")
        success(store.saveRecoverySession(second))
        success(store.saveWorkingSession(first))
        val viewModel = FunctionStudyViewModel(store)
        viewModel.updateDraft(FunctionSlotId.F1, "x+")
        assertEquals(StudyManagementResult.RequiresDiscardConfirmation, viewModel.createNewStudy())
        assertEquals(
            StudyManagementResult.RequiresRecoveryReplacementConfirmation,
            viewModel.createNewStudy(confirmDiscard = true)
        )
        assertEquals(first.id, viewModel.state.value.study!!.id)
        assertEquals("sqrt(", success(store.loadRecoverySession())!!.slot(FunctionSlotId.F3).draft)
        assertEquals(StudyManagementResult.Completed, viewModel.createNewStudy(confirmDiscard = true, replaceRecovery = true))
        assertEquals("x+", success(store.loadRecoverySession())!!.slot(FunctionSlotId.F1).draft)
    }

    @Test fun recoverySurvivesViewModelRestartAndCanBeRestoredWithoutRecompilingDrafts() {
        val store = store("recovery-restart")
        val viewModel = FunctionStudyViewModel(store)
        viewModel.updateDraft(FunctionSlotId.F4, "root(")
        assertEquals(StudyManagementResult.RequiresDiscardConfirmation, viewModel.createNewStudy())
        assertEquals(StudyManagementResult.Completed, viewModel.createNewStudy(confirmDiscard = true))

        val reopened = FunctionStudyViewModel(store)
        assertTrue(reopened.state.value.recoveryAvailable)
        assertEquals(StudyManagementResult.Completed, reopened.inspectRecovery())
        assertEquals("root(", reopened.state.value.recoveryPreview!!.slot(FunctionSlotId.F4).draft)
        assertEquals(StudyManagementResult.Completed, reopened.restoreRecovery())
        assertEquals("root(", reopened.state.value.study!!.slot(FunctionSlotId.F4).draft)
        assertNull(reopened.state.value.study!!.slot(FunctionSlotId.F4).validatedExpression)
    }

    @Test fun failedNamedStudyUpdateReportsConflictWithoutChangingTheWorkingCopy() {
        val store = store("revision-conflict")
        val named = FunctionStudy.newNamedStudy("Conflict", FunctionStudyId("conflict"))
        success(store.createNamedStudy(named))
        val viewModel = FunctionStudyViewModel(store)
        successOpen(viewModel, named.id)
        viewModel.updateDraft(FunctionSlotId.F2, "x+1")
        val external = success(store.loadNamedStudy(named.id))!!.asNamedStudy("Conflict").withDraft(FunctionSlotId.F3, "x+3")
        success(store.updateNamedStudy(external, named.revision()))

        assertTrue(viewModel.saveCurrent() is StudyManagementResult.Failed)
        assertTrue(viewModel.state.value.operationError!!.contains("Conflit de révision"))
        assertEquals("x+1", viewModel.state.value.study!!.slot(FunctionSlotId.F2).draft)
        assertEquals("x+3", success(store.loadNamedStudy(named.id))!!.slot(FunctionSlotId.F3).draft)
    }

    @Test fun storageFailureIsReportedAndLastNamedDataRemainsReadable() {
        val directory = temporaryFolder.newFolder("write-failure").toPath()
        val normalStore = FunctionStudyStore(directory, engine)
        val named = FunctionStudy.newNamedStudy("Stored", FunctionStudyId("stored"))
        success(normalStore.createNamedStudy(named))
        val brokenStore = FunctionStudyStore(directory, engine, com.example.calcstudiopro.functions.persistence.AtomicFileWriter { _, _ -> throw IOException("blocked") })
        val viewModel = FunctionStudyViewModel(brokenStore)
        viewModel.updateDraft(FunctionSlotId.F1, "x+1")
        assertNotNull(viewModel.state.value.saveError)
        assertEquals("", success(normalStore.loadNamedStudy(named.id))!!.slot(FunctionSlotId.F1).draft)
    }

    @Test fun unsavedDraftInPlainSessionRemainsMarkedAfterRestartDespiteAutosave() {
        val store = store("dirty-session-restart")
        val original = FunctionStudyViewModel(store)
        original.updateDraft(FunctionSlotId.F5, "sin(")
        assertTrue(original.state.value.hasUnsavedChanges)
        val reopened = FunctionStudyViewModel(store)
        assertEquals("sin(", reopened.state.value.study!!.slot(FunctionSlotId.F5).draft)
        assertTrue(reopened.state.value.hasUnsavedChanges)
    }

    private fun <T> success(result: StudyStoreResult<T>): T = when (result) {
        is StudyStoreResult.Success -> result.value
        is StudyStoreResult.Failure -> error("Unexpected store failure: ${result.error}")
    }

    private fun successOpen(viewModel: FunctionStudyViewModel, id: FunctionStudyId) {
        assertEquals(StudyManagementResult.Completed, viewModel.openNamedStudy(id))
    }

    private fun failure(result: StudyStoreResult<FunctionStudy>) = result as StudyStoreResult.Failure
}
