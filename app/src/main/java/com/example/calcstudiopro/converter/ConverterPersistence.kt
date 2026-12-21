package com.example.calcstudiopro.converter

import android.content.Context
import org.json.JSONObject

interface ConverterStore {
    fun load(): ConverterState
    fun save(state: ConverterState)
}

/** Stores editable strings verbatim, including empty and intermediate inputs. */
object ConverterStateCodec {
    fun encode(state: ConverterState): String = JSONObject().apply {
        put("version", 1)
        put("category", state.category.id)
        put("sourceUnit", state.sourceUnitId)
        put("targetUnit", state.targetUnitId)
        put("sourceText", state.sourceText)
        put("targetText", state.targetText)
        put("active", state.activeField.name)
    }.toString()

    fun decode(raw: String?): ConverterState {
        if (raw == null) return ConverterState()
        return runCatching {
            val json = JSONObject(raw)
            require(json.opt("version") == 1)
            fun string(key: String) = json.opt(key) as? String ?: error("Champ absent")
            val category = UnitCategory.entries.first { it.id == string("category") }
            val source = UnitCatalog.get(string("sourceUnit")) ?: error("Unité inconnue")
            val target = UnitCatalog.get(string("targetUnit")) ?: error("Unité inconnue")
            require(source.category == category && target.category == category)
            val active = ActiveConverterField.valueOf(string("active"))
            val sourceText = string("sourceText")
            val targetText = string("targetText")
            val inputText = if (active == ActiveConverterField.SOURCE) sourceText else targetText
            val input = ConversionEngine.parse(inputText)
            val converted = if (input == null) null else runCatching {
                if (active == ActiveConverterField.SOURCE) ConversionEngine.convert(input, source, target)
                else ConversionEngine.convert(input, target, source)
            }
            val error = if (converted?.isFailure == true) {
                converted.exceptionOrNull()?.message ?: "Conversion impossible"
            } else if (input == null && inputText.isNotBlank() &&
                inputText.trim() !in setOf("-", "+", ".", ",", "-.", "+.")) "Saisie invalide" else null
            ConverterState(category, source.id, target.id, sourceText, targetText, active,
                error, converted?.getOrNull())
        }.getOrElse { ConverterState() }
    }
}

class PreferencesConverterStore(context: Context) : ConverterStore {
    private val preferences = context.applicationContext.getSharedPreferences("converter_state", Context.MODE_PRIVATE)
    override fun load(): ConverterState = ConverterStateCodec.decode(
        runCatching { preferences.getString("state", null) }.getOrNull()
    )
    override fun save(state: ConverterState) {
        // A force-stop may terminate the process before an asynchronous apply reaches disk.
        preferences.edit().putString("state", ConverterStateCodec.encode(state)).commit()
    }
}
