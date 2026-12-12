package com.studyvault.offline;

import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import android.view.*;
import android.widget.OverScroller;
import java.io.File;
import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Continuous document coordinates; only visible source strips are decoded.
 * No full-length bitmap, OCR, output resampling or external library. */
final class LessonView extends View {
 private final File[] files;
 private final int[] widths,heights;
 private final double[] starts;
 private final double total;
 private final int sourceWidth;
 private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
 private final RectF dest=new RectF();
 private final LruCache<Integer,Bitmap> cache;
 private final HashSet<Integer> pending=new HashSet<>();
 private final ExecutorService decoder=Executors.newSingleThreadExecutor();
 private final OverScroller scroller;
 private final ScaleGestureDetector scale;
 private final GestureDetector gestures;
 private final File dir;
 private boolean released=false;
 private float zoom=1f;
 private double offsetY=0,offsetX=0;
 private double restoredFraction=0;

 LessonView(Context context,File d){
  super(context);dir=d;files=Archive.pages(d);widths=new int[files.length];heights=new int[files.length];starts=new double[files.length+1];
  int maxWidth=1;
  for(int i=0;i<files.length;i++){
   BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(files[i].getPath(),o);
   widths[i]=Math.max(1,o.outWidth);heights[i]=Math.max(1,o.outHeight);maxWidth=Math.max(maxWidth,widths[i]);
   starts[i+1]=starts[i]+heights[i];
  }
  sourceWidth=maxWidth;total=starts[files.length];
  int budget=(int)Math.min(32L*1024*1024,Math.max(8L*1024*1024,Runtime.getRuntime().maxMemory()/10));
  cache=new LruCache<Integer,Bitmap>(budget){@Override protected int sizeOf(Integer key,Bitmap value){return value.getAllocationByteCount();}};
  scroller=new OverScroller(context);
  try{restoredFraction=Math.max(0,Math.min(1,Double.parseDouble(Archive.read(dir,"reading","0"))));}catch(Exception ignored){}
  scale=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   @Override public boolean onScaleBegin(ScaleGestureDetector d){scroller.forceFinished(true);return true;}
   @Override public boolean onScale(ScaleGestureDetector d){setZoom(zoom*d.getScaleFactor(),d.getFocusX(),d.getFocusY());return true;}
  });
  gestures=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
   @Override public boolean onDown(android.view.MotionEvent e){scroller.forceFinished(true);return true;}
   @Override public boolean onScroll(android.view.MotionEvent a,android.view.MotionEvent b,float x,float y){if(!scale.isInProgress()){offsetX+=x;offsetY+=y;clamp();invalidate();}return true;}
   @Override public boolean onFling(android.view.MotionEvent a,android.view.MotionEvent b,float vx,float vy){if(scale.isInProgress())return false;scroller.fling((int)offsetX,(int)offsetY,(int)-vx,(int)-vy,0,(int)Math.min(Integer.MAX_VALUE,maxX()),0,(int)Math.min(Integer.MAX_VALUE,maxY()));postInvalidateOnAnimation();return true;}
   @Override public boolean onDoubleTap(android.view.MotionEvent e){setZoom(zoom>1.1f?1f:2f,e.getX(),e.getY());return true;}
  });
  setContentDescription("Continuous offline lesson. Scroll, pinch to zoom, or double tap.");
  setFocusable(true);
 }
 private double factor(){return Math.max(.001,getWidth()/(double)sourceWidth)*zoom;}
 private double maxY(){return Math.max(0,total*factor()-getHeight());}
 private double maxX(){return Math.max(0,sourceWidth*factor()-getWidth());}
 private void clamp(){offsetY=Math.max(0,Math.min(maxY(),offsetY));offsetX=Math.max(0,Math.min(maxX(),offsetX));}
 private void setZoom(float next,float x,float y){double old=factor();zoom=Math.max(1,Math.min(5,next));double ratio=factor()/old;offsetX=(offsetX+x)*ratio-x;offsetY=(offsetY+y)*ratio-y;clamp();invalidate();}
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){if(ow==0){offsetY=restoredFraction*maxY();}else if(ow>0){offsetX*=w/(double)ow;offsetY*=w/(double)ow;}clamp();}
 private int firstVisible(double y){int a=0,b=files.length;while(a<b){int m=(a+b)>>>1;if(starts[m+1]<=y)a=m+1;else b=m;}return a;}
 private void request(int index){
  if(released||index<0||index>=files.length||cache.get(index)!=null||pending.contains(index)||pending.size()>=5)return;
  pending.add(index);
  decoder.execute(()->{
   Bitmap bmp=null;try{bmp=BitmapFactory.decodeFile(files[index].getPath());}catch(OutOfMemoryError ignored){}
   final Bitmap value=bmp;
   post(()->{pending.remove(index);if(released){if(value!=null)value.recycle();return;}if(value!=null)cache.put(index,value);invalidate();});
  });
 }
 @Override protected void onDraw(Canvas canvas){
  super.onDraw(canvas);canvas.drawColor(0xff181b1a);if(files.length==0)return;
  double f=factor(),end=(offsetY+getHeight())/f;
  int first=firstVisible(offsetY/f),last=first;
  for(int i=first;i<files.length&&starts[i]<end;i++){
   last=i;float left=(float)((sourceWidth-widths[i])*f/2-offsetX),top=(float)(starts[i]*f-offsetY);
   dest.set(left,top,left+(float)(widths[i]*f),(float)(starts[i+1]*f-offsetY));
   Bitmap bmp=cache.get(i);
   if(bmp!=null&&!bmp.isRecycled())canvas.drawBitmap(bmp,null,dest,paint);
   else{paint.setColor(0xff252b28);canvas.drawRect(dest,paint);request(i);}
  }
  request(last+1);
  if(maxY()>0){float h=Math.max(24f,(float)(getHeight()*getHeight()/(total*f))),y=(float)((getHeight()-h)*offsetY/maxY());paint.setColor(0xff81938a);canvas.drawRoundRect(getWidth()-5,y,getWidth()-2,y+h,2,2,paint);}
 }
 @Override public boolean onTouchEvent(android.view.MotionEvent e){
  scale.onTouchEvent(e);if(!scale.isInProgress()&&e.getPointerCount()==1)gestures.onTouchEvent(e);
  if(e.getActionMasked()==MotionEvent.ACTION_UP){performClick();savePosition();}
  return true;
 }
 @Override public boolean performClick(){super.performClick();return true;}
 @Override public void computeScroll(){if(scroller.computeScrollOffset()){offsetX=scroller.getCurrX();offsetY=scroller.getCurrY();clamp();postInvalidateOnAnimation();}}
 private void savePosition(){Archive.write(dir,"reading",Double.toString(maxY()==0?0:offsetY/maxY()));}
 @Override protected void onDetachedFromWindow(){savePosition();released=true;decoder.shutdownNow();cache.evictAll();super.onDetachedFromWindow();}
}
