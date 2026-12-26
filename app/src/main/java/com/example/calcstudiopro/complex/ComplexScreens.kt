package com.example.calcstudiopro.complex

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.*
import com.example.calcstudiopro.domain.*
import com.example.calcstudiopro.personal.*
import kotlin.math.*

internal val LocalComplexTransfer = staticCompositionLocalOf<(List<ComplexNumber>, String) -> Unit> { { _, _ -> } }

internal fun parsePlanNumber(text: String, angle: AngleUnit, control: CalculationControl = CalculationControl()): ComplexNumber =
    CalculatorEngine().evaluatePersonalTyped(text,
        PersonalFunctionEvaluationContext(FunctionLibrary(), emptyMap(), angle, domain = NumericDomain.CPLX),
        control = control).scalar.complex()

@Composable
internal fun ComplexRoute(workspace: ComplexWorkspace, angle: AngleUnit, onMode: () -> Unit,
    onRecord: (String, PolynomialResult) -> Unit = { _, _ -> }) {
    var tab by remember { mutableStateOf("Plan") }
    var help by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Complexes", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = { help = !help }) { Text("Aide") }
            TextButton(onClick = onMode) { Text("MODE") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Plan", "Résolution").forEach { FilterChip(selected = tab == it, onClick = { tab = it }, label = { Text(it) }) }
        }
        if (help) Text(
            "Plan : Re et Im utilisent la même échelle. Pincez pour zoomer, glissez pour déplacer la vue. " +
                "Les points importés sont des instantanés. Une copie permet leur modification. " +
                "Résolution : NROOTS(z,n), UNITYROOTS(n), POLYROOTS(LIST(…)). " +
                "Les coefficients sont saisis par puissances décroissantes. Les multiplicités proches sont estimées. " +
                "Un petit résidu ne garantit pas la précision des positions. Les courbes échantillonnées ne garantissent pas la continuité.",
            Modifier.verticalScroll(rememberScrollState()).heightIn(max = 160.dp))
        workspace.error?.let { TextButton(onClick = workspace::dismissError) { Text(it + " · Fermer", color = MaterialTheme.colorScheme.error) } }
        if (!workspace.ready) { CircularProgressIndicator(); return@Column }
        if (tab == "Plan") PlanScreen(workspace, angle) else ResolutionScreen(workspace, angle, { tab = "Plan" }, onRecord)
    }
}

