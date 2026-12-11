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
 private LinearLayout layout;private File current,pending;private final ExecutorService io=Executors.newSingleThreadExecutor();
 private static final int PDF=51,ZIP=52;
 private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null&&b.getString("pending")!=null)pending=new File(b.getString("pending"));home();}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(pending!=null)b.putString("pending",pending.getPath());}
 @Override protected void onResume(){super.onResume();if(current==null)home();}
 private void base(String title){layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(16),dp(8),dp(16),dp(8));layout.setBackgroundColor(0xfff5f7f6);layout.setOnApplyWindowInsetsListener((v,in)->{android.graphics.Insets i=in.getInsets(WindowInsets.Type.systemBars());v.setPadding(dp(16)+i.left,dp(8)+i.top,dp(16)+i.right,dp(8)+i.bottom);return in;});setContentView(layout);TextView t=text(title,25);t.setTypeface(null,Typeface.BOLD);layout.addView(t);}
 private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextColor(0xff18322f);t.setTextSize(size);t.setPadding(0,dp(6),0,dp(6));return t;}
 private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->r.run());return b;}
 private void home(){
  current=null;base("StudyVault");android.content.SharedPreferences p=getSharedPreferences("settings",0);
  Switch toggle=new Switch(this);toggle.setText("Floating capture button");toggle.setChecked(p.getBoolean("enabled",true));toggle.setOnCheckedChangeListener((v,on)->p.edit().putBoolean("enabled",on).apply());layout.addView(toggle);
  layout.addView(button("Enable accessibility access",()->new AlertDialog.Builder(this).setTitle("Screen capture permission").setMessage("StudyVault uses Accessibility only to show the button, identify the scroll area and perform user-started screenshot sessions. Screen pixels stay on your device. You can disable access any time.").setNegativeButton("Cancel",null).setPositiveButton("Open settings",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show()));
  layout.addView(text("Open any supported app, go to the start, check that images are loaded, then tap ↓. Tap ■ to stop.",14));
  layout.addView(button("Capture settings",this::settings));
  File[] dirs=Archive.root(this).listFiles(File::isDirectory);if(dirs==null||dirs.length==0){layout.addView(text("No saved captures",16));return;}
  Arrays.sort(dirs,Comparator.comparing(File::getName).reversed());ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  for(File f:dirs){int n=Archive.pages(f).length;list.addView(button(name(f)+"\n"+n+" saved parts",()->reader(f)));}
 }
 private String name(File f){String custom=Archive.read(f,"name","");if(!custom.isEmpty())return custom;try{return "Capture · "+DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(Long.parseLong(f.getName().substring(8))));}catch(Exception e){return f.getName();}}
 private void reader(File d){
  current=d;base(name(d));layout.addView(text(Archive.read(d,"status","Incomplete / review saved content"),13));LinearLayout bar=new LinearLayout(this);
  bar.addView(button("Back",this::home),new LinearLayout.LayoutParams(0,-2,1));bar.addView(button("PDF",()->export(d,PDF)),new LinearLayout.LayoutParams(0,-2,1));bar.addView(button("Images",()->export(d,ZIP)),new LinearLayout.LayoutParams(0,-2,1));bar.addView(button("More",()->new AlertDialog.Builder(this).setItems(new String[]{"Rename","Delete"},(a,i)->{if(i==0){EditText e=new EditText(this);e.setText(name(d));new AlertDialog.Builder(this).setTitle("Name").setView(e).setNegativeButton("Cancel",null).setPositiveButton("Save",(x,y)->{Archive.write(d,"name",e.getText().toString().trim());reader(d);}).show();}else new AlertDialog.Builder(this).setMessage("Delete saved capture?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->{File[] fs=d.listFiles();if(fs!=null)for(File f:fs)f.delete();d.delete();home();}).show();}).show()),new LinearLayout.LayoutParams(0,-2,1));layout.addView(bar);
  File[] fs=Archive.pages(d);ListView list=new ListView(this);list.setDivider(null);list.setDividerHeight(0);list.setPadding(0,0,0,0);list.setAdapter(new BaseAdapter(){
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
  base("Capture settings");android.content.SharedPreferences p=getSharedPreferences("settings",0);Switch auto=new Switch(this);auto.setText("Find scroll area automatically");auto.setChecked(p.getBoolean("autoCrop",true));layout.addView(auto);
  layout.addView(text("If automatic crop fails, turn it off and set margins inside the app window. Images must be loaded before capture.",14));
  EditText t=number("Top margin (dp)",p.getInt("top",56)),b=number("Bottom margin (dp)",p.getInt("bottom",72)),delay=number("Wait after scrolling (ms)",p.getInt("delay",1400));
  layout.addView(button("Save",()->{try{int x=Integer.parseInt(t.getText().toString()),y=Integer.parseInt(b.getText().toString()),z=Integer.parseInt(delay.getText().toString());if(x<0||y<0||x>400||y>400||z<600||z>15000)throw new IllegalArgumentException();p.edit().putBoolean("autoCrop",auto.isChecked()).putInt("top",x).putInt("bottom",y).putInt("delay",z).apply();home();}catch(Exception e){message("Margins 0–400 dp; wait 600–15000 ms");}}));layout.addView(button("Cancel",this::home));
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
 @Override public void onBackPressed(){if(current!=null)home();else super.onBackPressed();}
}
