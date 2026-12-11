package com.studyvault.offline;
import android.accessibilityservice.*;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;

public final class CaptureService extends AccessibilityService{
 private final Handler main=new Handler(Looper.getMainLooper());
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private WindowManager wm; private TextView bubble;private WindowManager.LayoutParams lp;
 private volatile Session active;private volatile boolean destroyed;
 private SharedPreferences prefs;
 private final Runnable refreshTask=this::refresh;
 private final Runnable heartbeat=new Runnable(){public void run(){if(destroyed)return;refresh();main.postDelayed(this,1500);}};
 private static class Session{
  final String pkg; final int windowId,rotation; final Rect area;final File dir;final int delay;
  volatile boolean closed;Bitmap prev;int count,unchanged,retries;
  Session(String p,int id,int rot,Rect a,File d,int wait){pkg=p;windowId=id;rotation=rot;area=a;dir=d;delay=wait;}
 }
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 @Override protected void onServiceConnected(){wm=getSystemService(WindowManager.class);prefs=getSharedPreferences("settings",0);prefs.registerOnSharedPreferenceChangeListener(listener);android.util.Log.i("StudyVault","Accessibility connected");main.removeCallbacks(heartbeat);main.post(heartbeat);}
 private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->main.post(this::refresh);
 @Override public void onAccessibilityEvent(AccessibilityEvent e){if(!main.hasCallbacks(refreshTask))main.postDelayed(refreshTask,120);}
 private boolean allowed(String pkg){return pkg!=null&&!pkg.equals(getPackageName())&&!pkg.equals("android")&&!pkg.equals("com.android.systemui")&&!pkg.equals("com.android.settings")&&!pkg.contains("permissioncontroller")&&!pkg.contains("launcher");}
 private String pkg(AccessibilityNodeInfo root){return root==null||root.getPackageName()==null?null:root.getPackageName().toString();}
 private boolean target(Session s){AccessibilityNodeInfo n=getRootInActiveWindow();try{return n!=null&&s.pkg.equals(pkg(n))&&n.getWindowId()==s.windowId&&rotation()==s.rotation;}finally{if(n!=null)n.recycle();}}
 private int rotation(){return wm.getDefaultDisplay().getRotation();}
 private void refresh(){if(destroyed||wm==null)return;AccessibilityNodeInfo n=getRootInActiveWindow();String p;try{p=pkg(n);}finally{if(n!=null)n.recycle();}
  if(p==null)return;
  if(active!=null&&!target(active))finish(active,"Interrupted: app/window or orientation changed. Review saved portion.");
  if(prefs.getBoolean("enabled",true)&&allowed(p)){if(bubble==null)show();}else{if(active!=null)finish(active,"Capture disabled. Saved portion retained.");hide();}
 }
 private void show(){
  bubble=new TextView(this);bubble.setText(active==null?"↓":"■");bubble.setTextSize(26);bubble.setTextColor(Color.WHITE);bubble.setGravity(Gravity.CENTER);bubble.setContentDescription(active==null?"Start capture":"Stop and save");
  GradientDrawable bg=new GradientDrawable();bg.setColor(0xff176d60);bg.setCornerRadius(dp(26));bubble.setBackground(bg);bubble.setElevation(dp(6));
  lp=new WindowManager.LayoutParams(dp(52),dp(52),WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
  lp.gravity=Gravity.TOP|Gravity.LEFT;Rect r=wm.getCurrentWindowMetrics().getBounds();lp.x=Math.max(0,Math.min(r.width()-dp(52),prefs.getInt("bubbleX",r.width()-dp(60))));lp.y=Math.max(0,Math.min(r.height()-dp(52),prefs.getInt("bubbleY",dp(200))));
  bubble.setOnTouchListener(new View.OnTouchListener(){float x,y;int sx,sy;boolean moved;public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:x=e.getRawX();y=e.getRawY();sx=lp.x;sy=lp.y;moved=false;return true;
   case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-x,dy=e.getRawY()-y;if(Math.abs(dx)+Math.abs(dy)>dp(8))moved=true;if(moved&&bubble!=null){Rect r=wm.getCurrentWindowMetrics().getBounds();lp.x=Math.max(0,Math.min(r.width()-dp(52),sx+(int)dx));lp.y=Math.max(0,Math.min(r.height()-dp(52),sy+(int)dy));wm.updateViewLayout(bubble,lp);}return true;
   case MotionEvent.ACTION_UP:if(!moved)v.performClick();else prefs.edit().putInt("bubbleX",lp.x).putInt("bubbleY",lp.y).apply();return true;
   case MotionEvent.ACTION_CANCEL:return true;default:return true;}}});
  bubble.setOnClickListener(v->{if(active!=null)finish(active,"Stopped by user. Review saved portion.");else start();});
  try{wm.addView(bubble,lp);android.util.Log.i("StudyVault","Floating button attached");}catch(RuntimeException e){android.util.Log.e("StudyVault","Cannot attach overlay",e);bubble=null;}
 }
 private void hide(){if(bubble!=null){try{wm.removeView(bubble);}catch(Exception ignored){}bubble=null;}}
 // Inspect geometry only. Never read or store accessibility text. Bound the traversal.
 private static void findScroll(AccessibilityNodeInfo node,Rect limit,Rect best,int[] budget){
  if(node==null||budget[0]--<=0)return;
  if(node.isVisibleToUser()&&node.isScrollable()){
   Rect r=new Rect();node.getBoundsInScreen(r);if(r.intersect(limit)&&r.width()>=limit.width()/3&&r.height()>=limit.height()/4&&(long)r.width()*r.height()>(long)best.width()*best.height())best.set(r);
  }
  for(int i=0;i<node.getChildCount()&&budget[0]>0;i++){AccessibilityNodeInfo c=node.getChild(i);if(c!=null)try{findScroll(c,limit,best,budget);}finally{c.recycle();}}
 }
 private Rect area(AccessibilityNodeInfo n){
  WindowMetrics metrics=wm.getCurrentWindowMetrics();Rect screen=new Rect(metrics.getBounds());android.graphics.Insets bars=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
  screen.left+=bars.left;screen.top+=bars.top;screen.right-=bars.right;screen.bottom-=bars.bottom;
  Rect root=new Rect();n.getBoundsInScreen(root);if(!root.intersect(screen))return new Rect();
  Rect best=new Rect();if(prefs.getBoolean("autoCrop",true))findScroll(n,root,best,new int[]{500});
  if(!best.isEmpty())return best;
  root.top+=dp(prefs.getInt("top",56));root.bottom-=dp(prefs.getInt("bottom",72));return root;
 }
 private void start(){
  if(active!=null||destroyed)return;AccessibilityNodeInfo n=getRootInActiveWindow();if(n==null)return;
  try{
   String p=pkg(n);if(!allowed(p))return;
   Rect crop=area(n);if(crop.width()<dp(120)||crop.height()<dp(160)){toast("Capture area too small. Adjust margins.");return;}
   File d=new File(Archive.root(this),"Capture-"+System.currentTimeMillis());if(!d.mkdir()){toast("Cannot create archive");return;}
   Session s=new Session(p,n.getWindowId(),rotation(),crop,d,prefs.getInt("delay",1400));active=s;Archive.write(d,"status","In progress / incomplete");Archive.write(d,"source",p);Archive.write(d,"area",crop.flattenToString());
   if(bubble!=null){bubble.setText("■");bubble.setContentDescription("Stop and save");}main.postDelayed(()->capture(s),350);
  }finally{n.recycle();}
 }
 private boolean valid(Session s){return active==s&&!s.closed&&!destroyed;}
 private void capture(Session s){
  if(!valid(s))return;if(!target(s)){finish(s,"Window changed. Saved portion retained.");return;}
  if(bubble!=null)bubble.setVisibility(View.INVISIBLE);
  main.postDelayed(()->{
   if(!valid(s))return;if(!target(s)){finish(s,"Window changed.");return;}
   try{takeScreenshot(Display.DEFAULT_DISPLAY,worker,new TakeScreenshotCallback(){
    @Override public void onSuccess(ScreenshotResult r){
     android.hardware.HardwareBuffer buf=r.getHardwareBuffer();Bitmap hw=null,frame=null,crop=null;
     try{if(!valid(s))return;if(!target(s)){main.post(()->finish(s,"Window changed while capturing. Saved portion retained."));return;}hw=Bitmap.wrapHardwareBuffer(buf,r.getColorSpace());if(hw==null)throw new IOException("Screenshot unavailable");
      frame=hw.copy(Bitmap.Config.ARGB_8888,false);if(frame==null)throw new IOException("No bitmap");
      Rect a=s.area;if(a.left<0||a.top<0||a.right>frame.getWidth()||a.bottom>frame.getHeight())throw new IOException("Screen geometry changed");
      crop=Bitmap.createBitmap(frame,a.left,a.top,a.width(),a.height());process(s,crop);
     }catch(Exception|OutOfMemoryError e){main.post(()->finish(s,"Capture stopped: "+e.getMessage()));}
     finally{if(crop!=null&&crop!=s.prev&&crop!=frame&&!crop.isRecycled())crop.recycle();if(frame!=null&&frame!=s.prev&&!frame.isRecycled())frame.recycle();if(hw!=null)hw.recycle();buf.close();main.post(()->{if(valid(s)&&bubble!=null)bubble.setVisibility(View.VISIBLE);});}
    }
    @Override public void onFailure(int code){main.post(()->{
     if(!valid(s))return;
     if(code==ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT&&s.retries++<2){main.postDelayed(()->capture(s),750);return;}
     finish(s,"Screenshot unavailable ("+code+"). Protected screens are not captured.");
    });}
   });}catch(RuntimeException e){finish(s,"Screenshot unavailable: "+e.getMessage());}
  },180);
 }
 private int[] sample(Bitmap b){
  int w=b.getWidth(),h=b.getHeight(),n=96;int[] a=new int[n*h],row=new int[w];
  for(int y=0;y<h;y++){b.getPixels(row,0,w,0,y,w,1);for(int x=0;x<n;x++)a[y*n+x]=row[(int)((x+0.5)*w/n)];}return a;
 }
 private boolean blank(Bitmap b){int w=b.getWidth(),h=b.getHeight();int first=b.getPixel(0,0);for(int y=0;y<h;y+=Math.max(1,h/20))for(int x=0;x<w;x+=Math.max(1,w/20))if(b.getPixel(x,y)!=first)return false;return true;}
 private void process(Session s,Bitmap next)throws IOException{
  if(!valid(s))return;s.retries=0;
  if(s.prev==null){if(blank(next))throw new IOException("Blank or protected screen");Archive.save(s.dir,s.count,next);s.count++;s.prev=next;}
  else{
   if(s.prev.getWidth()!=next.getWidth()||s.prev.getHeight()!=next.getHeight())throw new IOException("Geometry changed");
   int shift=Overlap.find(sample(s.prev),sample(next),96,next.getHeight());
   if(shift>=0&&!PixelVerify.matches(s.prev,next,shift))shift=-1;
   if(shift<0){main.post(()->finish(s,"Overlap uncertain. Saved portion retained; adjust crop and try again."));return;}
   if(shift==0){if(++s.unchanged>=2){main.post(()->finish(s,"No further movement detected. Review the end."));return;}}
   else{s.unchanged=0;Bitmap tail=Bitmap.createBitmap(next,0,next.getHeight()-shift,next.getWidth(),shift);try{Archive.save(s.dir,s.count,tail);s.count++;}finally{if(tail!=next)tail.recycle();}s.prev.recycle();s.prev=next;}
  }
  main.post(()->{if(valid(s))main.postDelayed(()->scroll(s),250);});
 }
 private void scroll(Session s){
  if(!valid(s))return;if(!target(s)){finish(s,"Window changed.");return;}
  Rect a=s.area;float x=a.exactCenterX(),y=a.top+a.height()*.77f;Path p=new Path();p.moveTo(x,y);p.lineTo(x,y-a.height()*.36f);
  if(bubble!=null)bubble.setVisibility(View.INVISIBLE);
  boolean ok=dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,760)).build(),new GestureResultCallback(){
   @Override public void onCompleted(GestureDescription g){if(valid(s)){if(bubble!=null)bubble.setVisibility(View.VISIBLE);main.postDelayed(()->capture(s),s.delay);}}
   @Override public void onCancelled(GestureDescription g){finish(s,"Scroll cancelled. Saved portion retained.");}
  },main);if(!ok)finish(s,"Scroll unavailable.");
 }
 private void finish(Session s,String reason){
  if(active!=s)return;s.closed=true;active=null;if(bubble!=null){bubble.setVisibility(View.VISIBLE);bubble.setText("↓");bubble.setContentDescription("Start capture");}
  worker.execute(()->{if(s.prev!=null){s.prev.recycle();s.prev=null;}Archive.write(s.dir,"status",reason);main.post(()->toast(reason));});
 }
 private void toast(String s){if(!destroyed)Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 @Override public void onInterrupt(){if(active!=null)finish(active,"Interrupted. Saved portion retained.");hide();}
 @Override public void onDestroy(){onInterrupt();destroyed=true;if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(listener);main.removeCallbacksAndMessages(null);worker.shutdown();super.onDestroy();}
}
