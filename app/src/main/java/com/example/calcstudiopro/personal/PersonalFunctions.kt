package com.example.calcstudiopro.personal

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

internal data class PersonalFunction(
    val id: String,
    val name: String,
    val parameters: List<String>,
    val description: String,
    val definition: String
) {
    val signature: String get() = "$name(${parameters.joinToString(", ")})"
    fun duplicate() = copy(id = newFunctionId())
}

internal fun newFunctionId(): String = UUID.randomUUID().toString()

/** Read-only lookup boundary for the future expression engine. */
internal interface PersonalFunctionLookup {
    fun findByName(name: String): PersonalFunction?
}

internal class FunctionLibrary(val functions: List<PersonalFunction> = emptyList()) : PersonalFunctionLookup {
    override fun findByName(name: String) = functions.firstOrNull { it.name == name }

    fun search(query: String): List<PersonalFunction> = functions.asSequence()
        .filter { it.name.contains(query.trim(), ignoreCase = true) || it.description.contains(query.trim(), ignoreCase = true) }
        .sortedBy { it.name }.toList()

    fun save(function: PersonalFunction): FunctionLibrary {
        validateIdentity(function, allowLegacyReserved = function.name in (com.example.calcstudiopro.domain.ComplexFunctions.names + com.example.calcstudiopro.domain.ComplexRoots.names) &&
            functions.any { it.id == function.id && it.name == function.name })
        require(functions.none { it.name == function.name && it.id != function.id }) { "Ce nom existe déjà." }
        return FunctionLibrary(functions.filterNot { it.id == function.id } + function)
    }

    fun delete(id: String) = FunctionLibrary(functions.filterNot { it.id == id })
}

// Exact, case-sensitive identifiers. The definition is deliberately never parsed here.
internal val nativeFunctionNames = setOf(
    "sin", "cos", "tan", "asin", "acos", "atan", "ln", "log", "exp", "sqrt", "cbrt",
    "abs", "floor", "ceil", "sign", "pow", "root", "min", "max",
    "IF", "SUM", "PROD", "ITERATE", "ACC", "AND", "OR", "NOT", "TRUE", "FALSE", "APPROX"
) + com.example.calcstudiopro.domain.PersonalPrimitives.names + com.example.calcstudiopro.domain.ListPrimitives.reserved +
    com.example.calcstudiopro.domain.ComplexFunctions.names + com.example.calcstudiopro.domain.ComplexRoots.names
internal val logicReservedNames = setOf("TRUE", "FALSE", "AND", "OR", "NOT", "IF", "APPROX")
internal val algorithmReservedNames = setOf("SUM", "PROD", "ITERATE", "ACC") + com.example.calcstudiopro.domain.PersonalPrimitives.names
internal val personalReservedNames = logicReservedNames + algorithmReservedNames + com.example.calcstudiopro.domain.ListPrimitives.reserved
private val identifier = Regex("[A-Za-z_][A-Za-z0-9_]*")

internal fun validateIdentity(function: PersonalFunction, allowLegacyReserved: Boolean = false) {
    require(function.id.isNotBlank()) { "Identifiant manquant." }
    require(identifier.matches(function.name)) { "Nom invalide. Utilisez des lettres, chiffres et underscores, sans chiffre initial." }
    require(function.name !in nativeFunctionNames || allowLegacyReserved &&
        (function.name in personalReservedNames || function.name in com.example.calcstudiopro.domain.ComplexFunctions.names ||
            function.name in com.example.calcstudiopro.domain.ComplexRoots.names)) { "Ce nom est réservé à une fonction native." }
    require(function.parameters.all(identifier::matches)) { "Un paramètre est invalide." }
    require(function.parameters.distinct().size == function.parameters.size) { "Les paramètres doivent être uniques." }
    require(allowLegacyReserved || function.parameters.none { it in personalReservedNames }) { "Un paramètre utilise un mot réservé." }
}

internal data class ImportReport(val library: FunctionLibrary, val imported: Int, val ignored: Int, val rejected: Int)

