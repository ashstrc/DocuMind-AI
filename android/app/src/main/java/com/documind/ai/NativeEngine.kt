package com.documind.ai

import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.io.File
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

internal object NativeEngine {
    init { System.loadLibrary("documind_native") }
    external fun release()
    external fun run(path:String,prompt:ByteArray,sink:TokenSink):String
}
internal class TokenSink(private val cancelled:AtomicBoolean,private val update:(String)->Unit) {
    private val bytes=ByteArrayOutputStream()
    fun emit(piece:ByteArray):Boolean {
        if(cancelled.get()) return false
        if(piece.isNotEmpty()){bytes.write(piece);update(bytes.toString("UTF-8"))}
        return true
    }
}
internal fun modelFile(context:Context,mode:String)=File(context.filesDir,"models/${if(mode=="Fast") "fast" else "quality"}.gguf")
@Composable
fun ModelPanel(){ DownloadModels() }
internal fun checkMemory(context:Context,mode:String){val am=context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager;val info=ActivityManager.MemoryInfo();am.getMemoryInfo(info);require(!info.lowMemory && info.availMem/1048576 >= if(mode=="Fast") 850 else 1900){"Not enough available RAM. Close other apps or use Lite/Fast."}}
