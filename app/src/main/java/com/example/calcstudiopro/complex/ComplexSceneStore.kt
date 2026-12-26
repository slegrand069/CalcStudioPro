package com.example.calcstudiopro.complex

import com.example.calcstudiopro.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal data class SceneArchive(val session: ComplexScene = ComplexScene(),
    val named: Map<String, ComplexScene> = emptyMap())

internal object ComplexSceneCodec {
    private fun bits(x: Double) = x.toRawBits().toString()
    private fun number(o: JSONObject, key: String) = Double.fromBits(o.getString(key).toLong()).also { require(it.isFinite()) }
    private fun scene(s: ComplexScene): JSONObject {
        val series = JSONArray()
        s.series.forEach { item ->
            val points = JSONArray()
            item.points.forEach { p ->
                val o = JSONObject().put("id", p.id)
                p.value?.let { o.put("re", bits(it.re)).put("im", bits(it.im)) }
                p.error?.let { o.put("error", it) }
                p.diagnostic?.let { o.put("diagnostic", it) }
                points.put(o)
            }
            val src = item.source
            series.put(JSONObject().put("id", item.id).put("label", item.label).put("style", item.style.name)
                .put("color", item.color).put("visible", item.visible).put("points", points)
                .put("source", JSONObject().put("kind", src.kind).put("label", src.label)
                    .put("functionId", src.functionId ?: JSONObject.NULL).put("functionName", src.functionName ?: JSONObject.NULL)
                    .put("from", bits(src.from)).put("to", bits(src.to)).put("count", src.count).put("angle", src.angle.name)
                    .put("memoryState", src.memoryState).put("definition", src.definition ?: JSONObject.NULL)))
        }
        return JSONObject().put("series", series).put("view", JSONObject().put("re", bits(s.view.re))
            .put("im", bits(s.view.im)).put("scale", bits(s.view.unitsPerPixel)))
    }
    private fun readScene(o: JSONObject): ComplexScene {
        val v = o.getJSONObject("view")
        val view = ComplexViewport(number(v, "re"), number(v, "im"), number(v, "scale"))
        var result = ComplexScene(view = view)
        val series = o.getJSONArray("series")
        require(series.length() <= 16)
        val ids = mutableSetOf<String>()
        for (i in 0 until series.length()) {
            val s = series.getJSONObject(i)
            val id = s.getString("id").also { require(ids.add(it)) }
            val p = s.getJSONArray("points")
            require(p.length() <= 10_000 - result.series.sumOf { it.points.size })
            val points = List(p.length()) { j ->
                val point = p.getJSONObject(j)
                ScenePoint(point.getString("id").also { require(ids.add(it)) },
                    if (point.has("re")) ComplexNumber(number(point, "re"), number(point, "im")) else null,
                    point.optString("error").takeIf { it.isNotEmpty() },
                    point.optString("diagnostic").takeIf { it.isNotEmpty() })
            }
            val src = s.getJSONObject("source")
            fun optional(key: String) = if (src.isNull(key)) null else src.getString(key)
            result = result.add(ComplexSeries(id, s.getString("label"), points, SeriesStyle.valueOf(s.getString("style")),
                s.getInt("color").also { require(it in 0..5) }, s.getBoolean("visible"),
                SceneSource(src.getString("kind"), src.getString("label"), optional("functionId"), optional("functionName"),
                    number(src, "from"), number(src, "to"), src.getInt("count").also { require(it in 0..10_000) },
                    AngleUnit.valueOf(src.getString("angle")), src.optString("memoryState"), optional("definition"))))
        }
        return result
    }
    fun encode(archive: SceneArchive): String {
        require(archive.named.size <= 50)
        val named = JSONObject()
        archive.named.forEach { (name, value) -> require(name.isNotBlank() && name.length <= 100); named.put(name, scene(value)) }
        return JSONObject().put("version", 1).put("session", scene(archive.session)).put("named", named).toString()
    }
    fun decode(text: String): SceneArchive {
        require(text.length <= 64_000_000)
        val root = JSONObject(text)
        require(root.getInt("version") == 1) { "Version de scène inconnue" }
        val named = root.getJSONObject("named")
        require(named.length() <= 50)
        return SceneArchive(readScene(root.getJSONObject("session")), named.keys().asSequence().associateWith {
            require(it.isNotBlank() && it.length <= 100)
            readScene(named.getJSONObject(it))
        })
    }
}

internal class ComplexSceneStore(private val path: Path) {
    fun load(): SceneArchive = if (!Files.exists(path)) SceneArchive() else {
        require(Files.size(path) <= 64_000_000) { "Scènes trop volumineuses" }
        ComplexSceneCodec.decode(String(Files.readAllBytes(path), Charsets.UTF_8))
    }
    fun save(archive: SceneArchive) {
        Files.createDirectories(path.parent)
        val bytes = ComplexSceneCodec.encode(archive).toByteArray(Charsets.UTF_8)
        require(bytes.size <= 64_000_000) { "Scènes trop volumineuses" }
        val temp = Files.createTempFile(path.parent, "complex-scenes-", ".tmp")
        try {
            Files.newOutputStream(temp).use { it.write(bytes) }
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally { Files.deleteIfExists(temp) }
    }
}
