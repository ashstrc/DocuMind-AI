package com.documind.ai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*
import java.io.File

private fun installModel(context:Context, mode:String, input:java.io.InputStream){
    val target=modelFile(context,mode); target.parentFile?.mkdirs()
    val temp=File(target.parentFile,target.name+".tmp")
    try {
        input.use { src -> temp.outputStream().use { out ->
            val header=ByteArray(4); java.io.DataInputStream(src).readFully(header)
            require(String(header,Charsets.US_ASCII)=="GGUF"){"Invalid GGUF header"};out.write(header)
            val buf=ByteArray(65536);var total=4L
            while(true){val n=src.read(buf);if(n<0)break;total+=n;require(total<=1600L*1048576){"Model too large"};out.write(buf,0,n)}
            require(total>100L*1048576){"Model file is incomplete"}
        }}
        require(temp.renameTo(target)){"Cannot activate model"}
    }finally{temp.delete()}
    context.getSharedPreferences("ai",0).edit().putString("mode",mode).apply()
}
@Composable
internal fun DownloadModels(){
    val context=LocalContext.current.applicationContext
    val dm=context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val prefs=context.getSharedPreferences("downloads",0)
    val scope=rememberCoroutineScope()
    var wifi by remember { mutableStateOf(prefs.getBoolean("wifi",true)) }
    var mode by remember { mutableStateOf("Fast") }
    var id by remember { mutableLongStateOf(prefs.getLong("id",-1)) }
    var status by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var diagnostics by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var candidates by remember { mutableStateOf<List<File>>(emptyList()) }
    pendingDelete?.let { m ->
        AlertDialog(onDismissRequest={pendingDelete=null}, title={Text("Delete $m model?")}, text={Text("You will need to download or import it again.")}, confirmButton={TextButton(onClick={if(modelFile(context,m).delete()){context.getSharedPreferences("ai",0).edit().putString("mode","Lite").apply();revision++;status="Removed $m"};pendingDelete=null}){Text("Delete")}}, dismissButton={TextButton(onClick={pendingDelete=null}){Text("Cancel")}})
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri ->
        if(uri!=null){busy=true;scope.launch {try{withContext(Dispatchers.IO){installModel(context,mode,requireNotNull(context.contentResolver.openInputStream(uri)))};status="Imported and selected $mode";revision++}catch(e:Exception){status=e.message?:"Import failed"}finally{busy=false}}}
    }
    LaunchedEffect(id){
        if(id<0)return@LaunchedEffect
        val job=id;val selected=prefs.getString("model","Fast")?:"Fast"
        while(true){
            var state=DownloadManager.STATUS_FAILED;var reason=0;var bytes=0L;var total=0L
            withContext(Dispatchers.IO){dm.query(DownloadManager.Query().setFilterById(job))?.use { c -> if(c.moveToFirst()){
                state=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));reason=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));bytes=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));total=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            }}}
            progress=if(total>0)(bytes.toFloat()/total).coerceIn(0f,1f) else 0f
            status=when(state){DownloadManager.STATUS_PAUSED->"Waiting for network / retry ($reason)";DownloadManager.STATUS_PENDING->"Queued";else->"$selected: ${bytes/1048576} MiB downloaded · ${(progress*100).toInt()}%"}
            if(state==DownloadManager.STATUS_SUCCESSFUL || state==DownloadManager.STATUS_FAILED){
                busy=true
                try{require(state==DownloadManager.STATUS_SUCCESSFUL){"Download failed ($reason). Retry."};status="Checking and installing $selected…";withContext(Dispatchers.IO){dm.openDownloadedFile(job).use { fd -> installModel(context,selected,java.io.FileInputStream(fd.fileDescriptor)) }};status="$selected installed and selected";revision++}catch(e:CancellationException){throw e}catch(e:Exception){status=e.message?:"Installation failed"}finally{busy=false}
                if(status=="$selected installed and selected") dm.remove(job);prefs.edit().remove("id").apply();id=-1;break
            };delay(700)
        }
    }
    Info("Lite","Ready · No download required")
    Row { Switch(checked=wifi,onCheckedChange={wifi=it;prefs.edit().putBoolean("wifi",it).apply()},enabled=id<0&&!busy);Text("Wi-Fi only",Modifier.padding(12.dp)) }
    for(m in listOf("Fast","Quality")){
        val file=remember(revision,m){modelFile(context,m)}
        val installed=file.isFile
        Info(m,if(installed) "Installed · ${file.length()/1048576} MiB" else if(m=="Fast") "Qwen2.5 0.5B · ~500 MB" else "Qwen2.5 1.5B · ~1.2 GB")
        Button(enabled=id<0&&!busy,onClick={
            try{
                val size=if(m=="Fast") "0.5" else "1.5"
                val repo="Qwen/Qwen2.5-$size"+"B-Instruct-GGUF"
                val name="qwen2.5-$size"+"b-instruct-q4_k_m.gguf"
                require(context.filesDir.usableSpace>if(m=="Fast") 1100L*1048576 else 2600L*1048576){"Not enough free storage"}
                val req=DownloadManager.Request(Uri.parse("https://huggingface.co/$repo/resolve/main/$name")).setTitle("DocuMind $m model").setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE).setAllowedOverMetered(!wifi).setAllowedOverRoaming(false).setDestinationInExternalFilesDir(context,Environment.DIRECTORY_DOWNLOADS,"$m-${System.currentTimeMillis()}.gguf")
                if(wifi)req.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)
                id=dm.enqueue(req);prefs.edit().putLong("id",id).putString("model",m).apply();status="Queued"
            }catch(e:Exception){status=e.message?:"Download could not start"}
        }){Text(if(installed) "Download again" else "Download $m model")}
        if(installed) Row { OutlinedButton(enabled=!busy&&id<0,onClick={context.getSharedPreferences("ai",0).edit().putString("mode",m).apply();status="$m selected"}){Text("Use")};OutlinedButton(enabled=!busy&&id<0,onClick={pendingDelete=m}){Text("Delete")} }
        OutlinedButton(enabled=id<0&&!busy,onClick={mode=m;picker.launch(arrayOf("*/*"))}){Text("Import custom $m GGUF")}
    }
    if(id>=0){LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth());OutlinedButton(enabled=!busy,onClick={dm.remove(id);prefs.edit().remove("id").apply();id=-1;status="Cancelled"}){Text("Cancel download")}}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    OutlinedButton(enabled=!busy,onClick={scope.launch {
        val result=withContext(Dispatchers.IO){
            val dir=context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            val external=dir?.listFiles()
            val found=external.orEmpty().filter{it.isFile && it.extension.equals("gguf",true)}
            val report=listOf("Internal: "+modelFile(context,"Fast").parentFile?.absolutePath,
                "Fast: "+modelFile(context,"Fast").length()+" bytes",
                "Quality: "+modelFile(context,"Quality").length()+" bytes",
                "External: "+(dir?.absolutePath?:"Unavailable"),
                if(external==null) "External listing unavailable" else "External files: ${external.size}",
                "GGUF candidates: ${found.size}").joinToString("\n")
            report to found
        };diagnostics=result.first;candidates=result.second;revision++
    }}){Text("Check model storage")}
    if(diagnostics.isNotBlank()) Text(diagnostics)
    for(candidate in candidates){
        Text("${candidate.name} · ${candidate.length()/1048576} MiB (unverified)")
        val selected=when{candidate.name.startsWith("Fast-")->"Fast";candidate.name.startsWith("Quality-")->"Quality";else->null}
        if(selected!=null) OutlinedButton(enabled=!busy&&id<0&&!modelFile(context,selected).exists(),onClick={busy=true;scope.launch{try{withContext(Dispatchers.IO){require(!modelFile(context,selected).exists());installModel(context,selected,candidate.inputStream())};revision++;status="Recovered $selected; test inference before use"}catch(e:Exception){status=e.message?:"Recovery failed"}finally{busy=false}}}){Text("Recover $selected")}
    }
    Text(status)
    Text("Internet is used for model downloads only. Documents and inference stay local.")
}
