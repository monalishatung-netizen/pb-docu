package com.universalconverter.app.hub

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.universalconverter.app.R
import com.universalconverter.app.core.io.Session
import com.universalconverter.app.core.io.SessionFiles
import com.universalconverter.app.core.io.Workspace
import com.universalconverter.app.core.model.Plan
import com.universalconverter.app.core.model.ToolCategory
import com.universalconverter.app.core.model.ToolId
import com.universalconverter.app.core.model.ToolItem
import com.universalconverter.app.core.model.ToolMode
import com.universalconverter.app.core.model.ToolRegistry
import com.universalconverter.app.core.model.ToolSpecs
import com.universalconverter.app.core.model.ToolTranslations
import com.universalconverter.app.core.ui.ResultReviewHost
import com.universalconverter.app.core.util.FileUtils
import com.universalconverter.app.tools.pdf.PdfEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.universalconverter.app.tools.calc.CalculatorScreen
import com.universalconverter.app.tools.calc.NumberWordsScreen
import com.universalconverter.app.tools.calc.TextToolsScreen
import com.universalconverter.app.tools.calc.UnitConvertScreen
import com.universalconverter.app.tools.daily.AgeCalculatorScreen
import com.universalconverter.app.tools.doc.PdfWordScreen
import com.universalconverter.app.tools.edit.PdfEditScreen
import com.universalconverter.app.tools.edit.PdfInsightScreen
import com.universalconverter.app.tools.files.DuplicateFinderScreen
import com.universalconverter.app.tools.files.ZipToolsScreen
import com.universalconverter.app.tools.idphoto.IdPhotoScreen
import com.universalconverter.app.tools.image.BatchConvertScreen
import com.universalconverter.app.tools.image.BgEraseScreen
import com.universalconverter.app.tools.image.EnhanceScreen
import com.universalconverter.app.tools.image.ImageEditScreen
import com.universalconverter.app.tools.image.ImageResizeScreen
import com.universalconverter.app.tools.image.SignatureCropScreen
import com.universalconverter.app.tools.image.UpscaleScreen
import com.universalconverter.app.tools.ocr.HandwrittenScreen
import com.universalconverter.app.tools.ocr.InkWriteScreen
import com.universalconverter.app.tools.ocr.OcrPdfScreen
import com.universalconverter.app.tools.pdf.A4SheetScreen
import com.universalconverter.app.tools.pdf.CompressPdfScreen
import com.universalconverter.app.tools.pdf.MergePdfScreen
import com.universalconverter.app.tools.pdf.PdfToImageScreen
import com.universalconverter.app.tools.pdf.SplitPdfScreen
import com.universalconverter.app.tools.pdfops.ComparePdfScreen
import com.universalconverter.app.tools.pdfops.CropPdfScreen
import com.universalconverter.app.tools.pdfops.ImagesToPdfScreen
import com.universalconverter.app.tools.pdfops.OrganizePdfScreen
import com.universalconverter.app.tools.pdfops.PageNumbersScreen
import com.universalconverter.app.tools.pdfops.ProtectPdfScreen
import com.universalconverter.app.tools.pdfops.RepairPdfScreen
import com.universalconverter.app.tools.pdfops.RotatePdfScreen
import com.universalconverter.app.tools.pdfops.SignPdfScreen
import com.universalconverter.app.tools.pdfops.WatermarkScreen
import com.universalconverter.app.tools.privacy.BlurFaceScreen
import com.universalconverter.app.tools.privacy.MaskScreen
import com.universalconverter.app.tools.qr.QrScreen
import com.universalconverter.app.tools.scan.ScanToPdfScreen
import com.universalconverter.app.tools.table.TableExcelScreen
import com.universalconverter.app.tools.translate.TranslatePdfScreen
import com.universalconverter.app.tools.translate.TranslateScreen
import com.universalconverter.app.tools.voice.VoiceTypeScreen

