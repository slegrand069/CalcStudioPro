package com.example.calcstudiopro.complex

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import com.example.calcstudiopro.*
import com.example.calcstudiopro.domain.*
import com.example.calcstudiopro.personal.*
import kotlin.math.*

internal val LocalComplexTransfer = staticCompositionLocalOf<(List<ComplexNumber>, String) -> Unit> { { _, _ -> } }

internal fun preciseComplex(z: ComplexNumber): String {
    fun part(v: Double): String = if (v == 0.0) "0" else {
        val pattern = if (abs(v) >= 1e10 || abs(v) < 1e-8) "0.##############E0" else "0.##############"
        java.text.DecimalFormat(pattern, java.text.DecimalFormatSymbols.getInstance(java.util.Locale.US)).format(v)
    }
    if (z.im == 0.0) return part(z.re)
    val imaginary = (if (abs(z.im) == 1.0) "" else part(abs(z.im))) + "ⅈ"
    return if (z.re == 0.0) (if (z.im < 0) "−" else "") + imaginary
        else part(z.re) + (if (z.im < 0) "−" else "+") + imaginary
}

internal fun parsePlanNumber(text: String, angle: AngleUnit, control: CalculationControl = CalculationControl()): ComplexNumber =
    CalculatorEngine().evaluatePersonalTyped(text,
        PersonalFunctionEvaluationContext(FunctionLibrary(), emptyMap(), angle, domain = NumericDomain.CPLX),
        control = control).scalar.complex()

@Composable
internal fun ComplexRoute(workspace: ComplexWorkspace, angle: AngleUnit, onMode: () -> Unit,
    onRecord: (String, PolynomialResult) -> Unit = { _, _ -> }) {
    var tab by remember { mutableStateOf("Plan") }
    var help by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    BackHandler(enabled = expanded) { expanded = false }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)) {
        if (!expanded) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Complexes", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = { help = !help }) { Text("Aide") }
            TextButton(onClick = onMode) { Text("MODE") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Plan", "Résolution").forEach { FilterChip(selected = tab == it, onClick = { tab = it }, label = { Text(it) }) }
        }
        if (help) Text(
            "Un point porte une valeur complexe. Une série regroupe des points. Une scène conserve séries et vue. " +
                "Maximum 16 séries et 10000 points, séries masquées incluses. Plan : Re et Im utilisent la même échelle. " +
                "Pincez pour zoomer, glissez pour déplacer la vue. Les imports sont des instantanés avec provenance. " +
                "Une copie permet leur modification. Les courbes FUNC s’actualisent sur demande. " +
                "Résolution : NROOTS(z,n), UNITYROOTS(n), POLYROOTS(LIST(…)). " +
                "Les racines n-ièmes vérifient wⁿ=z. Les racines de l’unité vérifient wⁿ=1. " +
                "Les coefficients sont saisis par puissances décroissantes. Les multiplicités proches sont estimées. " +
                "Un petit résidu ne garantit pas la précision des positions. Les courbes échantillonnées ne garantissent pas la continuité.",
            Modifier.verticalScroll(rememberScrollState()).heightIn(max = 160.dp))
        workspace.error?.let { TextButton(onClick = workspace::dismissError) { Text(it + " · Fermer", color = MaterialTheme.colorScheme.error) } }
        }
        if (!workspace.ready) { CircularProgressIndicator(); return@Column }
        if (tab == "Plan") PlanScreen(workspace, angle, expanded) { expanded = !expanded }
        else ResolutionScreen(workspace, angle, { tab = "Plan" }, onRecord)
    }
}

