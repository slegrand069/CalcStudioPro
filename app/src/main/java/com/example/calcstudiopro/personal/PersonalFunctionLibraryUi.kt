package com.example.calcstudiopro.personal

import com.example.calcstudiopro.domain.complex

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.calcstudiopro.domain.CalculatorEngine
import com.example.calcstudiopro.domain.ScientificValue
import com.example.calcstudiopro.CalculationProgressDialog
import com.example.calcstudiopro.rememberCalculationRunner
import com.example.calcstudiopro.formatResult

private sealed interface Page {
    data object Library : Page
    data class Preview(val function: PersonalFunction) : Page
    data class Editor(val original: PersonalFunction?, val draft: PersonalFunction, val duplicateOf: String? = null) : Page
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalFunctionLibrary(
    onClose: () -> Unit, testStore: PersonalFunctionStore? = null,
    evaluationContext: PersonalFunctionEvaluationContext? = null,
    onInsert: (PersonalFunction) -> Unit = {},
    onLibraryChanged: (FunctionLibrary) -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val store = remember(context, testStore) { testStore ?: PersonalFunctionStore(context.filesDir.resolve("personal-functions.json")) }
    val scope = rememberCoroutineScope()
    var library by remember { mutableStateOf(FunctionLibrary()) }
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableStateOf<Page>(Page.Library) }
    var query by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<PersonalFunction?>(null) }
    var renaming by remember { mutableStateOf<PersonalFunction?>(null) }
    val effectiveContext = evaluationContext?.copy(functions = library)
        ?: PersonalFunctionEvaluationContext(library, emptyMap(), com.example.calcstudiopro.domain.AngleUnit.DEGREES)
    val dependencies = remember(library, effectiveContext) { ParsedFunctionDependencies(library, effectiveContext) }
    LaunchedEffect(store) {
        val result = withContext(Dispatchers.IO) { runCatching { store.load() } }
        result.onSuccess { library = it }.onFailure {
            loadFailed = true
            message = "Lecture de la bibliothèque impossible. Les données existantes sont conservées."
        }
        loaded = true
    }

    fun persist(updated: FunctionLibrary, after: () -> Unit) {
        if (busy || !loaded || loadFailed) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { store.save(updated) } }
            if (result.isSuccess) {
                library = updated
                onLibraryChanged(updated)
                after()
            } else message = "Enregistrement impossible. La bibliothèque précédente est conservée."
            busy = false
        }
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val snapshot = library
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching {
                    val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("Fichier inaccessible")
                    stream.bufferedWriter(Charsets.UTF_8).use { it.write(PersonalFunctionJson.encode(snapshot)) }
                } }
                message = if (result.isSuccess) "Export terminé." else "Export impossible."
            }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy && loaded && !loadFailed) {
            busy = true
            val snapshot = library
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching {
                    val input = context.contentResolver.openInputStream(uri) ?: error("Fichier inaccessible")
                    val json = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val report = PersonalFunctionJson.importInto(json, snapshot)
                    if (report.imported > 0) store.save(report.library)
                    report
                } }
                result.onSuccess {
                    library = it.library
                    onLibraryChanged(it.library)
                    message = "Import terminé · ${it.imported} importée(s), ${it.ignored} ignorée(s), ${it.rejected} rejetée(s)."
                }.onFailure { message = "Import impossible : fichier invalide ou erreur de stockage. Bibliothèque conservée." }
                busy = false
            }
        }
    }

    when (val current = page) {
        Page.Library -> ModalBottomSheet(
            onDismissRequest = { if (!busy) onClose() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            dragHandle = { BottomSheetDefaults.DragHandle() },
            modifier = Modifier.testTag("personal-library")
        ) {
            val colors = MaterialTheme.colorScheme
            Column(
                Modifier.fillMaxWidth().fillMaxHeight(0.88f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().background(colors.primaryContainer, RoundedCornerShape(14.dp)).padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Fonctions personnelles", Modifier.weight(1f), fontSize = 22.sp,
                        fontWeight = FontWeight.Bold, color = colors.onPrimaryContainer)
                    IconButton(onClick = onClose, enabled = !busy) { Icon(Icons.Default.Close, "Fermer", tint = colors.onPrimaryContainer) }
                }
                FieldFrame("Rechercher") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlainField(query, { query = it }, Modifier.weight(1f), "Nom ou description")
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, "Effacer la recherche")
                        }
                    }
                }
                val conflicts = library.functions.filter { it.name in personalReservedNames || it.parameters.any(personalReservedNames::contains) }
                if (conflicts.isNotEmpty()) {
                    Text("Identifiants réservés à corriger dans : ${conflicts.joinToString { it.name }}.",
                        color = colors.error, fontSize = 12.sp)
                }
                val results = remember(library, query) { library.search(query) }
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    when {
                        !loaded -> CircularProgressIndicator()
                        loadFailed -> Text("Bibliothèque inaccessible")
                        results.isEmpty() -> Column(Modifier.align(Alignment.TopCenter).padding(top = 72.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (query.isBlank()) "Aucune fonction" else "Aucun résultat",
                                fontWeight = FontWeight.Bold, fontSize = 22.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(if (query.isBlank()) "Ajoutez une fonction ou importez une bibliothèque."
                                else "Essayez un autre nom ou un mot de la description.",
                                color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                        else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(results, key = { it.id }) { f ->
                                Row(Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(12.dp))
                                    .heightIn(min = 70.dp).padding(start = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable { onInsert(f) }.padding(vertical = 8.dp)) {
                                        Text(f.signature, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        if (f.description.isNotEmpty()) Text(f.description, fontSize = 12.sp,
                                            color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { page = Page.Preview(f) }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Outlined.Info, "Informations sur ${f.name}", tint = colors.primary)
                                    }
                                    IconButton(onClick = { page = Page.Editor(f, f) }, enabled = !busy,
                                        modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.Edit, "Modifier ${f.name}", tint = colors.primary) }
                                    IconButton(onClick = { deleting = f }, enabled = !busy, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Default.Close, "Supprimer ${f.name}", tint = colors.error)
                                    }
                                }
                            }
                        }
                    }
                }
                Button(onClick = {
                    page = Page.Editor(null, PersonalFunction(newFunctionId(), "", emptyList(), "", ""))
                }, enabled = loaded && !loadFailed && !busy, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Ajouter une fonction")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { import.launch(arrayOf("application/json", "text/*")) },
                        enabled = loaded && !loadFailed && !busy, modifier = Modifier.weight(1f).height(48.dp)) { Text("Importer") }
                    OutlinedButton(onClick = { export.launch("calcstudiopro-fonctions.json") },
                        enabled = loaded && !loadFailed && !busy, modifier = Modifier.weight(1f).height(48.dp)) { Text("Exporter") }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        is Page.Preview -> FullPage(onBack = { page = Page.Library }) {
            PreviewFunction(current.function) { page = Page.Library }
        }
        is Page.Editor -> FullPage(onBack = { if (!busy) page = Page.Library }) {
            FunctionEditor(current, busy, effectiveContext, onCancel = { page = Page.Library },
                onDuplicate = { draft ->
                    var name = "${draft.name}_copie"
                    var index = 2
                    while (library.findByName(name) != null) { name = "${draft.name}_copie$index"; index++ }
                    page = Page.Editor(null, draft.duplicate().copy(name = name), draft.name)
                },
                onSave = { draft ->
                    val update = runCatching { library.save(draft) }
                    update.onSuccess {
                        if (current.original != null && current.original.name != draft.name) renaming = draft
                        else persist(it) { page = Page.Library }
                    }
                        .onFailure { message = it.message ?: "Identité invalide." }
                })
        }
    }
    renaming?.let { f ->
        val analysis = remember(f.id, dependencies) { dependencies.analyze(f.id) }
        fun applyRename(updateReferences: Boolean) {
            val result = runCatching { dependencies.rename(f, updateReferences) }
            result.onSuccess { updated ->
                renaming = null
                persist(updated) { page = Page.Library }
            }.onFailure { message = it.message ?: "Renommage impossible." }
        }
        AlertDialog(onDismissRequest = { renaming = null }, title = { Text("Renommer en ${f.name} ?") },
            text = { DependencyDetails(analysis, "Références à mettre à jour") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { applyRename(true) }) { Text("Mettre à jour les références") }
                    TextButton(onClick = { applyRename(false) }) { Text("Renommer uniquement") }
                }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Annuler") } })
    }
    deleting?.let { f ->
        val analysis = remember(f.id, dependencies) { dependencies.analyze(f.id) }
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Supprimer ${f.name} ?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Les fonctions dépendantes risquent de devenir invalides.")
                    DependencyDetails(analysis, "Dépendantes directes")
                }
            },
            dismissButton = { OutlinedButton(onClick = { deleting = null }) { Text("Annuler") } },
            confirmButton = { TextButton(onClick = {
                deleting = null
                persist(library.delete(f.id)) {}
            }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) } })
    }
    message?.let {
        AlertDialog(onDismissRequest = { message = null }, text = { Text(it) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("Fermer") } })
    }
}

@Composable
private fun DependencyDetails(analysis: DependencyAnalysis, title: String) {
    Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.Bold)
        Text(analysis.dependents.joinToString(", ") { it.name }.ifEmpty { "Aucune référence identifiée." })
        if (analysis.uncertain.isNotEmpty()) {
            Text("Analyse incertaine · ${analysis.uncertain.joinToString(", ") { it.name }}",
                color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun FullPage(onBack: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val background = MaterialTheme.colorScheme.background
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = background.luminance() > 0.5f
                controller.isAppearanceLightNavigationBars = background.luminance() > 0.5f
            }
        }
        Surface(Modifier.fillMaxSize(), color = background) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding()) { content() }
        }
    }
}

@Composable
private fun PageHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("personal-back-$title")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour")
        }
        Text(title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PreviewFunction(f: PersonalFunction, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PageHeader("Aperçu de la fonction", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(f.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(f.signature, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            if (f.description.isNotEmpty()) Text(f.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text("Définition", fontWeight = FontWeight.Bold)
            val colors = MaterialTheme.colorScheme
            val highlighted = remember(f.definition, f.parameters, colors) {
                PersonalSyntaxTransformation(f.parameters, colors).filter(androidx.compose.ui.text.AnnotatedString(f.definition)).text
            }
            Text(highlighted, Modifier.fillMaxWidth().background(colors.surfaceVariant, RoundedCornerShape(12.dp))
                .padding(12.dp), fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        }
    }
}

internal enum class ToolCategory(val label: String) {
    PARAMETERS("Paramètres"), MATHS("Maths"), COMPLEX("Complexes"), LOGIC("Logique"), ITERATIONS("Itérations"), LISTS("Listes et liaisons"), REFERENCES("Fonctions et mémoires")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FunctionEditor(
    page: Page.Editor,
    busy: Boolean,
    evaluationContext: PersonalFunctionEvaluationContext,
    onCancel: () -> Unit,
    onDuplicate: (PersonalFunction) -> Unit,
    onSave: (PersonalFunction) -> Unit
) {
    val initial = page.draft
    val syntaxColors = MaterialTheme.colorScheme
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var parameters by remember(initial.id) { mutableStateOf(initial.parameters.joinToString(", ")) }
    var description by remember(initial.id) { mutableStateOf(initial.description) }
    var definition by remember(initial.id) { mutableStateOf(TextFieldValue(initial.definition, TextRange(initial.definition.length))) }
    var category by remember(initial.id) { mutableStateOf(ToolCategory.PARAMETERS) }
    var help by remember { mutableStateOf(false) }
    var testing by remember(initial.id) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun draft(): PersonalFunction = initial.copy(
        name = name.trim(),
        parameters = if (parameters.isBlank()) emptyList() else parameters.split(',').map(String::trim),
        description = description,
        definition = definition.text
    )
    fun insert(token: String, caret: Int = token.length) {
        val selection = definition.selection
        val start = selection.min
        val end = selection.max
        val text = definition.text.replaceRange(start, end, token)
        definition = TextFieldValue(text, TextRange(start + caret))
    }
    val definitionFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val definitionScroll = rememberScrollState()
    var definitionLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    LaunchedEffect(definition.selection, definitionLayout, definitionScroll.viewportSize) {
        val layout = definitionLayout ?: return@LaunchedEffect
        val viewport = definitionScroll.viewportSize
        if (viewport > 0 && definition.selection.end <= layout.layoutInput.text.length) {
            val rect = layout.getCursorRect(definition.selection.end)
            val top = definitionScroll.value
            if (rect.top < top) definitionScroll.scrollTo(rect.top.toInt().coerceAtLeast(0))
            else if (rect.bottom > top + viewport) definitionScroll.scrollTo((rect.bottom.toInt() - viewport).coerceAtLeast(0))
        }
    }
    val toolbar: @Composable () -> Unit = {
        FunctionToolbar(category, { category = it }, draft().parameters, evaluationContext,
            { template ->
                val name = template.substringBefore('(')
                val native = name in (com.example.calcstudiopro.domain.ComplexFunctions.names + com.example.calcstudiopro.domain.ComplexRoots.names)
                val token = if (native && evaluationContext.functions.findByName(name) != null) "CSP.$template" else template
                val caret = when {
                    token.contains("LIST(") -> token.indexOf("LIST(") + 5
                    token.startsWith("SUM(i,") || token.startsWith("PROD(i,") || token.startsWith("ITERATE(i,") || token.startsWith("COLLECT(i,") -> token.indexOf(',') + 1
                    token.contains('(') && !token.endsWith(")") -> token.length
                    token.contains(',') && token.contains('(') -> token.indexOf('(') + 1
                    else -> token.length
                }
                insert(token, caret)
            },
            { f -> val (token, caret) = personalCallInsertion(f); insert(token, caret) })
    }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
      val metadataMax = maxHeight * 0.27f
      Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel, enabled = !busy) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
            Text(if (page.duplicateOf != null) "Dupliquer ${page.duplicateOf}"
                else if (page.original == null) "Nouvelle fonction" else "Modifier la fonction",
                Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { help = true }, modifier = Modifier.semantics {
                contentDescription = "Aide · ${category.label}"
            }) { Text("?", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp) }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = metadataMax).verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EditorField(name, { name = it }, "Nom")
            EditorField(parameters, { parameters = it }, "Paramètres", placeholder = "Aucun paramètre")
            EditorField(description, { description = it }, "Description facultative")
        }
        FieldFrame("Définition mathématique", Modifier.fillMaxWidth().weight(1f), trailing = {
                IconButton(onClick = {
                    val next = nextDefinitionArgument(definition.text, definition.selection.end)
                    if (next != null) definition = definition.copy(selection = TextRange(next))
                    definitionFocus.requestFocus()
                    keyboard?.show()
                }, modifier = Modifier.size(36.dp).focusProperties { canFocus = false }.testTag("personal-next-argument")) {
                    Text("⇥", fontSize = 22.sp, modifier = Modifier.semantics {
                        contentDescription = "Paramètre suivant"
                    })
                }
        }) {
                BasicTextField(value = definition, onValueChange = { definition = it },
                    modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(definitionFocus)
                        .verticalScroll(definitionScroll).testTag("personal-definition"),
                    onTextLayout = { definitionLayout = it },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    visualTransformation = remember(draft().parameters, syntaxColors, definition.selection.end) {
                        PersonalSyntaxTransformation(draft().parameters, syntaxColors, definition.selection.end)
                    })
        }
        toolbar()
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (page.original != null) {
                OutlinedButton(onClick = { onDuplicate(draft()) }, enabled = !busy, modifier = Modifier.weight(1.15f),
                    contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Dupliquer", fontSize = 12.sp) }
            }
            OutlinedButton(onClick = onCancel, enabled = !busy, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Annuler", fontSize = 12.sp) }
            OutlinedButton(onClick = { focus.clearFocus(); testing = true }, enabled = !busy, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Tester", fontSize = 12.sp) }
            Button(onClick = { focus.clearFocus(); onSave(draft()) }, enabled = !busy, modifier = Modifier.weight(1.35f),
                contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Enregistrer", fontSize = 12.sp) }
        }
      }
    }
    if (help) FullPage(onBack = { help = false }) {
        FunctionHelpPage(category) { help = false }
    }
    if (testing) FullPage(onBack = { testing = false }) {
        TestFunction(draft(), evaluationContext) { testing = false }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FunctionToolbar(
    category: ToolCategory, onCategory: (ToolCategory) -> Unit, parameters: List<String>,
    context: PersonalFunctionEvaluationContext, onInsert: (String) -> Unit,
    onFunction: (PersonalFunction) -> Unit
) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
        .padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val scroll = rememberScrollState()
        val selectedPosition = remember { mutableStateMapOf<ToolCategory, Pair<Int, Int>>() }
        LaunchedEffect(category, selectedPosition[category], scroll.viewportSize) {
            val (start, width) = selectedPosition[category] ?: return@LaunchedEffect
            if (scroll.viewportSize > 0) {
                if (start < scroll.value) scroll.animateScrollTo(start)
                else if (start + width > scroll.value + scroll.viewportSize)
                    scroll.animateScrollTo((start + width - scroll.viewportSize).coerceAtLeast(0))
            }
        }
            Row(Modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToolCategory.entries.forEach { item ->
                    ToolChip(item.label, category == item, Modifier.onGloballyPositioned {
                        selectedPosition[item] = it.positionInParent().x.toInt() to it.size.width
                    }) { onCategory(item) }
                }
            }
        val tokens = when (category) {
            ToolCategory.PARAMETERS -> parameters.filter { it.isNotBlank() } + listOf("(", ")")
            ToolCategory.MATHS -> listOf("+", "−", "*", "/", "^", "(", ")", "π", "sqrt(", "ln(", "sin(", "cos(",
                "MOD(,)", "QUOT(,)", "FLOOR(", "CEIL(", "TRUNC(", "ROUND(", "GCD(,)", "LCM(,)",
                "ISINT(", "ISPRIME(", "COMB(,)", "PERM(,)", "ATAN2(,)")
            ToolCategory.COMPLEX -> listOf("ⅈ", "CPLX(,)", "POLAR(,)", "RE(", "IM(", "ABS(", "ARG(", "CONJ(",
                "UNITYROOTS(", "NROOTS(,)", "POLYROOTS(LIST(,))")
            ToolCategory.ITERATIONS -> listOf("SUM(i,,,)", "SUM(i,,,,)", "PROD(i,,,)", "PROD(i,,,,)",
                "ITERATE(i,,,,)", "ITERATE(i,,,,,)", "WHILE(,,)", "ACC")
            ToolCategory.LISTS -> listOf("LIST()", "LIST(,)", "APPEND(,)", "GET(,)", "SIZE(", "LET(,,)", "COLLECT(i,,,)", "COLLECT(i,,,,)", "COLLECT(i,,,,,)")
            ToolCategory.LOGIC -> listOf("TRUE", "FALSE", "=", "≠", "<", ">", "≤", "≥", "∧", "∨", "¬", "IF(,,)", "APPROX(,,)")
            else -> emptyList()
        }
        if (category == ToolCategory.REFERENCES) {
            val functions = (context.functions as? FunctionLibrary)?.search("").orEmpty()
            val memories = context.memories.keys.sorted()
            if (functions.isEmpty() && memories.isEmpty()) Text("Aucune fonction ou mémoire disponible.", fontSize = 12.sp)
            else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                functions.forEach { f ->
                    OutlinedButton(onClick = { onFunction(f) }) { Text(f.signature, fontSize = 13.sp) }
                }
                memories.forEach { letter ->
                    OutlinedButton(onClick = { onInsert(letter.toString()) }) { Text(letter.toString(), fontSize = 13.sp) }
                }
            }
        } else if (tokens.isEmpty()) {
            Text("Disponible dans un prochain lot.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        } else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tokens.forEach { token ->
                OutlinedButton(onClick = { onInsert(token) }, contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(38.dp).widthIn(min = 64.dp)) { Text(token, fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun EditorField(value: String, onChange: (String) -> Unit, label: String, placeholder: String = "") {
    FieldFrame(label) {
        PlainField(value, onChange, Modifier.fillMaxWidth().testTag("personal-field-$label"), placeholder)
    }
}

@Composable
private fun TestFunction(function: PersonalFunction, context: PersonalFunctionEvaluationContext, onBack: () -> Unit) {
    val transfer = com.example.calcstudiopro.complex.LocalComplexTransfer.current
    var arguments by remember(function.id, function.parameters) {
        mutableStateOf(List(function.parameters.size) { "" })
    }
    var result by remember { mutableStateOf<Result<ScientificValue>?>(null) }
    var showList by remember { mutableStateOf(false) }
    val list = (result?.getOrNull() as? ScientificValue.ListValue)?.values
    if (showList && list != null) NumericListDialog(list, "Liste FUNC · ${function.name}") { showList = false }
    val runner = rememberCalculationRunner()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PageHeader("Tester la fonction", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(function.name.ifBlank { "Fonction" }, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(function.signature, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            function.parameters.forEachIndexed { index, parameter ->
                FieldFrame(parameter) {
                    PlainField(arguments[index], { value ->
                        runner.cancel()
                        arguments = arguments.toMutableList().also { it[index] = value }
                        result = null
                    }, Modifier.fillMaxWidth().testTag("personal-test-argument-$index"), "Expression")
                }
            }
            Button(onClick = {
                val inputs = arguments
                runner.start(context.budget, { control ->
                    val engine = CalculatorEngine()
                    val values = inputs.map { engine.evaluatePersonalTyped(it, context, control = control).scalar }
                    ScientificPersonalFunctionEvaluator().evaluateTyped(function, emptyList(), context, control, typedArguments = values).getOrThrow()
                }, { result = it })
            }, enabled = !runner.running, modifier = Modifier.fillMaxWidth().testTag("personal-test-calculate")) {
                Text("Calculer")
            }
            result?.let { outcome ->
                val colors = MaterialTheme.colorScheme
                Column(Modifier.fillMaxWidth().background(
                    if (outcome.isSuccess) colors.primaryContainer else colors.errorContainer, RoundedCornerShape(12.dp))
                    .padding(16.dp)) {
                    Text(if (outcome.isSuccess) "Résultat" else "Erreur", fontWeight = FontWeight.Bold)
                    Text(outcome.fold({
                        when (it) {
                            is ScientificValue.BooleanValue -> if (it.value) "TRUE" else "FALSE"
                            is ScientificValue.Number -> formatResult(it.number())
                            is ScientificValue.ComplexValue -> com.example.calcstudiopro.complexDisplay(it.value)
                            is ScientificValue.Expression -> error("Expression non évaluée")
                            is ScientificValue.ListValue -> listPreview(it.values)
                        }
                    }, { it.message ?: "Erreur de calcul" }),
                        Modifier.testTag("personal-test-result").clickable(enabled = list != null) { showList = true }, fontFamily = FontFamily.Monospace)
                    outcome.getOrNull()?.let { value ->
                        if (value is ScientificValue.Number || value is ScientificValue.ComplexValue)
                            TextButton(onClick = { transfer(listOf(value.complex()), "Résultat FUNC · ${function.name}") }) { Text("Vers le plan") }
                    }
                }
            }
        }
    }
    CalculationProgressDialog(runner) { result = Result.failure(IllegalStateException("Calcul annulé")) }
}

@Composable
private fun FieldFrame(
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Column(modifier.border(1.dp, colors.outline, shape).background(colors.surface, shape)
        .padding(horizontal = 12.dp, vertical = 6.dp)) {
        if (trailing == null) {
            Text(label, fontSize = 11.sp, color = colors.onSurfaceVariant)
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), fontSize = 11.sp, color = colors.onSurfaceVariant)
                trailing()
            }
        }
        content()
    }
}

@Composable
private fun PlainField(value: String, onChange: (String) -> Unit, modifier: Modifier, placeholder: String) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(value, onChange, modifier, singleLine = true,
        textStyle = TextStyle(fontSize = 15.sp, color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, fontSize = 15.sp, color = colors.onSurfaceVariant)
                inner()
            }
        })
}

@Composable
private fun ToolChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(24.dp),
        color = if (selected) colors.primaryContainer else colors.surface,
        modifier = modifier.height(40.dp)) {
        Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 12.sp, color = colors.primary)
        }
    }
}