@Composable
private fun Field(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PlanScreen(ws: ComplexWorkspace, angle: AngleUnit) {
    val scene = ws.scene
    var selection by remember { mutableStateOf<String?>(null) }
    var candidates by remember { mutableStateOf<List<Pair<ComplexSeries, ScenePoint>>>(emptyList()) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var selectedSeries by remember { mutableStateOf<String?>(null) }
    var re by remember { mutableStateOf("1") }
    var im by remember { mutableStateOf("0") }
    var label by remember { mutableStateOf("Point") }
    var polar by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf("200") }
    var from by remember { mutableStateOf("0") }
    var to by remember { mutableStateOf("1") }
    var message by remember { mutableStateOf<String?>(null) }
    var op by remember { mutableStateOf("Translation") }
    var sceneName by remember { mutableStateOf("") }
    var canvasSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val runner = rememberCalculationRunner()
    val chosen = scene.series.firstOrNull { it.id == selectedSeries }
    val point = chosen?.points?.firstOrNull { it.id == selection }
    fun open(kind: String) {
        message = null
        when (kind) {
            "new" -> { re = "1"; im = "0"; label = "Point"; polar = false }
            "edit" -> { re = point?.value?.re?.toString() ?: "0"; im = point?.value?.im?.toString() ?: "0"; label = chosen?.label ?: ""; polar = false }
            "transform" -> { re = "0"; im = "0"; op = "Translation" }
            "pointop" -> { re = "1"; im = "0"; op = "+" }
            "function" -> { label = ""; from = "0"; to = "1"; count = "200" }
            "scenes" -> sceneName = ""
        }
        dialog = kind
    }
    fun manualCopy() {
        val z = point?.value ?: return
        ws.add(SceneOperations.values("${chosen?.label} · copie", listOf(z), SceneSource()))
        selection = null
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ComplexPlanCanvas(scene, selection,
            onView = { ws.update(ws.scene.copy(view = it)) },
            onSelect = { hits ->
                candidates = hits
                if (hits.isNotEmpty()) {
                    val next = (hits.indexOfFirst { it.second.id == selection } + 1) % hits.size
                    selectedSeries = hits[next].first.id; selection = hits[next].second.id
                } else selection = null
            }, onMove = { sid, pid, z ->
                val s = ws.scene.series.firstOrNull { it.id == sid }
                if (s != null && s.source.kind == "manuel")
                    ws.update(ws.scene.update(s.copy(points = s.points.map { if (it.id == pid) it.copy(value = z) else it })))
            }, onSize = { canvasSize = it })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { ws.update(ws.scene.copy(view = ComplexViewport())) }) { Text("Origine") }
            OutlinedButton(onClick = {
                // Preserve isotropic scale using the measured canvas aspect ratio.
                open("fit")
            }) { Text("Cadrer") }
            OutlinedButton(onClick = { open("scenes") }) { Text("Scènes") }
        }
        if (dialog == "fit") LaunchedEffect(dialog) {
            ws.update(ws.scene.copy(view = ComplexViewport.fit(ws.scene.series, canvasSize.width.toDouble(), canvasSize.height.toDouble())))
            dialog = null
        }
        if (point?.value != null && chosen != null) {
            val z = point.value
            Text("${chosen.label} · ${chosen.points.indexOf(point) + 1} · ${chosen.source.label}")
            Text("${complexDisplay(z)} · |z| = ${z.magnitude()} · arg = " +
                if (z.isZero) "indéfini" else "${angle.fromRadians(z.argument())}")
            if (!z.isZero) Text("Forme exponentielle · ${z.magnitude()} · exp(ⅈθ), θ = ${z.argument()} rad")
            point.diagnostic?.let { Text(it) }
            if (candidates.size > 1) TextButton(onClick = {
                val next = (candidates.indexOfFirst { it.second.id == selection } + 1) % candidates.size
                selectedSeries = candidates[next].first.id; selection = candidates[next].second.id
            }) { Text("Point coïncident suivant") }
            Row {
                if (chosen.source.kind == "manuel") TextButton(onClick = { open("edit") }) { Text("Modifier") }
                else TextButton(onClick = ::manualCopy) { Text("Copie manuelle") }
                TextButton(onClick = { open("pointop") }) { Text("Opération") }
            }
        }
        Row {
            Button(onClick = { open("new") }) { Text("+ Point") }
            TextButton(onClick = { open("function") }) { Text("Courbe FUNC") }
        }
        Text("Séries · ${scene.series.size}/16")
        scene.series.forEach { s ->
            Row(Modifier.fillMaxWidth().clickable { selectedSeries = s.id; selection = null },
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(s.visible, { ws.update(ws.scene.update(s.copy(visible = it))) })
                Text(s.label + " · ${s.points.size}", Modifier.weight(1f), color = planColors[s.color])
                TextButton(onClick = { selectedSeries = s.id; open("series") }) { Text("Options") }
            }
        }
        if (chosen != null) {
            TextButton(onClick = { open("transform") }) { Text("Transformer ${chosen.label}") }
            if (chosen.source.kind == "fonction") TextButton(onClick = { ws.refresh(chosen, runner) }) { Text("Actualiser la courbe") }
        }
        Text("Les courbes sont échantillonnées. La continuité entre les points n’est pas garantie.")
    }
    fun submit(block: () -> Unit) {
        runCatching(block).onFailure { message = it.message ?: "Erreur" }
    }
    if (dialog != null && dialog != "fit") {
        AlertDialog(onDismissRequest = { dialog = null }, title = {
            Text(when (dialog) { "new" -> "Nouveau point"; "edit" -> "Modifier le point"; "function" -> "Courbe paramétrique"
                "transform" -> "Transformer la série"; "pointop" -> "Opération sur le point"; "series" -> "Options de série"; else -> "Scènes" })
        }, text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (dialog) {
                    "new", "edit" -> {
                        Field("Libellé", label) { label = it }
                        TextButton(onClick = { polar = !polar }) { Text(if (polar) "Polaire · changer" else "Cartésien · changer") }
                        Field(if (polar) "Module" else "Re", re) { re = it }
                        Field(if (polar) "Angle ${angle.name}" else "Im", im) { im = it }
                    }
                    "function" -> {
                        Field("Nom FUNC à un paramètre", label) { label = it }
                        Field("Début", from) { from = it }; Field("Fin", to) { to = it }; Field("Points", count) { count = it }
                    }
                    "transform" -> {
                        listOf("Translation", "Multiplication", "Conjugaison").forEach {
                            FilterChip(selected = op == it, onClick = { op = it }, label = { Text(it) })
                        }
                        if (op != "Conjugaison") { Field("Re du paramètre", re) { re = it }; Field("Im du paramètre", im) { im = it } }
                        Text("Translation de z par a, multiplication a·z autour de 0, ou conjugaison.")
                    }
                    "pointop" -> {
                        listOf("+", "-", "*", "/").forEach { symbol ->
                            FilterChip(selected = op == symbol, onClick = { op = symbol }, label = { Text(symbol) })
                        }
                        Field("Re du second opérande", re) { re = it }
                        Field("Im du second opérande", im) { im = it }
                    }
                    "series" -> chosen?.let { s ->
                        val gaps = s.points.mapIndexedNotNull { i, p -> p.error?.let { "${i + 1} · $it" } }
                        if (gaps.isNotEmpty()) {
                            Text("Échantillons en erreur · ${gaps.size}")
                            gaps.take(20).forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (gaps.size > 20) Text("Les 20 premiers diagnostics sont affichés.")
                            TextButton(onClick = {
                                val valid = s.points.mapNotNull { it.value }
                                if (valid.isNotEmpty()) {
                                    ws.add(SceneOperations.values("${s.label} · valeurs valides", valid,
                                        SceneSource("export", "${gaps.size} omissions, coupures non conservées")))
                                    dialog = null
                                }
                            }) { Text("Exporter les valeurs valides · ${gaps.size} omissions, sans coupures") }
                        }
                        Field("Libellé", s.label) { ws.update(ws.scene.update(s.copy(label = it))) }
                        SeriesStyle.entries.forEach { style -> FilterChip(selected = s.style == style,
                            onClick = { ws.update(ws.scene.update(s.copy(style = style))) }, label = { Text(style.name) }) }
                        Row { planColors.forEachIndexed { index, color ->
                            Box(Modifier.padding(3.dp).size(28.dp).background(color).clickable {
                                ws.update(ws.scene.update(s.copy(color = index)))
                            })
                        } }
                        TextButton(onClick = {
                            ws.update(ws.scene.copy(series = ws.scene.series.filterNot { it.id == s.id }))
                            selectedSeries = null; selection = null; dialog = null
                        }) { Text("Supprimer la série") }
                    }
                    "scenes" -> {
                        Field("Nom de scène", sceneName) { sceneName = it }
                        TextButton(onClick = { submit {
                            require(sceneName.isNotBlank())
                            ws.change(ws.archive.copy(named = ws.archive.named + (sceneName.trim() to ws.scene))); dialog = null
                        } }) { Text("Enregistrer sous ce nom") }
                        ws.archive.named.forEach { (name, saved) ->
                            Row {
                                TextButton(onClick = { ws.update(saved); selection = null; selectedSeries = null; dialog = null }) { Text("Ouvrir $name") }
                                TextButton(onClick = { ws.change(ws.archive.copy(named = ws.archive.named - name)) }) { Text("Suppr.") }
                            }
                        }
                        TextButton(onClick = { ws.update(ComplexScene()); selection = null; selectedSeries = null; dialog = null }) { Text("Nouvelle session vide") }
                    }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }, confirmButton = {
            TextButton(onClick = { submit {
                fun coordinate(): ComplexNumber {
                    val a = parsePlanNumber(re, angle).also { require(it.isReal) }.re
                    val b = parsePlanNumber(im, angle).also { require(it.isReal) }.re
                    return if (polar) {
                        require(a >= 0); val t = angle.toRadians(b); ComplexNumber(a * cos(t), a * sin(t))
                    } else ComplexNumber(a, b)
                }
                when (dialog) {
                    "new" -> ws.add(SceneOperations.values(label, listOf(coordinate()), SceneSource()))
                    "edit" -> if (chosen != null && point != null) ws.update(ws.scene.update(chosen.copy(label = label,
                        points = chosen.points.map { if (it.id == point.id) it.copy(value = coordinate()) else it })))
                    "transform" -> if (chosen != null) ws.add(SceneOperations.transform(chosen, op, ComplexNumber(
                        parsePlanNumber(re, angle).also { require(it.isReal) }.re, parsePlanNumber(im, angle).also { require(it.isReal) }.re)))
                    "pointop" -> if (point?.value != null) {
                        val b = ComplexNumber(parsePlanNumber(re, angle).also { require(it.isReal) }.re,
                            parsePlanNumber(im, angle).also { require(it.isReal) }.re)
                        val value = point.value.operation(b, op)
                        ws.add(SceneOperations.values("Point · $op", listOf(value), SceneSource("opération", op)))
                    }
                    "function" -> ws.sample(label.trim(), parsePlanNumber(from, angle).also { require(it.isReal) }.re,
                        parsePlanNumber(to, angle).also { require(it.isReal) }.re, count.toInt(), angle, runner)
                }
                dialog = null
            } }) { Text("Valider") }
        }, dismissButton = { TextButton(onClick = { dialog = null }) { Text("Fermer") } })
    }
    CalculationProgressDialog(runner)
}