/**
 * Single entry point. Embed in any host app with:
 *     ConverterHubScreen(onExit = { navController.popBackStack() })
 * Internal navigation is state based, so no NavHost/route setup is needed in the host.
 *
 * Flow: choose a document once (camera scan or folder) -> pick a tool -> the tool opens with that
 * document already loaded -> the real result is shown for review -> only then it is saved.
 */
@Composable
fun ConverterHubScreen(
    modifier: Modifier = Modifier,
    onExit: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pb_docucraft", Context.MODE_PRIVATE) }
    var bengali by remember { mutableStateOf(prefs.getBoolean("bengali", false)) }
    var openTool by rememberSaveable { mutableStateOf<ToolId?>(null) }

    val close: () -> Unit = {
        openTool = null
        Session.disarm()
    }

    BackHandler(enabled = openTool != null) { close() }
    BackHandler(enabled = openTool == null && onExit != null) { onExit?.invoke() }

    Box(modifier = modifier.fillMaxSize()) {
        when (openTool) {
            null -> HubHome(
                bengali = bengali,
                onToggleLanguage = {
                    bengali = !bengali
                    prefs.edit().putBoolean("bengali", bengali).apply()
                },
                onExit = onExit,
                onOpen = { id, plan ->
                    Session.arm(plan?.feed, plan?.uris ?: emptyList())
                    openTool = id
                }
            )
            ToolId.MERGE_PDF -> MergePdfScreen(onBack = close)
            ToolId.SPLIT_PDF -> SplitPdfScreen(onBack = close)
            ToolId.EDIT_PDF -> PdfEditScreen(onBack = close)
            ToolId.SCAN_TO_PDF -> ScanToPdfScreen(onBack = close)
            ToolId.PDF_TO_IMAGE -> PdfToImageScreen(onBack = close)
            ToolId.A4_SHEET -> A4SheetScreen(onBack = close)
            ToolId.COMPRESS_PDF -> CompressPdfScreen(onBack = close)
            ToolId.PDF_WORD -> PdfWordScreen(onBack = close)
            ToolId.HANDWRITTEN_TO_PDF -> HandwrittenScreen(onBack = close)
            ToolId.INK_WRITE -> InkWriteScreen(onBack = close)
            ToolId.IMAGE_RESIZE -> ImageResizeScreen(onBack = close)
            ToolId.FORMAT_CONVERT -> BatchConvertScreen(onBack = close)
            ToolId.BG_ERASE -> BgEraseScreen(onBack = close)
            ToolId.SIGNATURE -> SignatureCropScreen(onBack = close)
            ToolId.AGE_CALC -> AgeCalculatorScreen(onBack = close)
            ToolId.ID_PHOTO -> IdPhotoScreen(onBack = close)
            ToolId.MASK_ID -> MaskScreen(onBack = close)
            ToolId.ENHANCE -> EnhanceScreen(onBack = close)
            ToolId.TABLE_EXCEL -> TableExcelScreen(onBack = close)
            ToolId.TRANSLATE -> TranslateScreen(onBack = close)
            ToolId.QR_CODE -> QrScreen(onBack = close)
            ToolId.VOICE_TYPE -> VoiceTypeScreen(onBack = close)
            ToolId.TRANSLATE_PDF -> TranslatePdfScreen(onBack = close)
            ToolId.OCR_PDF -> OcrPdfScreen(onBack = close)
            ToolId.PDF_INSIGHT -> PdfInsightScreen(onBack = close)
            ToolId.BLUR_FACE -> BlurFaceScreen(onBack = close)
            ToolId.UPSCALE -> UpscaleScreen(onBack = close)
            ToolId.ROTATE_PDF -> RotatePdfScreen(onBack = close)
            ToolId.ORGANIZE_PDF -> OrganizePdfScreen(onBack = close)
            ToolId.PAGE_NUMBERS -> PageNumbersScreen(onBack = close)
            ToolId.WATERMARK -> WatermarkScreen(onBack = close)
            ToolId.CROP_PDF -> CropPdfScreen(onBack = close)
            ToolId.PROTECT_PDF -> ProtectPdfScreen(onBack = close)
            ToolId.SIGN_PDF -> SignPdfScreen(onBack = close)
            ToolId.COMPARE_PDF -> ComparePdfScreen(onBack = close)
            ToolId.REPAIR_PDF -> RepairPdfScreen(onBack = close)
            ToolId.IMAGES_TO_PDF -> ImagesToPdfScreen(onBack = close)
            ToolId.IMAGE_EDIT -> ImageEditScreen(onBack = close)
            ToolId.ZIP_TOOLS -> ZipToolsScreen(onBack = close)
            ToolId.DUPLICATE_FINDER -> DuplicateFinderScreen(onBack = close)
            ToolId.CALCULATOR -> CalculatorScreen(onBack = close)
            ToolId.UNIT_CONVERT -> UnitConvertScreen(onBack = close)
            ToolId.NUMBER_WORDS -> NumberWordsScreen(onBack = close)
            ToolId.TEXT_TOOLS -> TextToolsScreen(onBack = close)
        }

        ResultReviewHost(bengali = bengali, onKeepWorking = { items ->
            val ws = SessionFiles.fromStaged(context, items)
            com.universalconverter.app.core.io.ResultStore.forget()
            if (ws != null) {
                Session.workspace = ws
                close()
            }
        })
    }
}

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HubHome(
    bengali: Boolean,
    onToggleLanguage: () -> Unit,
    onExit: (() -> Unit)?,
    onOpen: (ToolId, Plan?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var filter by rememberSaveable { mutableStateOf<ToolCategory?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<ToolId?>(null) }
    var showSource by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun tr(en: String, bn: String): String = if (bengali) bn else en

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun mimesFor(id: ToolId?): Array<String> {
        if (id == null) return arrayOf("application/pdf", "image/*")
        val s = ToolSpecs.of(id)
        return when {
            s.pdfFeed != null && s.imageFeed != null -> arrayOf("application/pdf", "image/*")
            s.pdfFeed != null -> arrayOf("application/pdf")
            else -> arrayOf("image/*")
        }
    }

    fun startTool(id: ToolId) {
        val spec = ToolSpecs.of(id)
        if (!spec.needsDocument) {
            onOpen(id, null)
            return
        }
        val current = Session.workspace
        val plan = if (current != null) ToolSpecs.planFor(spec, current) else null
        if (plan != null) {
            onOpen(id, plan)
            return
        }
        if (current != null) {
            toast(tr("This tool cannot use the selected file. Choose another one.", "এই টুল বাছাই করা ফাইল নিয়ে কাজ করতে পারে না। অন্য ফাইল বেছে নিন।"))
        }
        pending = id
        showSource = true
    }

    fun afterSource(ws: Workspace?) {
        busy = false
        if (ws == null) {
            toast(tr("Could not use this file. Choose a PDF or a photo.", "এই ফাইল ব্যবহার করা গেল না। PDF বা ছবি বেছে নিন।"))
            return
        }
        Session.workspace = ws
        val id = pending
        pending = null
        showSource = false
        if (id != null) startTool(id)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                val ws = withContext(Dispatchers.IO) { SessionFiles.fromPicked(context, uris) }
                afterSource(ws)
            }
        }
    }

    val scannerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val result = GmsDocumentScanningResult.fromActivityResultIntent(res.data)
            val pageUris = result?.pages?.map { it.imageUri }.orEmpty()
            val pdfUri = result?.pdf?.uri
            busy = true
            scope.launch {
                val stamp = java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                val ws = withContext(Dispatchers.IO) { SessionFiles.fromScan(context, "Scan $stamp", pdfUri, pageUris) }
                afterSource(ws)
            }
        }
    }

    fun launchScanner() {
        val act = context.findActivityOrNull()
        if (act == null) {
            toast(tr("Scanner needs an Activity.", "স্ক্যানার চালানো গেল না।"))
            return
        }
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(20)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG, GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options).getStartScanIntent(act)
            .addOnSuccessListener { sender -> scannerLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
            .addOnFailureListener {
                toast(
                    tr(
                        "The camera scanner is not available on this phone (it needs Google Play services). Use “Open from folder”.",
                        "এই ফোনে ক্যামেরা স্ক্যানার পাওয়া যাচ্ছে না (Google Play services লাগে)। “ফোল্ডার থেকে খুলুন” ব্যবহার করুন।"
                    )
                )
            }
    }

    val needle = query.trim().lowercase()
    val visible = ToolRegistry.all.filter { item ->
        (filter == null || item.category == filter) &&
            (needle.isEmpty() ||
                item.title.lowercase().contains(needle) ||
                item.description.lowercase().contains(needle) ||
                ToolTranslations.title(item).contains(needle) ||
                ToolTranslations.description(item).contains(needle))
    }

    val ws = Session.workspace
    val entries = ArrayList<Any>()
    if (ws == null) {
        entries.addAll(visible)
    } else {
        val compatible = visible.filter { item ->
            val s = ToolSpecs.of(item.id)
            s.needsDocument && ToolSpecs.planFor(s, ws) != null
        }
        val others = visible.filter { item -> !compatible.contains(item) }
        if (compatible.isNotEmpty()) {
            entries.add(tr("Do this with your document", "আপনার ডকুমেন্ট দিয়ে করুন"))
            entries.addAll(compatible)
        }
        if (others.isNotEmpty()) {
            entries.add(tr("More tools", "আরও টুল"))
            entries.addAll(others)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    Text(tr("All tools", "সব টুল"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
                    ToolCategory.entries.forEach { c ->
                        Text(
                            if (bengali) ToolTranslations.category(c) else c.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                        ToolRegistry.all.filter { it.category == c }.forEach { item ->
                            NavigationDrawerItem(
                                label = {
                                    Text(ToolSpecs.of(item.id).icon + "  " + (if (bengali) ToolTranslations.title(item) else item.title))
                                },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    startTool(item.id)
                                },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Image(
                                painter = painterResource(R.drawable.pb_docucraft_logo),
                                contentDescription = "PB Docucraft",
                                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Text("PB Docucraft")
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "All tools")
                        }
                    },
                    actions = {
                        TextButton(onClick = onToggleLanguage) { Text(if (bengali) "English" else "বাংলা") }
                    }
                )
            }
        ) { padding ->
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(padding).fillMaxSize()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    if (ws == null) {
                        StartCard(
                            bengali = bengali,
                            busy = busy,
                            onScan = {
                                pending = null
                                launchScanner()
                            },
                            onPick = {
                                pending = null
                                picker.launch(mimesFor(null))
                            }
                        )
                    } else {
                        DocumentCard(
                            ws = ws,
                            bengali = bengali,
                            busy = busy,
                            onScan = {
                                pending = null
                                launchScanner()
                            },
                            onPick = {
                                pending = null
                                picker.launch(mimesFor(null))
                            },
                            onClear = { Session.workspace = null }
                        )
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            placeholder = { Text(tr("Search tools…", ToolTranslations.SEARCH)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = filter == null,
                                onClick = { filter = null },
                                label = { Text(tr("All", ToolTranslations.ALL)) }
                            )
                            ToolCategory.entries.forEach { c ->
                                FilterChip(
                                    selected = filter == c,
                                    onClick = { filter = c },
                                    label = { Text(if (bengali) ToolTranslations.category(c) else c.label) }
                                )
                            }
                        }
                    }
                }
                if (entries.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(tr("No tool found.", ToolTranslations.NOTHING), modifier = Modifier.padding(16.dp))
                    }
                }
                items(
                    entries,
                    key = { if (it is ToolItem) it.id.name else "h:$it" },
                    span = { e -> if (e is ToolItem) GridItemSpan(1) else GridItemSpan(maxLineSpan) }
                ) { e ->
                    if (e is ToolItem) {
                        ToolTile(item = e, bengali = bengali, onClick = { startTool(e.id) })
                    } else {
                        Text(
                            e.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSource) {
        val id = pending
        val toolTitle = ToolRegistry.all.firstOrNull { it.id == id }
            ?.let { if (bengali) ToolTranslations.title(it) else it.title }
            .orEmpty()
        AlertDialog(
            onDismissRequest = {
                showSource = false
                pending = null
            },
            title = { Text(if (toolTitle.isEmpty()) tr("Choose a file", "ফাইল বেছে নিন") else toolTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Where is the PDF or photo?", "PDF বা ছবি কোথায়?"))
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showSource = false
                            launchScanner()
                        }
                    ) { Text("📷  " + tr("Scan with camera", "ক্যামেরায় স্ক্যান করুন")) }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showSource = false
                            picker.launch(mimesFor(id))
                        }
                    ) { Text("📁  " + tr("Export from folder", "ফোল্ডার থেকে নিন")) }
                    if (id != null && ToolSpecs.of(id).optionalInput) {
                        TextButton(onClick = {
                            showSource = false
                            pending = null
                            onOpen(id, null)
                        }) { Text(tr("Open without a file", "ফাইল ছাড়া খুলুন")) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSource = false
                    pending = null
                }) { Text(tr("Cancel", "বাতিল")) }
            }
        )
    }
}

