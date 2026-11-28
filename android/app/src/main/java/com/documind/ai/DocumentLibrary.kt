package com.documind.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal data class LocalPdf(val folder: File, val name: String, val pages: List<String>, val ocrPages: Set<Int> = emptySet())
private fun words(text: String) = Regex("\\S+").findAll(text).count()
private fun library(context: Context, workspace: String) = WorkspaceStore.library(context, workspace)
internal fun load(context: Context, workspace: String = "default"): List<LocalPdf> = library(context, workspace).listFiles().orEmpty().filter { it.isDirectory && !it.name.startsWith(".") }.map { folder ->
    DocumentVault.migrate(folder); val json = JSONObject(String(DocumentVault.read(folder,"metadata.json"),Charsets.UTF_8)); val pages = json.getJSONArray("pages"); LocalPdf(folder,json.getString("name"),List(pages.length()){pages.getString(it)}, json.optJSONArray("ocrPages")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet())
}.sortedBy { it.name }
internal fun importPdf(context: Context, uri: Uri, overrideName: String? = null, workspace: String = "default") {
    PDFBoxResourceLoader.init(context)
    val name = overrideName ?: context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { if(it.moveToFirst()) it.getString(0) else null } ?: "Document.pdf"
    val root = library(context, workspace); val id = UUID.randomUUID().toString(); val temp = File(root,".$id").apply { mkdir() }
    try {
        val pdf = File(temp,"document.pdf")
        context.contentResolver.openInputStream(uri)?.use { input -> pdf.outputStream().use { out -> val buffer=ByteArray(65536); var total=0L; while(true){ val n=input.read(buffer); if(n<0) break; total+=n; require(total<=20L*1024*1024){"PDF exceeds 20 MB"}; out.write(buffer,0,n) } } } ?: error("Cannot open PDF")
        val pages = PDDocument.load(pdf).use { doc ->
            require(doc.numberOfPages in 1..100){"Only PDFs with 1–100 pages are supported"}
            val stripper=PDFTextStripper().apply { sortByPosition=true }
            var total=0
            List(doc.numberOfPages){ i -> stripper.startPage=i+1; stripper.endPage=i+1; stripper.getText(doc).trim().also { total+=it.length; require(total<=1000000){"Extracted text exceeds limit"} } }
        }
        File(temp,"metadata.json").writeText(JSONObject().put("name",name).put("pages",JSONArray(pages)).toString())
        DocumentVault.migrate(temp)
        check(temp.renameTo(File(root,id))){"Could not save document"}
    } finally { if(temp.exists()) temp.deleteRecursively() }
}
private fun preview(context: Context, doc: LocalPdf, index: Int, maxWidth: Int = 800, maxHeight: Int = 1000): Bitmap = DocumentVault.descriptor(context,doc.folder).let { fd ->
    try { PdfRenderer(fd).use { renderer -> renderer.openPage(index).use { page -> val scale= minOf(maxWidth.toFloat()/page.width,maxHeight.toFloat()/page.height); Bitmap.createBitmap((page.width*scale).toInt().coerceAtLeast(1),(page.height*scale).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE); page.render(this,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } } } } catch(e:Exception){ runCatching{fd.close()}; throw e }
}
private suspend fun recognizeSparse(context: Context, doc: LocalPdf, retry:Boolean=false): String = withContext(Dispatchers.IO) {
    val recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)
    val pages = doc.pages.toMutableList()
    val done = doc.ocrPages.toMutableSet()
    var improved = 0
    var failed = 0
    try {
        for (i in pages.indices) {
            if (if(retry) i !in done else words(pages[i]) >= 35 || i in done) continue
            try {
                val image = preview(context,doc, i, 1800, 2400)
                val text = try {
                    com.google.android.gms.tasks.Tasks.await(recognizer.process(com.google.mlkit.vision.common.InputImage.fromBitmap(image, 0))).let { result -> layoutText(result) }
                } finally { image.recycle() }
                if ((if(retry) text.isNotBlank() else words(text) > words(pages[i])) && pages.sumOf { it.length } - pages[i].length + text.length <= 1000000) {
                    pages[i] = text; done.add(i); improved++
                }
            } catch (e: Exception) { failed++ }
        }
        DocumentVault.write(doc.folder,"metadata.json",JSONObject().put("name",doc.name).put("pages",JSONArray(pages)).put("ocrPages",JSONArray(done.sorted())).toString().toByteArray(Charsets.UTF_8))
        "OCR: $improved pages improved; $failed failed. Review recognized text."
    } finally { recognizer.close() }
}
@Composable
fun DocumentLibrary(workspace: String){
    val context=LocalContext.current.applicationContext
    val scope=rememberCoroutineScope()
    var docs by remember { mutableStateOf(emptyList<LocalPdf>()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<LocalPdf?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var textMode by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    LaunchedEffect(selected,page){editMode=false}
    var previewError by remember { mutableStateOf("") }
    LaunchedEffect(Unit){ try { docs=withContext(Dispatchers.IO){load(context, workspace)} } catch(e:Exception){status="Vault: ${e.message}"} }
    LaunchedEffect(selected,page){ bitmap=null; previewError=""; selected?.let { doc -> val result=withContext(Dispatchers.IO){runCatching{preview(context,doc,page)}}; bitmap=result.getOrNull(); previewError=result.exceptionOrNull()?.message.orEmpty() } }
    var exportText by remember { mutableStateOf("") }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->if(uri!=null){val value=exportText;scope.launch{try{withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri)?.use{it.write(value.toByteArray(Charsets.UTF_8))}?:error("Cannot export")};status="Text exported"}catch(e:Exception){status=e.message.orEmpty()}}}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){ uris ->
        if(uris.isNotEmpty()){ busy=true; scope.launch { try { val messages=withContext(Dispatchers.IO){uris.take(10).map { uri -> runCatching{importPdf(context,uri,workspace=workspace)}.fold({"Imported"},{"Failed: ${it.message}"}) }}; docs=withContext(Dispatchers.IO){load(context, workspace)}; status=messages.joinToString("; ") + if(uris.size>10) "; only first 10 processed" else "" } finally {busy=false} } }
    }
    Button(enabled=!busy,onClick={picker.launch(arrayOf("application/pdf"))}){Text("Import PDFs")}
    ScannerPanel(workspace=workspace,enabled=!busy, onSaved={ scope.launch { docs=withContext(Dispatchers.IO){load(context, workspace)}; status="Scan saved" } })
    Text("${docs.size} documents · Stored locally")
    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotBlank()) Text(status)
    docs.forEach { doc -> Card(Modifier.fillMaxWidth()){ Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(doc.name,style=MaterialTheme.typography.titleMedium)
        Text("${doc.pages.size} pages · ${doc.pages.sumOf(::words)} words · ${doc.pages.indices.count{words(doc.pages[it])<35 && it !in doc.ocrPages}} sparse pages (OCR candidates) · ${doc.ocrPages.size} OCR pages")
        OutlinedButton(enabled=!busy && doc.pages.indices.any{words(doc.pages[it])<35 && it !in doc.ocrPages},onClick={busy=true;status="Recognizing text offline…";scope.launch{try{status=recognizeSparse(context,doc);docs=withContext(Dispatchers.IO){load(context, workspace)};if(selected?.folder==doc.folder)selected=docs.find{it.folder==doc.folder}}catch(e:Exception){status="OCR failed: ${e.message}"}finally{busy=false}}}){Text("Run offline OCR")}
        if(doc.ocrPages.isNotEmpty()) TextButton(enabled=!busy,onClick={busy=true;scope.launch{try{status=recognizeSparse(context,doc,true);docs=withContext(Dispatchers.IO){load(context, workspace)};if(selected?.folder==doc.folder)selected=docs.find{it.folder==doc.folder}}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}}}){Text("Re-run OCR (replaces OCR edits)")}
        TextButton(enabled=!busy,onClick={exportText=doc.pages.mapIndexed{i,t->"Page ${i+1}\n$t"}.joinToString("\n\n");export.launch(doc.name.substringBeforeLast('.')+".txt")}){Text("Export TXT")}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(enabled=!busy,onClick={page=0;selected=doc}){Text("Preview")}
            TextButton(enabled=!busy,onClick={busy=true; if(selected==doc)selected=null; scope.launch{try{val ok=withContext(Dispatchers.IO){doc.folder.deleteRecursively()}; docs=withContext(Dispatchers.IO){load(context, workspace)}; status=if(ok)"Removed" else "Could not remove document"}finally{busy=false}}}){Text("Remove")}
        }
    } } }
    selected?.let { doc ->
        Text(doc.name,style=MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ TextButton(enabled=!busy&&page>0,onClick={page--}){Text("Previous")}; Text("${page+1}/${doc.pages.size}"); TextButton(enabled=!busy&&page+1<doc.pages.size,onClick={page++}){Text("Next")} }
        Row { TextButton(onClick={textMode=false}){Text("Image")}; TextButton(onClick={textMode=true}){Text("Text")} }
        if(!textMode) bitmap?.let { Image(it.asImageBitmap(),contentDescription="PDF page ${page+1}",modifier=Modifier.fillMaxWidth()) }
        if(previewError.isNotBlank())Text("Preview unavailable: $previewError")
        if(textMode){
        if(page in doc.ocrPages) Text("Recognized text (OCR)")
        Text(if(doc.pages[page].isBlank())"No embedded text; OCR needed." else doc.pages[page].take(4000))
        if(doc.pages[page].length>4000)Text("Text preview limited to 4000 characters.")
        Row { TextButton(onClick={ val cm=context.getSystemService(android.content.ClipboardManager::class.java); cm.setPrimaryClip(android.content.ClipData.newPlainText("Page text",doc.pages[page])) }){Text("Copy")} ; TextButton(enabled=!busy,onClick={draft=doc.pages[page];editMode=true}){Text("Edit")} }
        if(editMode){ OutlinedTextField(draft,{draft=it},modifier=Modifier.fillMaxWidth()); Button(enabled=!busy,onClick={busy=true;scope.launch{try{withContext(Dispatchers.IO){val pages=doc.pages.toMutableList();pages[page]=draft;require(pages.sumOf{it.length}<=1000000);DocumentVault.write(doc.folder,"metadata.json",JSONObject().put("name",doc.name).put("pages",JSONArray(pages)).put("ocrPages",JSONArray(doc.ocrPages.sorted())).toString().toByteArray(Charsets.UTF_8))};docs=withContext(Dispatchers.IO){load(context, workspace)};selected=docs.find{it.folder==doc.folder};editMode=false}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}}}){Text("Save text")} }
        }
        TextButton(onClick={selected=null}){Text("Close preview")}
    }
}
