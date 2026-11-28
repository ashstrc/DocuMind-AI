package com.documind.ai
import android.graphics.*
import kotlin.math.*
import org.opencv.android.OpenCVLoader
import org.opencv.core.*
import org.opencv.imgproc.Imgproc

internal data class ScanBounds(val corners:FloatArray,val sharpness:Float,val light:Float)
private val cvReady by lazy { runCatching { OpenCVLoader.initLocal() }.getOrDefault(false) }
internal fun detectPage(a:IntArray,w:Int,h:Int):ScanBounds? {
 if(!cvReady || w<32 || h<32 || a.size!=w*h)return null
 val gray=Mat(h,w,CvType.CV_8UC1);val blur=Mat();val edges=Mat();val hierarchy=Mat();val kernel=Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(3.0,3.0));val contours=ArrayList<MatOfPoint>()
 try {
  gray.put(0,0,ByteArray(a.size){a[it].toByte()});Imgproc.GaussianBlur(gray,blur,Size(5.0,5.0),0.0);Imgproc.Canny(blur,edges,30.0,90.0);Imgproc.morphologyEx(edges,edges,Imgproc.MORPH_CLOSE,kernel)
  Imgproc.findContours(edges,contours,hierarchy,Imgproc.RETR_LIST,Imgproc.CHAIN_APPROX_SIMPLE)
  var best=0.0;var corners:FloatArray?=null
  for(contour in contours){val curve=MatOfPoint2f(*contour.toArray());val approx=MatOfPoint2f();try{
   Imgproc.approxPolyDP(curve,approx,0.025*Imgproc.arcLength(curve,true),true);val p=approx.toArray();if(p.size!=4)continue
   val area=abs(Imgproc.contourArea(approx));if(area< w*h*0.12 || area> w*h*0.96 || area<=best)continue
   val cx=p.map{it.x}.average();val cy=p.map{it.y}.average();val ordered=p.sortedBy{atan2(it.y-cy,it.x-cx)};val start=ordered.indices.minByOrNull{ordered[it].x+ordered[it].y}?:0;val q=(0..3).map{ordered[(start+it)%4]}
   if(q.any{it.x<2||it.y<2||it.x>w-3||it.y>h-3})continue
   val convex=MatOfPoint(*q.toTypedArray());val valid=try{Imgproc.isContourConvex(convex)}finally{convex.release()};if(!valid)continue
   if(q.indices.any{i->val u=q[(i+1)%4];val v=q[i];hypot(u.x-v.x,u.y-v.y)<minOf(w,h)*0.15})continue
   best=area;corners=q.flatMap{listOf((it.x/w).toFloat(),(it.y/h).toFloat())}.toFloatArray()
  }finally{curve.release();approx.release()}}
  val c=corners?:return null;var sharp=0.0;var n=0;for(y in 1 until h-1)for(x in 1 until w-1){val i=y*w+x;val v=4*a[i]-a[i-1]-a[i+1]-a[i-w]-a[i+w];sharp+=v.toDouble()*v;n++}
  return ScanBounds(c,(sharp/n).toFloat(),a.average().toFloat())
 }finally{contours.forEach{it.release()};gray.release();blur.release();edges.release();hierarchy.release();kernel.release()}
}
internal fun bitmapBounds(b:Bitmap):ScanBounds? {val w=160;val h=(b.height*160f/b.width).toInt().coerceIn(32,320);val s=Bitmap.createScaledBitmap(b,w,h,true);val a=IntArray(w*h);s.getPixels(a,0,w,0,0,w,h);if(s!==b)s.recycle();return detectPage(a.map{(Color.red(it)*30+Color.green(it)*59+Color.blue(it)*11)/100}.toIntArray(),w,h)}
internal fun rectify(b:Bitmap,c:FloatArray):Bitmap {val p=c.mapIndexed{i,v->v*if(i%2==0)b.width else b.height}.toFloatArray();fun dist(i:Int,j:Int):Float { return hypot(p[i*2]-p[j*2],p[i*2+1]-p[j*2+1]) };val w=maxOf(dist(0,1),dist(2,3)).toInt().coerceIn(32,1600);val h=maxOf(dist(0,3),dist(1,2)).toInt().coerceIn(32,1600);val m=Matrix();check(m.setPolyToPoly(p,0,floatArrayOf(0f,0f,w.toFloat(),0f,w.toFloat(),h.toFloat(),0f,h.toFloat()),0,4));return Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).also{Canvas(it).drawBitmap(b,m,Paint(Paint.FILTER_BITMAP_FLAG))}}
internal fun scanFilter(b:Bitmap,mode:String):Bitmap {if(mode=="Original")return b;val w=b.width;val h=b.height;val a=IntArray(w*h);b.getPixels(a,0,w,0,0,w,h);val gray=a.map{(Color.red(it)*30+Color.green(it)*59+Color.blue(it)*11)/100}.toIntArray();val stride=w+1;val sum=LongArray(stride*(h+1));for(y in 0 until h){var row=0L;for(x in 0 until w){row+=gray[y*w+x];sum[(y+1)*stride+x+1]=sum[y*stride+x+1]+row}};val r= maxOf(12,w/24);for(y in 0 until h)for(x in 0 until w){val i=y*w+x;val x0=maxOf(0,x-r);val x1=minOf(w,x+r+1);val y0=maxOf(0,y-r);val y1=minOf(h,y+r+1);val bg=(sum[y1*stride+x1]-sum[y0*stride+x1]-sum[y1*stride+x0]+sum[y0*stride+x0]).toFloat()/((x1-x0)*(y1-y0));val v=when(mode){"Grayscale"->gray[i];"Black & white"->if(gray[i]<bg-18)0 else 255;else->(gray[i]*235f/maxOf(45f,bg)).toInt().coerceIn(0,255)};a[i]=Color.rgb(v,v,v)};return Bitmap.createBitmap(a,w,h,Bitmap.Config.ARGB_8888)}