/** Versioned interchange and storage share the same lossless representation. */
internal object PersonalFunctionJson {
    fun encode(library: FunctionLibrary): String {
        val entries = JSONArray()
        library.functions.forEach { f ->
            entries.put(JSONObject().put("id", f.id).put("name", f.name)
                .put("parameters", JSONArray(f.parameters)).put("description", f.description).put("definition", f.definition))
        }
        return JSONObject().put("format", "CalcStudioPro.personalFunctions").put("version", 1)
            .put("functions", entries).toString(2)
    }

    private fun root(text: String): JSONArray {
        val reader = JSONTokener(text)
        val obj = reader.nextValue() as? JSONObject ?: throw IllegalArgumentException("Objet JSON attendu.")
        require(reader.nextClean() == '\u0000') { "Données supplémentaires après le document JSON." }
        require(obj.opt("format") == "CalcStudioPro.personalFunctions" && obj.opt("version") == 1) {
            "Format ou version de fichier non pris en charge."
        }
        return obj.optJSONArray("functions") ?: throw IllegalArgumentException("Liste de fonctions absente.")
    }

    private fun entry(array: JSONArray, index: Int, allowLegacyReserved: Boolean = false): PersonalFunction {
        val obj = array.optJSONObject(index) ?: throw IllegalArgumentException("Fonction invalide.")
        fun string(key: String) = obj.opt(key) as? String ?: throw IllegalArgumentException("Champ $key invalide.")
        val params = obj.optJSONArray("parameters") ?: throw IllegalArgumentException("Paramètres invalides.")
        val f = PersonalFunction(string("id"), string("name"), (0 until params.length()).map {
            params.opt(it) as? String ?: throw IllegalArgumentException("Paramètre invalide.")
        }, string("description"), string("definition"))
        validateIdentity(f, allowLegacyReserved)
        return f
    }

    fun decodeStored(text: String): FunctionLibrary {
        val entries = root(text)
        val ids = mutableSetOf<String>()
        val names = mutableSetOf<String>()
        val functions = ArrayList<PersonalFunction>()
        repeat(entries.length()) {
            val f = entry(entries, it, allowLegacyReserved = true)
            require(ids.add(f.id)) { "Identifiant de fonction en double." }
            require(names.add(f.name)) { "Nom de fonction en double." }
            functions.add(f)
        }
        return FunctionLibrary(functions)
    }

    fun importInto(text: String, existing: FunctionLibrary): ImportReport {
        val entries = root(text) // Validate the envelope before touching the library.
        val functions = existing.functions.toMutableList()
        val names = functions.mapTo(mutableSetOf()) { it.name }
        val ids = functions.mapTo(mutableSetOf()) { it.id }
        var imported = 0
        var ignored = 0
        var rejected = 0
        repeat(entries.length()) { index ->
            val f = try { entry(entries, index) } catch (_: Exception) { rejected++; return@repeat }
            if (!names.add(f.name)) {
                ignored++
            } else {
                var independent = f
                while (!ids.add(independent.id)) independent = independent.duplicate()
                functions.add(independent)
                imported++
            }
        }
        return ImportReport(FunctionLibrary(functions), imported, ignored, rejected)
    }
}

/** Writes a complete temporary file before atomically replacing the previous snapshot. */
internal class PersonalFunctionStore(private val file: File) {
    fun load(): FunctionLibrary = if (!file.exists()) FunctionLibrary() else
        PersonalFunctionJson.decodeStored(file.readText(Charsets.UTF_8))

    fun save(library: FunctionLibrary) {
        val directory = file.parentFile ?: error("Dossier de stockage absent.")
        check(directory.isDirectory || directory.mkdirs()) { "Dossier de stockage inaccessible." }
        val temporary = File.createTempFile("personal-functions-", ".tmp", directory)
        try {
            temporary.outputStream().use { stream ->
                stream.write(PersonalFunctionJson.encode(library).toByteArray(Charsets.UTF_8))
                stream.fd.sync()
            }
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}
