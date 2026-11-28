package com.documind.ai
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color as UiColor
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.camera.view.transform.CoordinateTransform
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import java.io.File

@androidx.annotation.OptIn(androidx.camera.view.TransformExperimental::class)
@Composable
fun ScannerPanel(enabled:Boolean,onSaved:()->Unit,workspace:String){
 val context=LocalContext.current
 val owner=LocalLifecycleOwner.current
 val scope=rememberCoroutineScope()
 var open by remember { mutableStateOf(false) }
 var camera by remember { mutableStateOf(false) }
 var busy by remember { mutableStateOf(false) }
 var status by remember { mutableStateOf("") }
 var auto by remember { mutableStateOf(true) }
 var autoCrop by remember { mutableStateOf(true) }
 var hint by remember { mutableStateOf("Align document") }
 var editing by remember { mutableIntStateOf(-1) }
 val pages=remember { mutableStateListOf<Bitmap>() }
 val capture=remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
 val view=remember { PreviewView(context).apply { implementationMode=PreviewView.ImplementationMode.COMPATIBLE } }
 val executor=remember { context.mainExecutor }
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ camera=it; if(!it)status="Camera permission denied" }
 fun add(uri:Uri){
  val crop=autoCrop
  busy=true
  scope.launch { try { val bitmap=withContext(Dispatchers.IO){ ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)){ decoder,info,_ -> val scale=minOf(1f,1600f/maxOf(info.size.width,info.size.height)); decoder.setTargetSize((info.size.width*scale).toInt().coerceAtLeast(1),(info.size.height*scale).toInt().coerceAtLeast(1)); decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE }.let { b -> b } }; if(pages.size<10){pages.add(bitmap);editing=pages.lastIndex;view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)} }catch(e:Exception){status=e.message.orEmpty()}finally{if(uri.scheme=="file") uri.path?.let{File(it).delete()};busy=false} }
 }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ it?.let{add(it)} }
 Button(enabled=enabled&&!busy,onClick={open=!open; if(!open)camera=false}){Text(if(open)"Hide scanner" else "Scan document")}
 if(open){
  Row{Switch(checked=autoCrop,onCheckedChange={autoCrop=it});Text("Auto crop (review before saving)")}
  Text("Scanner · ${pages.size}/10 pages")
  Row { TextButton(enabled=!busy&&editing<0&&pages.size<10,onClick={if(context.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)camera=true else permission.launch(Manifest.permission.CAMERA)}){Text("Camera")}; TextButton(enabled=!busy&&editing<0&&pages.size<10,onClick={camera=false;picker.launch("image/*")}){Text("Import image")} }
  if(camera){
   var ready by remember { mutableStateOf(false) }
   var outline by remember { mutableStateOf<FloatArray?>(null) }
   var progress by remember { mutableFloatStateOf(0f) }
   var quality by remember { mutableIntStateOf(0) }
   val tint=when { busy || quality==2 -> UiColor(0xFF22C55E); quality==1 -> UiColor(0xFFFFC107); else -> UiColor(0xFFEF4444) }
   fun shoot(){if(!ready||busy||pages.size>=10)return;busy=true;val file=File.createTempFile("capture-",".jpg",context.cacheDir);capture.targetRotation=view.display?.rotation?:0;capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(),executor,object:ImageCapture.OnImageSavedCallback{override fun onImageSaved(result:ImageCapture.OutputFileResults){camera=false;add(Uri.fromFile(file))};override fun onError(error:ImageCaptureException){file.delete();busy=false;status=error.message.orEmpty()}})}
   val shootNow by rememberUpdatedState(newValue={shoot()})
   val autoNow by rememberUpdatedState(auto)
   DisposableEffect(owner){
    val future=ProcessCameraProvider.getInstance(context);val active=java.util.concurrent.atomic.AtomicBoolean(true)
    val worker=java.util.concurrent.Executors.newSingleThreadExecutor()
    val analysis=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setTargetResolution(android.util.Size(320,240)).build()
    var last=0L;var stable=0L;var previous:FloatArray?=null
    analysis.setAnalyzer(worker){frame->
     try {
      val now=android.os.SystemClock.elapsedRealtime()
      if(now-last>=250){
       last=now
       val plane=frame.planes[0]; val w=frame.width; val h=frame.height
       val sw=320; val sh=(h*320f/w).toInt().coerceIn(32,640)
       val a=IntArray(sw*sh){i->val x=(i%sw)*w/sw;val y=(i/sw)*h/sh;plane.buffer.get(plane.buffer.position()+y*plane.rowStride+x*plane.pixelStride).toInt() and 255}
       val result=detectPage(a,sw,sh)
       val good=result!=null&&result.sharpness>18&&result.light in 30f..245f
       val c=result?.corners; val old=previous
       val steady=good&&old!=null&&c!=null&&c.indices.all{k->kotlin.math.abs(c[k]-old[k])<.045f}
       if(!steady)stable=now
       previous=if(good)c else null
       val elapsed=if(steady)(now-stable).coerceIn(0L,1000L) else 0L
       val fire=steady&&elapsed>=1000
       val rotation=frame.imageInfo.rotationDegrees
       val source=runCatching { ImageProxyTransformFactory().apply{setUsingRotationDegrees(true)}.getOutputTransform(frame) }.getOrNull()
       val points=c?.let{q->FloatArray(8){i->val x=q[i/2*2]*w;val y=q[i/2*2+1]*h;val pair=when(rotation){90->(h-y) to x;180->(w-x) to (h-y);270->y to (w-x);else->x to y};if(i%2==0)pair.first else pair.second}}
       if(fire)stable=now
       executor.execute{if(active.get()&&!busy){
        outline=try{val target=view.outputTransform;if(points!=null&&target!=null&&source!=null){CoordinateTransform(source,target).mapPoints(points);points}else null}catch(e:Exception){null}
        progress=if(good)elapsed/1000f else 0f
        quality=if(fire)2 else if(good)1 else 0
        hint=when{result==null->"No complete outline · move back to show all four corners";result.light !in 30f..245f->"Improve lighting";result.sharpness<=18->"Image blurry · hold steady";!autoNow->"Document detected · tap capture";fire->"Capturing now…";else->"Hold still · ${String.format(java.util.Locale.US,"%.1f",(1000-elapsed)/1000f)} s"}
        if(fire&&autoNow)shootNow()
       }}
      }
     }catch(e:Exception){executor.execute{if(active.get()){outline=null;progress=0f;quality=0;hint="Analysis error: ${e.message}"}}}finally{frame.close()}
    }
    future.addListener({if(active.get())try{val provider=future.get();val preview=Preview.Builder().build().also{it.setSurfaceProvider(view.surfaceProvider)};provider.unbindAll();provider.bindToLifecycle(owner,CameraSelector.DEFAULT_BACK_CAMERA,preview,capture,analysis);ready=true}catch(e:Exception){status=e.message.orEmpty()}},executor)
    onDispose{active.set(false);analysis.clearAnalyzer();if(future.isDone)runCatching{future.get().unbindAll()};worker.shutdown()}
   }
   Row{Switch(checked=auto,onCheckedChange={auto=it});Text("Auto capture")}
   Text(if(busy)"Capturing…" else hint,color=tint)
   Box(Modifier.fillMaxWidth().height(300.dp).clipToBounds()){
    AndroidView(factory={view},modifier=Modifier.fillMaxSize().clipToBounds())
    Canvas(Modifier.matchParentSize()){
     val p=outline
     if(p!=null){val path=Path().apply{moveTo(p[0],p[1]);for(i in 1..3)lineTo(p[i*2],p[i*2+1]);close()};drawPath(path,tint,style=Stroke(width=3.dp.toPx()));for(i in 0..3)drawCircle(tint,4.dp.toPx(),Offset(p[i*2],p[i*2+1]))}
     else { /* No detected outline: show instructions rather than a misleading rectangle. */ }
    }
   }
   Text(if(busy) "Capturing…" else hint, color=tint)
   if(auto) LinearProgressIndicator(progress={if(busy)1f else progress},modifier=Modifier.fillMaxWidth(),color=tint)
   Button(enabled=ready&&!busy&&pages.size<10,onClick={shoot()}){Text("Capture page")}
   TextButton(onClick={camera=false}){Text("Close camera")}
  }
  if(editing in pages.indices) CropEditor(pages[editing], { result -> pages[editing]=result; editing=-1 }, { editing=-1 }, autoCrop)
  pages.toList().forEachIndexed{i,bitmap-> Image(bitmap.asImageBitmap(),"Scan page ${i+1}",Modifier.fillMaxWidth().height(180.dp));Row{TextButton(enabled=!busy,onClick={pages[i]=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,Matrix().apply{postRotate(90f)},true)}){Text("Rotate")};TextButton(enabled=!busy,onClick={editing=i}){Text("Crop")};TextButton(enabled=!busy,onClick={editing=-1;pages.removeAt(i)}){Text("Remove / retake")}} }
  Button(enabled=!busy&&editing<0&&pages.isNotEmpty(),onClick={camera=false;busy=true;val snapshot=pages.toList();scope.launch{try{withContext(Dispatchers.IO){val file=File.createTempFile("scan-",".pdf",context.cacheDir);try{val pdf=PdfDocument();try{snapshot.forEachIndexed{i,b->val p=pdf.startPage(PdfDocument.PageInfo.Builder(b.width,b.height,i+1).create());p.canvas.drawBitmap(b,0f,0f,null);pdf.finishPage(p)};file.outputStream().use{pdf.writeTo(it)}}finally{pdf.close()};importPdf(context,Uri.fromFile(file),"Scan-${System.currentTimeMillis()}.pdf",workspace)}finally{file.delete()}};pages.clear();open=false;onSaved()}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}}}){Text("Save as PDF")}
  if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
  if(status.isNotBlank())Text(status)
 }
}
