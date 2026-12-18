package com.example.calcstudiopro.personal

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PersonalFunctionsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun function(name: String = "TTC", parameters: List<String> = listOf("HT", "TVA"),
        definition: String = "HT*(1+TVA/100)") =
        PersonalFunction(newFunctionId(), name, parameters, "Montant toutes taxes comprises", definition)

    private fun invalid(block: () -> Unit) {
        try {
            block()
            fail("Une erreur était attendue")
        } catch (_: IllegalArgumentException) {
            // Expected identity or format error.
        }
    }

    @Test fun zeroAndMultipleParametersKeepTheirOrder() {
        val golden = function("GOLDEN", emptyList(), "1.618")
        val ttc = function()
        val library = FunctionLibrary().save(golden).save(ttc)
        assertEquals("GOLDEN()", library.findByName("GOLDEN")!!.signature)
        assertEquals(listOf("HT", "TVA"), library.findByName("TTC")!!.parameters)
    }

    @Test fun identityIsCaseSensitiveAndReservedNamesAreRejected() {
        val library = FunctionLibrary().save(function()).save(function("ttc"))
        invalid { library.save(function("TTC")) }
        invalid { library.save(function("BAD NAME")) }
        invalid { library.save(function("sin")) }
        invalid { library.save(function(parameters = listOf("X", "X"))) }
        assertEquals(listOf("X", "x"), FunctionLibrary().save(function(parameters = listOf("X", "x"))).functions.single().parameters)
        assertNotNull(library.findByName("TTC"))
        assertNull(library.findByName("Ttc"))
    }

    @Test fun definitionsAreFreeTextAndRoundTripExactly() {
        val text = "  HT * (\n // commentaire\n\t TVA +  \r\n"
        val original = function(definition = text)
        val store = PersonalFunctionStore(folder.newFolder().resolve("library.json"))
        store.save(FunctionLibrary().save(original))
        assertEquals(original, store.load().functions.single())
        val exported = PersonalFunctionJson.encode(store.load())
        assertEquals(original, PersonalFunctionJson.importInto(exported, FunctionLibrary()).library.functions.single())
    }

    @Test fun renameDuplicateAndDeletePreserveIdentityAndIndependence() {
        val original = function()
        val renamed = original.copy(name = "TTC2", definition = "incomplet(")
        val copy = renamed.duplicate().copy(name = "COPIE")
        val library = FunctionLibrary().save(original).save(renamed).save(copy)
        assertEquals(original.id, library.findByName("TTC2")!!.id)
        assertNotEquals(renamed.id, copy.id)
        assertNull(library.findByName("TTC"))
        assertEquals(listOf(copy), library.delete(renamed.id).functions)
        assertEquals("HT*(1+TVA/100)", original.definition)
    }

    @Test fun searchMatchesNameAndDescriptionAndSorts() {
        val library = FunctionLibrary().save(function("ZED").copy(description = "Distance"))
            .save(function("ALPHA").copy(description = "Distance"))
            .save(function("BETA").copy(description = "Autre"))
        assertEquals(listOf("ALPHA", "ZED"), library.search("distance").map { it.name })
        assertEquals(listOf("BETA"), library.search("bet").map { it.name })
        assertTrue(library.search("absent").isEmpty())
    }

    @Test fun importKeepsExistingAndReportsConflictsAndInvalidEntries() {
        val original = function()
        val incoming = FunctionLibrary().save(function().copy(definition = "autre"))
            .save(function("GOLDEN", emptyList(), "("))
        val json = org.json.JSONObject(PersonalFunctionJson.encode(incoming))
        json.getJSONArray("functions").put(org.json.JSONObject().put("name", "invalide"))
        val report = PersonalFunctionJson.importInto(json.toString(), FunctionLibrary().save(original))
        assertEquals(1, report.imported)
        assertEquals(1, report.ignored)
        assertEquals(1, report.rejected)
        assertEquals(original, report.library.findByName("TTC"))
    }

    @Test fun invalidFilesAndCorruptStorageNeverReplaceExistingData() {
        val file = folder.newFolder().resolve("library.json")
        val store = PersonalFunctionStore(file)
        val library = FunctionLibrary().save(function())
        store.save(library)
        val before = file.readText()
        for (bad in listOf("garbage", "{}", """{"format":"CalcStudioPro.personalFunctions","version":1,"functions":[]} trailing""",
            """{"format":"CalcStudioPro.personalFunctions","version":2,"functions":[]}""",
            """{"format":"CalcStudioPro.personalFunctions","version":1,"functions":{}}""")) {
            assertTrue(runCatching { PersonalFunctionJson.importInto(bad, library) }.isFailure)
            assertEquals(before, file.readText())
        }
        file.writeText("corrupt")
        assertTrue(runCatching { store.load() }.isFailure)
        assertEquals("corrupt", file.readText())
    }

    @Test fun importedIdCollisionDoesNotReplaceAnExistingFunction() {
        val original = function()
        val incoming = original.copy(name = "AUTRE")
        val report = PersonalFunctionJson.importInto(PersonalFunctionJson.encode(FunctionLibrary().save(incoming)),
            FunctionLibrary().save(original))
        assertEquals(original, report.library.findByName("TTC"))
        assertNotEquals(original.id, report.library.findByName("AUTRE")!!.id)
    }
}