@Composable
private fun Field(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PlanScreen(ws: ComplexWorkspace, angle: AngleUnit, expanded: Boolean, toggleExpanded: () -> Unit) {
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
    var changed by remember { mutableStateOf(emptySet<String>()) }
    var details by remember { mutableStateOf(false) }
    LaunchedEffect(ws.archive.session.series.map { it.source }.distinct()) {
        kotlinx.coroutines.delay(300)
        changed = ws.changedFunctions()
    }
    val runner = rememberCalculationRunner()
    val chosen = scene.series.firstOrNull { it.id == selectedSeries }
    val point = chosen?.points?.firstOrNull { it.id == selection }
    fun open(kind: String) {
        if (kind in setOf("new", "function", "transform", "pointop") &&
            !ws.canAdd(if (kind == "function") 2 else if (kind == "transform") chosen?.points?.size ?: 1 else 1)) return
        message = null
        when (kind) {
            "new" -> { re = "1"; im = "0"; label = "Point"; polar = false }
            "edit" -> { re = point?.value?.re?.toString() ?: "0"; im = point?.value?.im?.toString() ?: "0"; label = chosen?.label ?: ""; polar = false }
            "transform" -> { re = "0"; im = "0"; op = "Translation" }
            "pointop" -> { re = "0"; im = "0"; op = "Translation" }
            "function" -> { label = ""; from = "0"; to = "1"; count = "200" }
            "scenes" -> sceneName = ""
        }
        dialog = kind
    }
    fun manualCopy() {
        val z = point?.value ?: return
        if (!ws.canAdd(1)) return
        val copy = SceneOperations.values("${chosen?.label} · copie", listOf(z), SceneSource())
        if (ws.add(copy)) { selectedSeries = copy.id; selection = copy.points.first().id }
    }
    fun selectSeries(s: ComplexSeries) {
        selectedSeries = s.id
        selection = s.points.singleOrNull()?.id
        candidates = emptyList()
    }
    val scroll = rememberScrollState()
    Column(if (expanded) Modifier.fillMaxSize() else Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(if (expanded) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(320.dp)) {
        ComplexPlanCanvas(scene, selection, selectedSeries,
            onView = { ws.update(ws.scene.copy(view = it)) },
            onSelect = { hits ->
                candidates = hits
                if (hits.isNotEmpty()) {
                    val next = (hits.indexOfFirst { it.second.id == selection } + 1) % hits.size
                    selectedSeries = hits[next].first.id; selection = hits[next].second.id
                } else { selection = null; selectedSeries = null }
            }, onMove = { sid, pid, z ->
                val s = ws.scene.series.firstOrNull { it.id == sid }
                if (s != null && s.source.kind == "manuel")
                    ws.update(ws.scene.update(s.copy(points = s.points.map { if (it.id == pid) it.copy(value = z) else it })))
            }, modifier = Modifier.fillMaxSize(), onSize = { canvasSize = it })
        IconButton(onClick = toggleExpanded, modifier = Modifier.align(Alignment.TopEnd).padding(top = 18.dp)
            .background(MaterialTheme.colorScheme.surface, CircleShape).semantics {
                contentDescription = if (expanded) "Réduire le plan" else "Agrandir le plan"
            }) { Icon(if (expanded) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                if (expanded) "Réduire le plan" else "Agrandir le plan", tint = MaterialTheme.colorScheme.onSurface) }
      }
      if (expanded) {
        if (point?.value != null) TextButton(onClick = { details = true }) { Text("Détails · ${preciseComplex(point.value)}") }
      } else {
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
            Text("${chosen.label} · ${chosen.points.indexOf(point) + 1} · ${chosen.source.provenance()}")
            Text("${preciseComplex(z)} · |z| = ${runCatching { z.magnitude() }.getOrNull()} · arg = " +
                if (z.isZero) "indéfini" else "${angle.fromRadians(z.argument())}")
            if (!z.isZero) Text("Forme exponentielle · ${z.magnitude()} · exp(ⅈθ), θ = ${z.argument()} rad")
            point.diagnostic?.let { Text(it) }
            TextButton(onClick = { details = true }) { Text("Précision disponible") }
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
            Row(Modifier.fillMaxWidth().clickable { selectSeries(s) },
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(s.visible, { ws.update(ws.scene.update(s.copy(visible = it))) })
                Column(Modifier.weight(1f)) {
                    Text(s.label + " · ${s.points.size}", color = planColors[s.color])
                    Text(s.source.provenance(), style = MaterialTheme.typography.bodySmall, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                val errors = s.points.count { it.error != null }
                if (errors > 0) Text("⚠ $errors", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { selectSeries(s); open("series") }) { Text(if (s.id in changed) "↻ Options" else "Options") }
            }
        }
        if (chosen != null) {
            TextButton(onClick = { open("transform") }) { Text("Transformer ${chosen.label}") }
        }
        Text("Les courbes sont échantillonnées. La continuité entre les points n’est pas garantie.")
      }
    }
    if (details && point?.value != null) {
        val z = point.value
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        AlertDialog(onDismissRequest = { details = false }, title = { Text("Précision disponible") },
            text = { Text("Re = ${z.re}\nIm = ${z.im}\n${point.diagnostic.orEmpty()}") },
            confirmButton = { TextButton(onClick = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString("Re = ${z.re}\nIm = ${z.im}")); details = false
            }) { Text("Copier") } }, dismissButton = { TextButton(onClick = { details = false }) { Text("Fermer") } })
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
                        listOf("Translation", "Multiplication", "Conjugaison", "Division").forEach { item ->
                            FilterChip(selected = op == item, onClick = { op = item }, label = { Text(item) })
                        }
                        if (op != "Conjugaison") {
                            Field(if (op == "Translation") "Re du vecteur signé" else "Re du second opérande", re) { re = it }
                            Field(if (op == "Translation") "Im du vecteur signé" else "Im du second opérande", im) { im = it }
                        }
                        if (op == "Division") Text("Division par le second opérande non nul.")
                    }
                    "series" -> chosen?.let { s ->
                        Text("Provenance · ${s.source.provenance()}")
                        if (s.source.kind == "fonction") {
                            Text("Définition conservée · ${s.source.definition ?: "indisponible (ancienne scène)"}")
                            if (s.id in changed) Text("↻ Définition source modifiée")
                            TextButton(onClick = { ws.refresh(s, runner); dialog = null }) { Text("Actualiser la courbe") }
                        }
                        val gaps = s.points.mapIndexedNotNull { i, p -> p.error?.let { "${i + 1} · $it" } }
                        if (gaps.isNotEmpty()) {
                            Text("Échantillons en erreur · ${gaps.size}")
                            gaps.take(20).forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (gaps.size > 20) Text("Les 20 premiers diagnostics sont affichés.")
                            TextButton(onClick = {
                                val valid = s.points.mapNotNull { it.value }
                                if (valid.isNotEmpty()) {
                                    ws.add(SceneOperations.values("${s.label} · valeurs valides", valid,
                                        SceneSource("export", "Points valides de ${s.label} · ${gaps.size} omissions, coupures non conservées")))
                                    dialog = null
                                }
                            }) { Text("Créer une série des points valides · ${gaps.size} omissions, sans coupures") }
                        }
                        Field("Libellé", s.label) { ws.update(ws.scene.update(s.copy(label = it))) }
                        SeriesStyle.entries.forEach { style -> FilterChip(selected = s.style == style,
                            onClick = { ws.update(ws.scene.update(s.copy(style = style))) }, label = {
                                Text(when (style) { SeriesStyle.POINTS -> "Points"; SeriesStyle.LINE -> "Lignes"; SeriesStyle.VECTORS -> "Vecteurs" })
                            }) }
                        Row { planColors.forEachIndexed { index, color ->
                            Box(Modifier.padding(3.dp).size(32.dp).background(color)
                                .border(if (index == s.color) 3.dp else 1.dp, if (index == s.color) Color.Black else Color.Gray)
                                .clickable {
                                ws.update(ws.scene.update(s.copy(color = index)))
                            }, contentAlignment = Alignment.Center) { if (index == s.color) Text("✓", color = Color.White) }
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
                    "new" -> {
                        val created = SceneOperations.values(label, listOf(coordinate()), SceneSource())
                        if (ws.add(created)) selectSeries(created)
                    }
                    "edit" -> if (chosen != null && point != null) ws.update(ws.scene.update(chosen.copy(label = label,
                        points = chosen.points.map { if (it.id == point.id) it.copy(value = coordinate()) else it })))
                    "transform" -> if (chosen != null) {
                        val parameter = if (op == "Conjugaison") ComplexNumber(0.0, 0.0) else ComplexNumber(
                            parsePlanNumber(re, angle).also { require(it.isReal) }.re, parsePlanNumber(im, angle).also { require(it.isReal) }.re)
                        val created = SceneOperations.transform(chosen, op, parameter)
                        if (ws.add(created)) selectSeries(created)
                    }
                    "pointop" -> if (point?.value != null) {
                        val b = if (op == "Conjugaison") ComplexNumber(0.0, 0.0) else ComplexNumber(
                            parsePlanNumber(re, angle).also { require(it.isReal) }.re,
                            parsePlanNumber(im, angle).also { require(it.isReal) }.re)
                        val value = if (op == "Conjugaison") ComplexNumber(point.value.re, -point.value.im)
                            else point.value.operation(b, when (op) { "Translation" -> "+"; "Multiplication" -> "*"; else -> "/" })
                        val created = SceneOperations.values("Point · $op", listOf(value),
                            SceneSource("opération", "$op de ${chosen?.label} · ${point.value} · $b"))
                        if (ws.add(created)) selectSeries(created)
                    }
                    "function" -> {
                        val samples = count.toInt()
                        require(samples in 2..10_000) { "Nombre de points invalide" }
                        if (!ws.canAdd(samples)) { message = "Limite de la scène atteinte"; return@submit }
                        ws.sample(label.trim(), parsePlanNumber(from, angle).also { require(it.isReal) }.re,
                            parsePlanNumber(to, angle).also { require(it.isReal) }.re, samples, angle, runner)
                    }
                }
                dialog = null
            } }) { Text("Valider") }
        }, dismissButton = { TextButton(onClick = { dialog = null }) { Text("Fermer") } })
    }
    CalculationProgressDialog(runner)
}
