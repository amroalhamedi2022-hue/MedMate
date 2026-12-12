package com.studyvault.offline;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

public final class MainActivity extends Activity{
 private LinearLayout layout;private File current,pending;private boolean settingsOpen;private int bg,card,ink,muted,accent;private final ExecutorService io=Executors.newSingleThreadExecutor();
 private static final int PDF=51,ZIP=52;
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null&&b.getString("pending")!=null)pending=new File(b.getString("pending"));home();}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(pending!=null)b.putString("pending",pending.getPath());}
 @Override protected void onResume(){super.onResume();if(current==null&&!settingsOpen)home();}
 private void palette(){boolean dark=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;bg=dark?0xff101311:0xfff8f9f8;card=dark?0xff1b211e:0xffffffff;ink=dark?0xfff3f5f3:0xff161d19;muted=dark?0xffa2ada7:0xff65716a;accent=dark?0xff91dfba:0xff176d60;getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}
 private android.graphics.drawable.GradientDrawable shape(int color,int radius){android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
 private void base(String title){palette();layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(20),dp(14),dp(20),dp(12));layout.setBackgroundColor(bg);layout.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets i=in.getInsets(WindowInsets.Type.systemBars());v.setPadding(dp(20)+i.left,dp(14)+i.top,dp(20)+i.right,dp(12)+i.bottom);return in;});setContentView(layout);TextView t=text(title,30);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setLetterSpacing(-.035f);layout.addView(t);}
 private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(ink);t.setTextSize(size);t.setPadding(0,dp(6),0,dp(6));return t;}
 private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(ink);b.setTextSize(14);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setMinimumHeight(dp(48));b.setPadding(dp(12),dp(6),dp(12),dp(6));b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2277aa99),shape(card,14),null));b.setOnClickListener(v->r.run());return b;}
 private void add(LinearLayout parent,View v,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(bottom);parent.addView(v,p);}
 private TextView sub(String s){TextView t=text(s,13);t.setTextColor(muted);return t;}
 private LinearLayout panel(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);v.setPadding(dp(16),dp(14),dp(16),dp(14));v.setBackground(shape(card,20));return v;}
 private boolean serviceEnabled(){android.view.accessibility.AccessibilityManager a=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);if(a==null)return false;for(android.accessibilityservice.AccessibilityServiceInfo i:a.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK))if(i.getResolveInfo()!=null&&getPackageName().equals(i.getResolveInfo().serviceInfo.packageName))return true;return false;}
 private void home(){
  current=null;settingsOpen=false;base("StudyVault");android.content.SharedPreferences p=getSharedPreferences("settings",0);
  add(layout,sub("Offline capture"),16);
  LinearLayout capture=panel();add(layout,capture,16);boolean ready=serviceEnabled();
  TextView title=text(ready?"Capture":"Enable capture",22);title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));capture.addView(title);
  Switch toggle=new Switch(this);toggle.setText("Floating capture button");toggle.setTextColor(ink);toggle.setChecked(p.getBoolean("enabled",true));toggle.setOnCheckedChangeListener((v,on)->p.edit().putBoolean("enabled",on).apply());capture.addView(toggle);
  if(!ready)add(capture,button("Enable accessibility access",()->new AlertDialog.Builder(this).setTitle("Screen capture permission").setMessage("StudyVault uses Accessibility to show a floating button and capture only when you start. Images are saved on this device.").setNegativeButton("Cancel",null).setPositiveButton("Open settings",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show()),8);
  capture.addView(sub("Tap the floating button to capture. Hold to adjust the area."));
  Button options=button("Capture settings  ›",this::settings);options.setTextColor(accent);options.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(capture,options,0);
  File[] dirs=Archive.root(this).listFiles(File::isDirectory);
  int count=dirs==null?0:dirs.length;TextView lib=text("Library  ·  "+count,22);lib.setTypeface(null,Typeface.BOLD);add(layout,lib,8);
  if(count==0){LinearLayout empty=panel();empty.addView(text("No saved lessons",19));empty.addView(sub("Your saved pages will appear here."));add(layout,empty,0);return;}
  Arrays.sort(dirs,Comparator.comparing(File::getName).reversed());
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  for(File f:dirs){
   File[] parts=Archive.pages(f);int n=parts.length;String status=Archive.read(f,"status","Partial / review");boolean partial=n<=1||!status.startsWith("No further movement detected");
   LinearLayout item=new LinearLayout(this);item.setOrientation(LinearLayout.HORIZONTAL);item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(12),dp(12),dp(12),dp(12));item.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x2277aa99),shape(card,18),null));
   ImageView thumb=new ImageView(this);thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb.setBackground(shape(bg,12));thumb.setClipToOutline(true);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(dp(68),dp(88));tp.rightMargin=dp(14);item.addView(thumb,tp);
   if(n>0){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=8;thumb.setImageBitmap(BitmapFactory.decodeFile(parts[0].getPath(),opts));}
   LinearLayout detail=new LinearLayout(this);detail.setOrientation(LinearLayout.VERTICAL);item.addView(detail,new LinearLayout.LayoutParams(0,-2,1));TextView nm=text(name(f),17);nm.setTypeface(null,Typeface.BOLD);detail.addView(nm);
   detail.addView(sub(n+" saved parts  ·  "+(partial?"Review needed":"Offline")));TextView src=sub(Archive.read(f,"source","Local capture"));src.setSingleLine(true);src.setEllipsize(android.text.TextUtils.TruncateAt.END);detail.addView(src);
   TextView arrow=text("›",27);arrow.setTextColor(accent);item.addView(arrow);item.setContentDescription(name(f)+", "+n+" saved parts, "+(partial?"Partial":"Review"));item.setOnClickListener(v->reader(f));item.setOnLongClickListener(v->{manage(f);return true;});add(list,item,10);
  }
 }
 private void manage(File d){new AlertDialog.Builder(this).setTitle(name(d)).setItems(new String[]{"Rename","Export PDF","Delete"},(a,i)->{if(i==0){EditText e=new EditText(this);e.setText(name(d));new AlertDialog.Builder(this).setTitle("Rename").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Save",(x,y)->{Archive.write(d,"name",e.getText().toString().trim());if(current==null)home();else reader(d);}).show();}else if(i==1)export(d,PDF);else new AlertDialog.Builder(this).setMessage("Delete this saved capture?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->{File[] fs=d.listFiles();if(fs!=null)for(File f:fs)f.delete();d.delete();home();}).show();}).show();}
 private String name(File f){String custom=Archive.read(f,"name","");if(!custom.isEmpty())return custom;try{return "Capture · "+DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(Long.parseLong(f.getName().substring(8))));}catch(Exception e){return f.getName();}}
 private void reader(File d){
  settingsOpen=false;current=d;base(name(d));String status=Archive.read(d,"status","Incomplete / review saved content");if(!status.startsWith("No further movement detected"))layout.addView(sub(status));LinearLayout bar=new LinearLayout(this);
  bar.addView(button("Back",this::home),new LinearLayout.LayoutParams(0,-2,1));bar.addView(button("PDF",()->export(d,PDF)),new LinearLayout.LayoutParams(0,-2,1));bar.addView(button("Images",()->export(d,ZIP)),new LinearLayout.LayoutParams(0,-2,1));bar.addView(button("More",()->new AlertDialog.Builder(this).setItems(new String[]{"Rename","Delete"},(a,i)->{if(i==0){EditText e=new EditText(this);e.setText(name(d));new AlertDialog.Builder(this).setTitle("Name").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Save",(x,y)->{Archive.write(d,"name",e.getText().toString().trim());reader(d);}).show();}else new AlertDialog.Builder(this).setMessage("Delete saved capture?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->{File[] fs=d.listFiles();if(fs!=null)for(File f:fs)f.delete();d.delete();home();}).show();}).show()),new LinearLayout.LayoutParams(0,-2,1));layout.addView(bar);
  File[] fs=Archive.pages(d);ListView list=new ListView(this);list.setDivider(null);list.setDividerHeight(0);list.setPadding(0,0,0,0);list.setVerticalScrollBarEnabled(false);list.setSelector(android.R.color.transparent);list.setAdapter(new BaseAdapter(){
   public int getCount(){return fs.length;}public Object getItem(int i){return fs[i];}public long getItemId(int i){return i;}public boolean isEnabled(int i){return true;}
   public View getView(int i,View old,ViewGroup parent){ImageView v=old instanceof ImageView?(ImageView)old:new ImageView(MainActivity.this);v.setImageDrawable(null);v.setAdjustViewBounds(true);v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setLayoutParams(new AbsListView.LayoutParams(-1,-2));v.setImageBitmap(BitmapFactory.decodeFile(fs[i].getPath()));return v;}
  });list.setOnItemClickListener((a,v,i,id)->zoom(fs[i]));layout.addView(list,new LinearLayout.LayoutParams(-1,0,1));
 }
 private void zoom(File f){
  final Bitmap bitmap=BitmapFactory.decodeFile(f.getPath());if(bitmap==null){message("Image unavailable");return;}
  final Dialog dialog=new Dialog(this,android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
  class ZoomView extends View{
   final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);final ScaleGestureDetector scale;float z=1,dx,dy,lastX,lastY;boolean multi;
   ZoomView(){super(MainActivity.this);setContentDescription("Pinch to zoom saved image");scale=new ScaleGestureDetector(MainActivity.this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
    @Override public boolean onScale(ScaleGestureDetector d){float old=z;z=Math.max(1,Math.min(5,z*d.getScaleFactor()));float ratio=z/old;dx=d.getFocusX()-(d.getFocusX()-dx)*ratio;dy=d.getFocusY()-(d.getFocusY()-dy)*ratio;clamp();invalidate();return true;}
   });}
   float fit(){return Math.min((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());}
   void clamp(){float w=bitmap.getWidth()*fit()*z,h=bitmap.getHeight()*fit()*z;dx=w<getWidth()?(getWidth()-w)/2:Math.max(getWidth()-w,Math.min(0,dx));dy=h<getHeight()?(getHeight()-h)/2:Math.max(getHeight()-h,Math.min(0,dy));}
   @Override protected void onSizeChanged(int w,int h,int ow,int oh){clamp();}
   @Override protected void onDraw(Canvas c){super.onDraw(c);c.drawColor(0xff202020);c.save();c.translate(dx,dy);c.scale(fit()*z,fit()*z);c.drawBitmap(bitmap,0,0,paint);c.restore();}
   @Override public boolean onTouchEvent(android.view.MotionEvent e){scale.onTouchEvent(e);switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:multi=false;lastX=e.getX();lastY=e.getY();return true;case MotionEvent.ACTION_POINTER_DOWN:multi=true;return true;case MotionEvent.ACTION_MOVE:if(!multi&&!scale.isInProgress()){dx+=e.getX()-lastX;dy+=e.getY()-lastY;clamp();invalidate();}lastX=e.getX();lastY=e.getY();return true;case MotionEvent.ACTION_UP:performClick();return true;default:return true;}}
   @Override public boolean performClick(){super.performClick();return true;}
  }
  LinearLayout wrapper=new LinearLayout(this);wrapper.setOrientation(LinearLayout.VERTICAL);wrapper.setBackgroundColor(0xff202020);wrapper.addView(button("Close",dialog::dismiss));wrapper.addView(new ZoomView(),new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(wrapper);dialog.setOnDismissListener(d->bitmap.recycle());dialog.show();
 }
 private void settings(){
  settingsOpen=true;base("Capture settings");android.content.SharedPreferences p=getSharedPreferences("settings",0);Switch auto=new Switch(this);auto.setText("Find scroll area automatically");auto.setChecked(p.getBoolean("autoCrop",true));layout.addView(auto);Switch select=new Switch(this);select.setText("Select capture area before starting");select.setTextColor(ink);select.setChecked(p.getBoolean("selectFirst",false));layout.addView(select);Switch manual=new Switch(this);manual.setText("Manual capture mode");manual.setTextColor(ink);manual.setChecked(p.getBoolean("manualFirst",false));layout.addView(manual);add(layout,button("Reset saved capture regions",()->{android.content.SharedPreferences.Editor editor=p.edit();for(String k:p.getAll().keySet())if(k.startsWith("region:"))editor.remove(k);editor.apply();message("Saved capture regions reset");}),8);
  layout.addView(text("If automatic crop fails, turn it off and set margins inside the app window. Images must be loaded before capture.",14));
  EditText t=number("Top margin (dp)",p.getInt("top",56)),b=number("Bottom margin (dp)",p.getInt("bottom",72)),delay=number("Wait after scrolling (ms)",p.getInt("delay",550));
  layout.addView(button("Save",()->{try{int x=Integer.parseInt(t.getText().toString()),y=Integer.parseInt(b.getText().toString()),z=Integer.parseInt(delay.getText().toString());if(x<0||y<0||x>400||y>400||z<350||z>15000)throw new IllegalArgumentException();p.edit().putBoolean("manualFirst",manual.isChecked()).putBoolean("selectFirst",select.isChecked()).putBoolean("autoCrop",auto.isChecked()).putInt("top",x).putInt("bottom",y).putInt("delay",z).apply();home();}catch(Exception e){message("Margins 0–400 dp; wait 350–15000 ms");}}));layout.addView(button("Cancel",this::home));
 }
 private EditText number(String s,int value){layout.addView(text(s,14));EditText e=new EditText(this);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setText(""+value);layout.addView(e);return e;}
 private void export(File d,int type){if(Archive.pages(d).length==0){message("Nothing to export");return;}pending=d;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type==PDF?"application/pdf":"application/zip");i.putExtra(Intent.EXTRA_TITLE,"StudyVault-"+d.getName()+(type==PDF?".pdf":".zip"));startActivityForResult(i,type);}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if((req!=PDF&&req!=ZIP)||result!=RESULT_OK||data==null||pending==null)return;File d=pending;pending=null;Uri uri=data.getData();if(uri==null)return;io.execute(()->{try(OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("Cannot open destination");if(req==PDF)pdf(d,out);else zip(d,out);runOnUiThread(()->message("Export saved"));}catch(Exception|OutOfMemoryError e){runOnUiThread(()->message("Export failed: "+e.getMessage()));}});}
 private static void pdf(File d,OutputStream out)throws IOException{
  File[] files=Archive.pages(d);
  try(StreamingPdf doc=new StreamingPdf(out,files.length)){
   for(File f:files){Bitmap b=BitmapFactory.decodeFile(f.getPath());if(b==null)throw new IOException("Unreadable image");
    try{doc.page(b.getWidth(),b.getHeight(),(y,row)->b.getPixels(row,0,b.getWidth(),0,y,b.getWidth(),1));}finally{b.recycle();}
   }
   doc.finish();
  }
 }
 private static void zip(File d,OutputStream out)throws IOException{try(ZipOutputStream z=new ZipOutputStream(out)){for(File f:Archive.pages(d)){z.putNextEntry(new ZipEntry(f.getName()));try(InputStream in=new FileInputStream(f)){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)z.write(buf,0,n);}z.closeEntry();}}}
 private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 @Override public void onBackPressed(){if(current!=null||settingsOpen)home();else super.onBackPressed();}
}
