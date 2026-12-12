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
 private WindowManager wm; private TextView bubble;private WindowManager.LayoutParams lp;private View selector;private Rect selectedArea;private String selectedPackage;
 private volatile Session active;private volatile boolean destroyed;
 private SharedPreferences prefs;
 private final Runnable refreshTask=this::refresh;
 private final Runnable heartbeat=new Runnable(){public void run(){if(destroyed)return;refresh();main.postDelayed(this,1500);}};
 private static class Session{
  final String pkg; final int windowId,rotation; final Rect area;final File dir;final int delay;
  volatile boolean closed,manual;boolean capturePending;Bitmap prev;int count,unchanged,retries,matchRetries;float step=.30f;int lastShift;int gestureLane;int rawCount;
  Session(String p,int id,int rot,Rect a,File d,int wait){pkg=p;windowId=id;rotation=rot;area=a;dir=d;delay=wait;}
 }
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 @Override protected void onServiceConnected(){wm=getSystemService(WindowManager.class);prefs=getSharedPreferences("settings",0);prefs.registerOnSharedPreferenceChangeListener(listener);android.util.Log.i("StudyVault","Accessibility connected");main.removeCallbacks(heartbeat);main.post(heartbeat);}
 private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->main.post(this::refresh);
 @Override public void onAccessibilityEvent(AccessibilityEvent e){if(!main.hasCallbacks(refreshTask))main.postDelayed(refreshTask,120);}
 private boolean allowed(String pkg){return pkg!=null&&!pkg.equals(getPackageName())&&!pkg.equals("android")&&!pkg.equals("com.android.systemui")&&!pkg.equals("com.android.settings")&&!pkg.contains("permissioncontroller")&&!pkg.contains("launcher");}
 private String pkg(AccessibilityNodeInfo root){return root==null||root.getPackageName()==null?null:root.getPackageName().toString();}
 private boolean target(Session s){AccessibilityNodeInfo n=appRoot();try{return n!=null&&s.pkg.equals(pkg(n))&&n.getWindowId()==s.windowId&&rotation()==s.rotation;}finally{if(n!=null)n.recycle();}}
 // Never mistake our own accessibility overlay for the foreground application.
 private AccessibilityNodeInfo appRoot(){
  for(AccessibilityWindowInfo window:getWindows()){
   try{if(window.getType()==AccessibilityWindowInfo.TYPE_APPLICATION&&window.isFocused()){
    AccessibilityNodeInfo root=window.getRoot();if(root!=null)return root;
   }}finally{window.recycle();}
  }
  return getRootInActiveWindow();
 }
 private int rotation(){return wm.getDefaultDisplay().getRotation();}
 private void refresh(){if(destroyed||wm==null)return;AccessibilityNodeInfo n=appRoot();String p;try{p=pkg(n);}finally{if(n!=null)n.recycle();}
  if(p==null)return;
  if(selector!=null)return;
  if(active!=null&&!target(active)){if(!active.pkg.equals(p)||rotation()!=active.rotation)finish(active,"Interrupted: app/window or orientation changed. Review saved portion.");}
  if(prefs.getBoolean("enabled",true)&&allowed(p)){if(bubble==null)show();}else{if(active!=null)finish(active,"Capture disabled. Saved portion retained.");hide();}
 }
 private void show(){
  bubble=new TextView(this);bubble.setText(active==null?"↓":"■");bubble.setTextSize(20);bubble.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));bubble.setTextColor(Color.WHITE);bubble.setGravity(Gravity.CENTER);bubble.setContentDescription(active==null?"Start capture":"Stop and save");
  GradientDrawable bg=new GradientDrawable();bg.setColor(0xff176d60);bg.setCornerRadius(dp(26));bg.setStroke(dp(1),0xff67aa99);bubble.setBackground(bg);bubble.setElevation(dp(3));
  lp=new WindowManager.LayoutParams(dp(52),dp(52),WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
  lp.gravity=Gravity.TOP|Gravity.LEFT;Rect r=wm.getCurrentWindowMetrics().getBounds();lp.x=Math.max(0,Math.min(r.width()-dp(52),prefs.getInt("bubbleX",r.width()-dp(60))));lp.y=Math.max(0,Math.min(r.height()-dp(52),prefs.getInt("bubbleY",dp(200))));
  bubble.setOnTouchListener(new View.OnTouchListener(){float x,y;int sx,sy;boolean moved;long down;public boolean onTouch(View v,MotionEvent e){switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:down=SystemClock.uptimeMillis();x=e.getRawX();y=e.getRawY();sx=lp.x;sy=lp.y;moved=false;return true;
   case MotionEvent.ACTION_MOVE:float dx=e.getRawX()-x,dy=e.getRawY()-y;if(Math.abs(dx)+Math.abs(dy)>dp(8))moved=true;if(moved&&bubble!=null){Rect r=wm.getCurrentWindowMetrics().getBounds();lp.x=Math.max(0,Math.min(r.width()-dp(52),sx+(int)dx));lp.y=Math.max(0,Math.min(r.height()-dp(52),sy+(int)dy));wm.updateViewLayout(bubble,lp);}return true;
   case MotionEvent.ACTION_UP:if(!moved){if(SystemClock.uptimeMillis()-down>=550){if(active!=null)finish(active,"Stopped by user. Review saved portion.");else selectArea();}else v.performClick();}else prefs.edit().putInt("bubbleX",lp.x).putInt("bubbleY",lp.y).apply();return true;
   case MotionEvent.ACTION_CANCEL:return true;default:return true;}}});
  bubble.setOnClickListener(v->{Session s=active;if(s!=null){if(s.manual){if(!s.capturePending)capture(s);}else finish(s,"Stopped by user. Review saved portion.");}else if(prefs.getBoolean("selectFirst",false))selectArea();else start();});
  try{wm.addView(bubble,lp);android.util.Log.i("StudyVault","Floating button attached");}catch(RuntimeException e){android.util.Log.e("StudyVault","Cannot attach overlay",e);bubble=null;}
 }
 private void hide(){if(selector!=null){try{wm.removeView(selector);}catch(Exception ignored){}selector=null;}if(bubble!=null){try{wm.removeView(bubble);}catch(Exception ignored){}bubble=null;}}
 // Inspect geometry only. Never read or store accessibility text. Bound the traversal.
 private static void findScroll(AccessibilityNodeInfo node,Rect limit,Rect best,int[] budget){
  if(node==null||budget[0]--<=0)return;
  if(node.isVisibleToUser()&&node.isScrollable()){
   Rect r=new Rect();node.getBoundsInScreen(r);if(r.intersect(limit)&&r.width()>=limit.width()/3&&r.height()>=limit.height()/4&&(long)r.width()*r.height()>(long)best.width()*best.height())best.set(r);
  }
  for(int i=0;i<node.getChildCount()&&budget[0]>0;i++){AccessibilityNodeInfo c=node.getChild(i);if(c!=null)try{findScroll(c,limit,best,budget);}finally{c.recycle();}}
 }
 private String regionKey(String p,Rect screen){return "region:"+p+":"+rotation()+":"+screen.width()+"x"+screen.height();}
 private Rect area(AccessibilityNodeInfo n){
  WindowMetrics metrics=wm.getCurrentWindowMetrics();Rect screen=new Rect(metrics.getBounds());android.graphics.Insets bars=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
  screen.left+=bars.left;screen.top+=bars.top;screen.right-=bars.right;screen.bottom-=bars.bottom;
  Rect root=new Rect();n.getBoundsInScreen(root);if(!root.intersect(screen))return new Rect();
  Rect remembered=Rect.unflattenFromString(prefs.getString(regionKey(pkg(n),metrics.getBounds()),""));if(remembered!=null&&root.contains(remembered)&&remembered.width()>=dp(120)&&remembered.height()>=dp(160))return remembered;
  Rect best=new Rect();if(prefs.getBoolean("autoCrop",true))findScroll(n,root,best,new int[]{500});
  if(!best.isEmpty())return best;
  root.top+=dp(prefs.getInt("top",56));root.bottom-=dp(prefs.getInt("bottom",72));return root;
 }
 // A transparent selection overlay lets the user exclude fixed app bars without guessing dp values.
 private void selectArea(){
  if(selector!=null||active!=null)return;AccessibilityNodeInfo root=appRoot();if(root==null)return;
  final String source;final Rect initial;try{source=pkg(root);if(!allowed(source))return;initial=area(root);}finally{root.recycle();}
  if(initial.isEmpty())return;
  if(bubble!=null)bubble.setVisibility(View.INVISIBLE);
  final Rect screen=wm.getCurrentWindowMetrics().getBounds();
  class AreaView extends View{
   final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Rect crop=new Rect(initial);int drag;float last,lastX;int ox,oy;final Rect cancel=new Rect(),go=new Rect();
   AreaView(){super(CaptureService.this);setContentDescription("Adjust the top and bottom capture boundaries, then start");}
   @Override protected void onDraw(Canvas canvas){
    int[] loc=new int[2];getLocationOnScreen(loc);ox=loc[0];oy=loc[1];int t=crop.top-oy,b=crop.bottom-oy,l=crop.left-ox,r=crop.right-ox;
    paint.setColor(0xaa000000);canvas.drawRect(0,0,getWidth(),t,paint);canvas.drawRect(0,b,getWidth(),getHeight(),paint);canvas.drawRect(0,t,l,b,paint);canvas.drawRect(r,t,getWidth(),b,paint);
    paint.setColor(0xff27cfad);paint.setStrokeWidth(dp(2));canvas.drawLine(l,t,r,t,paint);canvas.drawLine(l,b,r,b,paint);canvas.drawLine(l,t,l,b,paint);canvas.drawLine(r,t,r,b,paint);canvas.drawRoundRect(getWidth()/2f-dp(34),t-dp(10),getWidth()/2f+dp(34),t+dp(10),dp(10),dp(10),paint);canvas.drawRoundRect(getWidth()/2f-dp(34),b-dp(10),getWidth()/2f+dp(34),b+dp(10),dp(10),dp(10),paint);
    canvas.drawRoundRect(l-dp(10),(t+b)/2f-dp(28),l+dp(10),(t+b)/2f+dp(28),dp(10),dp(10),paint);canvas.drawRoundRect(r-dp(10),(t+b)/2f-dp(28),r+dp(10),(t+b)/2f+dp(28),dp(10),dp(10),paint);
    int yy=Math.max(dp(8),Math.min(getHeight()-dp(54),b+dp(16)));if(yy+dp(50)>getHeight()||yy<b)yy=Math.max(dp(8),t-dp(62));
    cancel.set(dp(12),yy,getWidth()/2-dp(6),yy+dp(46));go.set(getWidth()/2+dp(6),yy,getWidth()-dp(12),yy+dp(46));
    paint.setColor(0xff343a40);canvas.drawRoundRect(new RectF(cancel),dp(14),dp(14),paint);paint.setColor(0xff176d60);canvas.drawRoundRect(new RectF(go),dp(14),dp(14),paint);
    paint.setColor(Color.WHITE);paint.setTextSize(dp(15));paint.setTextAlign(Paint.Align.CENTER);canvas.drawText("Cancel",cancel.centerX(),cancel.centerY()+dp(5),paint);canvas.drawText("Start capture",go.centerX(),go.centerY()+dp(5),paint);
    paint.setTextSize(dp(13));canvas.drawText("Adjust the four edges to include only scrolling content",getWidth()/2f,Math.max(dp(18),t-dp(20)),paint);
   }
   @Override public boolean onTouchEvent(MotionEvent e){float y=e.getY();int xx=(int)e.getX(),yy=(int)y;switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:last=y;lastX=e.getX();if(go.contains(xx,yy)||cancel.contains(xx,yy))drag=0;else drag=Math.abs(y-(crop.top-oy))<dp(32)?1:Math.abs(y-(crop.bottom-oy))<dp(32)?2:Math.abs(xx-(crop.left-ox))<dp(32)?3:Math.abs(xx-(crop.right-ox))<dp(32)?4:0;return true;
    case MotionEvent.ACTION_MOVE:if(drag==1)crop.top=Math.max(oy,Math.min(crop.bottom-dp(160),crop.top+Math.round(y-last)));else if(drag==2)crop.bottom=Math.min(oy+getHeight(),Math.max(crop.top+dp(160),crop.bottom+Math.round(y-last)));else if(drag==3)crop.left=Math.max(ox,Math.min(crop.right-dp(120),crop.left+Math.round(e.getX()-lastX)));else if(drag==4)crop.right=Math.min(ox+getWidth(),Math.max(crop.left+dp(120),crop.right+Math.round(e.getX()-lastX)));last=y;lastX=e.getX();invalidate();return true;
    case MotionEvent.ACTION_UP:if(drag==0&&go.contains(xx,yy)){selectedArea=new Rect(crop);selectedPackage=source;prefs.edit().putString(regionKey(source,screen),crop.flattenToString()).apply();closeSelector();main.postDelayed(()->start(),350);}else if(drag==0&&cancel.contains(xx,yy))closeSelector();performClick();return true;
    default:return true;}}
   @Override public boolean performClick(){super.performClick();return true;}
  }
  selector=new AreaView();WindowManager.LayoutParams slp=new WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);slp.gravity=Gravity.TOP|Gravity.LEFT;
  try{wm.addView(selector,slp);}catch(RuntimeException e){selector=null;if(bubble!=null)bubble.setVisibility(View.VISIBLE);toast("Cannot open region selector");}
 }
 private void closeSelector(){if(selector!=null){try{wm.removeView(selector);}catch(Exception ignored){}selector=null;}if(bubble!=null)bubble.setVisibility(View.VISIBLE);}
 private void start(){
  if(active!=null||destroyed)return;AccessibilityNodeInfo n=appRoot();if(n==null)return;
  try{
   String p=pkg(n);if(!allowed(p))return;
   Rect crop=selectedArea!=null&&p.equals(selectedPackage)?new Rect(selectedArea):area(n);selectedArea=null;selectedPackage=null;if(crop.width()<dp(120)||crop.height()<dp(160)){toast("Capture area too small. Adjust margins.");return;}
   File d=new File(Archive.root(this),"Capture-"+System.currentTimeMillis());if(!d.mkdir()){toast("Cannot create archive");return;}
   Session s=new Session(p,n.getWindowId(),rotation(),crop,d,prefs.getInt("delay",550));active=s;Archive.write(d,"status","In progress / incomplete");Archive.write(d,"source",p);Archive.write(d,"mode","Auto");Archive.write(d,"area",crop.flattenToString());if(prefs.getBoolean("manualFirst",false)){s.manual=true;Archive.write(d,"mode","Manual continuation");}
   if(bubble!=null){bubble.setText(s.manual?"+":"0");bubble.setContentDescription(s.manual?"Capture next screen; hold to finish":"Stop and save");}main.postDelayed(()->capture(s),120);
  }finally{n.recycle();}
 }
 private boolean valid(Session s){return active==s&&!s.closed&&!destroyed;}
 private void capture(Session s){
  if(!valid(s)||s.capturePending)return;if(!target(s)){finish(s,"Window changed. Saved portion retained.");return;}
  s.capturePending=true;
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
     finally{if(crop!=null&&crop!=s.prev&&crop!=frame&&!crop.isRecycled())crop.recycle();if(frame!=null&&frame!=s.prev&&!frame.isRecycled())frame.recycle();if(hw!=null)hw.recycle();buf.close();main.post(()->{s.capturePending=false;if(valid(s)&&bubble!=null)bubble.setVisibility(View.VISIBLE);});}
    }
    @Override public void onFailure(int code){main.post(()->{
     s.capturePending=false;if(!valid(s))return;
     if(code==ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT&&s.retries++<2){main.postDelayed(()->capture(s),520);return;}
     finish(s,"Screenshot unavailable ("+code+"). Protected screens are not captured.");
    });}
   });}catch(RuntimeException e){finish(s,"Screenshot unavailable: "+e.getMessage());}
  },90);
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
   if(shift<0)shift=RobustMatch.find(s.prev,next);
   android.util.Log.i("StudyVault","Overlap result: "+shift+"; saved strips: "+s.count+"; retry: "+s.matchRetries);
   if(shift<0){
    if(s.matchRetries++==0){main.post(()->{if(valid(s))main.postDelayed(()->capture(s),Math.max(400,s.delay));});return;}
    if(!s.manual&&s.matchRetries==2){s.step=Math.max(.22f,s.step*.65f);main.post(()->{if(valid(s))move(s,true);});return;}
    if(s.manual){main.post(()->manual(s,"No reliable overlap. Scroll back slightly, then tap +."));return;}
    // Preserve every captured screen if alignment cannot be certified. Continue with a
    // shorter gesture; make uncertainty visible and never mark this capture as exact.
    Archive.save(s.dir,s.count,next);s.count++;s.rawCount++;Archive.write(s.dir,"unverified",Integer.toString(s.rawCount));
    s.prev.recycle();s.prev=next;s.matchRetries=0;s.unchanged=0;s.step=Math.max(.22f,s.step);
    main.post(()->{if(valid(s)){updateBubble(s);main.postDelayed(()->scroll(s),40);}});return;
   }
   s.matchRetries=0;s.lastShift=shift;
   if(shift==0){
    if(s.manual){main.post(()->manual(s,"No new content detected. Scroll down a little, then tap."));return;}
    s.gestureLane=Math.min(2,s.unchanged+1);if(++s.unchanged>=3){main.post(()->{if(s.count<=1)manual(s,"No movement detected. Scroll down and tap +, or hold to finish.");else finish(s,s.rawCount>0?"Review required: unmerged screens retained; overlap or gaps may remain.":"No further movement detected. Review the end.");});return;}
   }
   else{s.unchanged=0;s.gestureLane=0;s.step=Math.min(.38f,s.step+.02f);Bitmap tail=Bitmap.createBitmap(next,0,next.getHeight()-shift,next.getWidth(),shift);try{Archive.save(s.dir,s.count,tail);s.count++;}finally{if(tail!=next)tail.recycle();}s.prev.recycle();s.prev=next;}
  }
  main.post(()->{if(valid(s)){updateBubble(s);if(!s.manual)main.postDelayed(()->scroll(s),40);}});
 }
 private void updateBubble(Session s){if(bubble!=null){bubble.setText(s.manual?"+":String.valueOf(s.count));bubble.setContentDescription(s.manual?"Capture next screen; hold to finish":"Stop and save · "+s.count+" screens");}}
 private void scroll(Session s){move(s,false);}
 private void move(Session s,boolean reverse){
  if(!valid(s))return;if(!target(s)){finish(s,"Window changed.");return;}
  Rect a=s.area;float lane=s.gestureLane==1?.32f:s.gestureLane==2?.72f:.56f;float x=a.left+a.width()*lane,y=a.top+a.height()*(reverse?.30f:.77f);Path p=new Path();p.moveTo(x,y);p.lineTo(x,y+(reverse?1:-1)*a.height()*s.step);
  if(bubble!=null)bubble.setVisibility(View.INVISIBLE);
  boolean ok=dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,800)).build(),new GestureResultCallback(){
   @Override public void onCompleted(GestureDescription g){if(valid(s)){if(bubble!=null)bubble.setVisibility(View.VISIBLE);main.postDelayed(()->capture(s),s.delay);}}
   @Override public void onCancelled(GestureDescription g){manual(s,"Automatic scrolling interrupted. Scroll manually and tap + to continue.");}
  },main);if(!ok)manual(s,"Automatic scrolling unavailable. Scroll manually and tap + to continue.");
 }
 private void manual(Session s,String reason){
  if(!valid(s))return;s.manual=true;s.matchRetries=0;Archive.write(s.dir,"mode","Manual continuation");Archive.write(s.dir,"status","Partial: manual continuation required");
  if(bubble!=null){bubble.setVisibility(View.VISIBLE);bubble.setText("+");bubble.setContentDescription("Capture next screen; hold to finish");}toast(reason);
 }
 private void finish(Session s,String reason){
  if(active!=s)return;s.closed=true;active=null;if(bubble!=null){bubble.setVisibility(View.VISIBLE);bubble.setText("↓");bubble.setContentDescription("Start capture");}
  worker.execute(()->{if(s.prev!=null){s.prev.recycle();s.prev=null;}Archive.write(s.dir,"status",s.count<=1?"Partial: only one screen. "+reason:reason);main.post(()->toast(s.count<=1?"Only one screen saved. Capture incomplete.":reason));});
 }
 private void toast(String s){if(!destroyed)Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 @Override public void onInterrupt(){if(active!=null)finish(active,"Interrupted. Saved portion retained.");hide();}
 @Override public void onDestroy(){onInterrupt();destroyed=true;if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(listener);main.removeCallbacksAndMessages(null);worker.shutdown();super.onDestroy();}
}
