package com.documind.ai
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.*
@Composable internal fun CropEditor(bitmap:Bitmap,onApply:(Bitmap)->Unit,onCancel:()->Unit,autoCrop:Boolean=true){
 val points=remember(bitmap){mutableStateListOf<Offset>().apply { val c=if(autoCrop)bitmapBounds(bitmap)?.corners else null;addAll(if(c!=null)(0..3).map{Offset((c[it*2]+(c[it*2]-.5f)*.06f).coerceIn(0f,1f),(c[it*2+1]+(c[it*2+1]-.5f)*.06f).coerceIn(0f,1f))} else listOf(Offset(0f,0f),Offset(1f,0f),Offset(1f,1f),Offset(0f,1f))) }}
 var filter by remember{mutableStateOf("Original")}
 var error by remember{mutableStateOf("")}
 Text("Drag four corners to the document edges")
 Canvas(Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat()/bitmap.height).pointerInput(bitmap){var active=0;detectDragGestures(onDragStart={p->active=points.indices.minByOrNull{(Offset(points[it].x*size.width,points[it].y*size.height)-p).getDistance()}?:0}){change,delta->change.consume();val p=points[active];points[active]=Offset((p.x+delta.x/size.width).coerceIn(0f,1f),(p.y+delta.y/size.height).coerceIn(0f,1f))}}){
 drawImage(bitmap.asImageBitmap(),dstSize=IntSize(size.width.toInt(),size.height.toInt()))
 val p=points.map{Offset(it.x*size.width,it.y*size.height)}
 for(i in p.indices){drawLine(Color.Cyan,p[i],p[(i+1)%4],3f);drawCircle(Color.Cyan,12f,p[i])}
 }
 Text("Filter: $filter"); Row { listOf("Original","Enhanced","Grayscale","Black & white").forEach { mode -> TextButton(onClick={filter=mode},modifier=Modifier.weight(1f)){Text(mode)} } }
 Row { Button(onClick={try{val p=points.map{Offset(it.x*bitmap.width,it.y*bitmap.height)};val cross=p.indices.map{i->val a=p[(i+1)%4]-p[i];val b=p[(i+2)%4]-p[(i+1)%4];a.x*b.y-a.y*b.x};require(cross.all{it>0}){"Corners must form a convex rectangle-like shape"};val w=maxOf((p[1]-p[0]).getDistance(),(p[2]-p[3]).getDistance()).toInt().coerceIn(1,1600);val h=maxOf((p[3]-p[0]).getDistance(),(p[2]-p[1]).getDistance()).toInt().coerceIn(1,1600);require(w>=32&&h>=32);val m=Matrix();check(m.setPolyToPoly(p.flatMap{listOf(it.x,it.y)}.toFloatArray(),0,floatArrayOf(0f,0f,w.toFloat(),0f,w.toFloat(),h.toFloat(),0f,h.toFloat()),0,4));val out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);val paint=Paint(Paint.FILTER_BITMAP_FLAG);android.graphics.Canvas(out).drawBitmap(bitmap,m,paint);onApply(scanFilter(out,filter))}catch(e:Exception){error=e.message.orEmpty()}}){Text("Apply crop")};TextButton(onClick=onCancel){Text("Cancel")} }
 if(error.isNotBlank())Text(error)
}
