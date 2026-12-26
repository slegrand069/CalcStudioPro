package com.example.calcstudiopro.complex

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.calcstudiopro.*
import com.example.calcstudiopro.domain.*

@Composable
internal fun ResolutionScreen(ws: ComplexWorkspace, angle: AngleUnit, onPlan: () -> Unit,
    onRecord: (String, PolynomialResult) -> Unit = { _, _ -> }) {
    val modes = listOf("Polynôme", "Racines n-ièmes", "Racines de l’unité")
    val mode = modes[ws.resolutionTab]
    var diagnostics by remember { mutableStateOf(false) }
    var coefficients by remember { mutableStateOf(listOf("1", "0", "1")) }
    var z by remember { mutableStateOf("1") }
    var n by remember { mutableStateOf("3") }
    var result by remember { mutableStateOf<PolynomialResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(0) }
    val runner = rememberCalculationRunner()
    fun invalidate() { runner.cancel(); result = null; error = null; page = 0; diagnostics = false }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEachIndexed { index, item ->
            FilterChip(selected = mode == item, onClick = { ws.selectResolutionTab(index); invalidate() }, label = { Text(item) })
        }
        if (mode == "Polynôme") {
            Text("Coefficients par puissances décroissantes · degré maximal 20")
            coefficients.forEachIndexed { index, value ->
                OutlinedTextField(value, { v -> coefficients = coefficients.toMutableList().also { it[index] = v }; invalidate() },
                    label = { Text("Coefficient z^${coefficients.size - index - 1}") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
            }
            Row {
                TextButton(onClick = { coefficients = coefficients + "0"; invalidate() }, enabled = coefficients.size < 21) { Text("+ Terme") }
                TextButton(onClick = { coefficients = coefficients.dropLast(1); invalidate() }, enabled = coefficients.size > 1) { Text("− Terme") }
            }
        } else {
            if (mode != modes[2]) OutlinedTextField(z, { z = it; invalidate() }, label = { Text("z") }, singleLine = true)
            else Text("Résoudre zⁿ = 1")
            OutlinedTextField(n, { n = it; invalidate() }, label = { Text("n") }, singleLine = true)
        }
        Button(onClick = {
            val source = if (mode == "Polynôme") "POLYROOTS(LIST(${coefficients.joinToString(",")}))"
                else if (mode == modes[2]) "UNITYROOTS($n)" else "NROOTS($z,$n)"
            val inputs = coefficients.toList(); val m = mode; val zz = z; val nn = n
            runner.start(CalculationBudget(), { control ->
                if (m == "Polynôme") ComplexRoots.polynomial(inputs.map { parsePlanNumber(it, angle, control) }, control)
                else {
                    val order = nn.toIntOrNull() ?: error("n entier requis")
                    val roots = ComplexRoots.nth(if (m == modes[2]) ComplexNumber(1.0, 0.0) else parsePlanNumber(zz, angle, control), order, control)
                    PolynomialResult(order, roots.map { RootDiagnostic(it, null, 0.0, 0.0,
                        if (roots.first().isZero) order else 1, exactZeroFactor = it.isZero) }, 0, control.stepsPerformed, "Convergé")
                }
            }) { outcome ->
                outcome.onSuccess { result = it; page = 0; if (it.complete) onRecord(source, it) }
                    .onFailure { error = it.message ?: "Erreur de résolution" }
            }
        }, enabled = !runner.running) { Text("Résoudre") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        result?.let { r ->
            Text("${r.status} · ${r.roots.size}/${r.degree} racines")
            r.warnings.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
            if (r.roots.any { it.estimatedMultiplicity > 1 && !it.exactZeroFactor })
                Text("Racines proches · multiplicité estimée. Un faible résidu ne garantit pas la précision en position.")
            TextButton(onClick = { diagnostics = !diagnostics }) { Text(if (diagnostics) "▾ Diagnostics numériques" else "▸ Diagnostics numériques") }
            if (diagnostics) Text("${r.passes} passes · ${r.steps} étapes")
            if (r.complete && r.roots.isNotEmpty()) TextButton(onClick = {
                val origin = when (mode) {
                    modes[1] -> "Racines d’ordre $n de $z"
                    modes[2] -> "Racines de l’unité · ordre $n"
                    else -> "Résolution d’un polynôme · ${coefficients.joinToString(", ")}"
                }
                val series = SceneOperations.values("Solutions", r.roots.map { it.value }, SceneSource("résolution", origin))
                if (ws.add(series.copy(points = series.points.mapIndexed { i, p ->
                    val d = r.roots[i]
                    p.copy(diagnostic = "${r.status} · résidu ${d.normalizedResidual} · |P| ${d.absoluteResidual ?: "hors limites"}" +
                        " · déplacement ${d.displacement} · multiplicité ${d.estimatedMultiplicity}" +
                        " · dispersion ${d.dispersion} · ${r.passes} passes")
                }))) onPlan()
            }) { Text("Voir dans le plan") }
            val pages = maxOf(1, (r.roots.size + 99) / 100)
            if (pages > 1) Row {
                TextButton(onClick = { page-- }, enabled = page > 0) { Text("Précédent") }
                Text("${page + 1}/$pages")
                TextButton(onClick = { page++ }, enabled = page + 1 < pages) { Text("Suivant") }
            }
            r.roots.drop(page * 100).take(100).forEachIndexed { i, root ->
                Text("${page * 100 + i + 1} · ${preciseComplex(root.value)}" +
                    if (root.estimatedMultiplicity > 1) " · mult. ${if (root.exactZeroFactor) "exacte" else "estimée"} ${root.estimatedMultiplicity}" else "")
                if (diagnostics) Text("Résidu norm. ${root.normalizedResidual} · |P| ${root.absoluteResidual ?: "hors limites"}" +
                    " · correction ${root.displacement} · dispersion ${root.dispersion}")
            }
        }
    }
    CalculationProgressDialog(runner)
}