@Composable
private fun SourceButton(icon: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.height(72.dp), shape = RoundedCornerShape(16.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 24.sp)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun StartCard(bengali: Boolean, busy: Boolean, onScan: () -> Unit, onPick: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (bengali) "এখান থেকে শুরু করুন" else "Start here", style = MaterialTheme.typography.titleMedium)
            Text(
                if (bengali) "আগে ক্যামেরায় স্ক্যান করুন অথবা ফোল্ডার থেকে PDF/ছবি বেছে নিন। তারপর কী করবেন ঠিক করুন।"
                else "Scan with the camera or choose a PDF / photo first. Then pick what to do with it.",
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceButton("📷", if (bengali) "ক্যামেরায় স্ক্যান" else "Scan with camera", Modifier.weight(1f), onScan)
                SourceButton("📁", if (bengali) "ফোল্ডার থেকে খুলুন" else "Open from folder", Modifier.weight(1f), onPick)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DocumentCard(
    ws: Workspace,
    bengali: Boolean,
    busy: Boolean,
    onScan: () -> Unit,
    onPick: () -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    var thumb by remember(ws) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(ws) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                if (ws.hasPdf) PdfEngine.renderPageBitmap(context, ws.pdfs.first(), 0, 0.5f)
                else FileUtils.loadBitmap(context, ws.images.first(), 360)
            }.getOrNull()
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 84.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val t = thumb
                    if (t != null) {
                        Image(bitmap = t.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Text(if (ws.hasPdf) "📄" else "🖼️", fontSize = 26.sp)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(ws.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val kind = if (ws.hasPdf) {
                        if (ws.hasImages) "PDF + ${ws.images.size} " + (if (bengali) "ছবি" else "photo(s)") else "PDF"
                    } else "${ws.images.size} " + (if (bengali) "টি ছবি" else "photo(s)")
                    Text(kind, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onClear) { Icon(Icons.Default.Close, contentDescription = "Clear") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onScan, modifier = Modifier.weight(1f)) {
                    Text("📷 " + if (bengali) "নতুন স্ক্যান" else "Scan new", maxLines = 1)
                }
                OutlinedButton(onClick = onPick, modifier = Modifier.weight(1f)) {
                    Text("📁 " + if (bengali) "অন্য ফাইল" else "Other file", maxLines = 1)
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ToolTile(item: ToolItem, bengali: Boolean, onClick: () -> Unit) {
    val spec = ToolSpecs.of(item.id)
    val color = Color(spec.color)
    Card(onClick = onClick, enabled = item.available, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.72f)))),
                contentAlignment = Alignment.Center
            ) {
                Text(spec.icon, fontSize = 24.sp)
            }
            Text(
                if (bengali) ToolTranslations.title(item) else item.title,
                style = MaterialTheme.typography.titleSmall,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (bengali) ToolTranslations.description(item) else item.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 3,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (item.mode == ToolMode.ONLINE) {
                Text(
                    if (bengali) "🌐 ইন্টারনেট লাগে" else "🌐 needs internet",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
