package com.example.calcstudiopro.complex

import com.example.calcstudiopro.domain.*
import com.example.calcstudiopro.personal.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class ComplexSceneTest {
    private fun z(x: Double, y: Double = 0.0) = ComplexNumber(x,y)
    @Test fun isotropicViewportAndAnchoredZoom() {
        val view = ComplexViewport(2.0,-3.0,0.1)
        val center = view.screen(z(2.0,-3.0), 800.0, 400.0)
        val x = view.screen(z(3.0,-3.0), 800.0, 400.0)
        val y = view.screen(z(2.0,-2.0), 800.0, 400.0)
        assertEquals(x.first-center.first, center.second-y.second, 1e-10)
        val anchor = view.world(120.0,230.0,800.0,400.0)
        val zoom = view.zoom(3.0,120.0,230.0,800.0,400.0).world(120.0,230.0,800.0,400.0)
        assertEquals(anchor.re, zoom.re, 1e-10); assertEquals(anchor.im, zoom.im, 1e-10)
        val s = SceneOperations.values("trajet", listOf(z(-4.0,2.0),z(8.0,-2.0),z(-4.0,2.0)), SceneSource(), SeriesStyle.LINE)
        val fit = ComplexViewport.fit(listOf(s), 400.0,800.0)
        s.points.forEach { val (px,py) = fit.screen(it.value!!,400.0,800.0); assertTrue(px in 0.0..400.0 && py in 0.0..800.0) }
        val scene = ComplexScene(listOf(s), fit)
        val (px,py) = fit.screen(s.points.first().value!!,400.0,800.0)
        assertEquals(2, scene.hits(px,py,400.0,800.0,1.0).size)
        assertNotEquals(s.points.first().id, s.points.last().id)
    }
    @Test fun transformationsAndLimits() {
        val s = SceneOperations.values("A", listOf(z(1.0,2.0)), SceneSource())
        val translated = SceneOperations.transform(s,"Translation",z(3.0,-1.0))
        assertEquals(z(4.0,1.0), translated.points.single().value)
        assertEquals(z(1.0,2.0), s.points.single().value)
        assertEquals(z(1.0,-2.0), SceneOperations.transform(s,"Conjugaison",z(0.0)).points.single().value)
        assertEquals(z(-2.0,1.0), SceneOperations.transform(s,"Multiplication",z(0.0,1.0)).points.single().value)
        var scene = ComplexScene()
        repeat(16) { scene = scene.add(SceneOperations.values("x", listOf(z(1.0)), SceneSource())) }
        assertTrue(runCatching { scene.add(s) }.isFailure)
        val large = SceneOperations.values("large", List(10_001) { z(0.0) }, SceneSource())
        assertTrue(runCatching { ComplexScene().add(large) }.isFailure)
    }
    @Test fun sampledGapsAndSnapshot() {
        val f = PersonalFunction("f","F",listOf("t"),"","1/t")
        val context = PersonalFunctionEvaluationContext(FunctionLibrary(listOf(f)), emptyMap(), AngleUnit.DEGREES)
        val series = SceneOperations.sample(f,context,-1.0,1.0,3,CalculationControl())
        assertEquals(z(-1.0),series.points[0].value)
        assertNull(series.points[1].value); assertNotNull(series.points[1].error)
        assertEquals(z(1.0),series.points[2].value)
        val changed = f.copy(definition="2*t")
        val fresh = SceneOperations.sample(changed,context.copy(functions=FunctionLibrary(listOf(changed))),-1.0,1.0,3,CalculationControl())
        assertEquals(z(-2.0),fresh.points.first().value)
        assertEquals(z(-1.0),series.points.first().value)
    }
    @Test fun persistedScenesKeepBitsAndIdentity() {
        val s = SceneOperations.values("Z",listOf(z(-0.0,-0.0),z(3.0,4.0)),SceneSource())
        val scene = ComplexScene(listOf(s),ComplexViewport(2.0,3.0,0.2))
        val archive = SceneArchive(scene,mapOf("essai" to scene))
        val dir = Files.createTempDirectory("csp-scene-test")
        val path = dir.resolve("scene.json")
        try {
            val store = ComplexSceneStore(path)
            store.save(archive)
            val loaded = store.load()
            assertEquals(archive,loaded)
            assertEquals((-0.0).toRawBits(),loaded.session.series.single().points.first().value!!.im.toRawBits())
            assertTrue(runCatching { store.save(archive.copy(named=mapOf("" to scene))) }.isFailure)
            assertEquals(archive,store.load())
        } finally { Files.deleteIfExists(path); Files.deleteIfExists(dir) }
    }
    @Test fun fitUsesSixtyPercentAndHandlesDegenerateScenes() {
        val line = SceneOperations.values("ligne", listOf(z(-5.0), z(5.0)), SceneSource())
        val view = ComplexViewport.fit(listOf(line), 840.0, 440.0)
        assertEquals(0.6, (10.0 / view.unitsPerPixel) / 800.0, 1e-12)
        assertEquals(0.0, view.re, 1e-12)
        val same = SceneOperations.values("identiques", listOf(z(3.0, 4.0), z(3.0, 4.0)), SceneSource())
        val centered = ComplexViewport.fit(listOf(same), 840.0, 440.0)
        assertEquals(3.0, centered.re, 0.0); assertEquals(4.0, centered.im, 0.0)
        assertTrue(centered.unitsPerPixel.isFinite() && centered.unitsPerPixel > 0)
        assertEquals(ComplexViewport(), ComplexViewport.fit(emptyList(), 840.0, 440.0))
        assertEquals(ComplexViewport(), ComplexViewport.fit(listOf(line.copy(visible = false)), 840.0, 440.0))
    }
    @Test fun provenanceAndLegacySceneRoundTrip() {
        val f = PersonalFunction("f", "F", listOf("t"), "", "t^2")
        val context = PersonalFunctionEvaluationContext(FunctionLibrary(listOf(f)), emptyMap(), AngleUnit.DEGREES)
        val sampled = SceneOperations.sample(f, context, 0.0, 2.0, 3, CalculationControl())
        val archive = SceneArchive(ComplexScene(listOf(sampled)))
        val encoded = ComplexSceneCodec.encode(archive)
        val restored = ComplexSceneCodec.decode(encoded).session.series.single()
        assertEquals("t^2", restored.source.definition)
        assertTrue(restored.source.provenance().contains("3 échantillons"))
        assertEquals("t^2", sampled.source.definition)
        val legacy = org.json.JSONObject(encoded)
        legacy.getJSONObject("session").getJSONArray("series").getJSONObject(0).getJSONObject("source").remove("definition")
        val old = ComplexSceneCodec.decode(legacy.toString()).session.series.single()
        assertNull(old.source.definition)
        assertEquals(sampled.points, old.points)
        assertEquals(sampled.source.provenance(), old.source.provenance())
        val transformed = SceneOperations.transform(sampled, "Conjugaison", z(0.0))
        assertTrue(transformed.source.provenance().contains(sampled.label))
    }
}
