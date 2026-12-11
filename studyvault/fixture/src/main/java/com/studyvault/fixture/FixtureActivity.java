package com.studyvault.fixture;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.*;
import android.widget.*;
import android.view.*;
import java.io.*;
public class FixtureActivity extends Activity{
 @Override public void onCreate(Bundle b){super.onCreate(b);
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  TextView header=new TextView(this);header.setText("Fixed header - do not capture");header.setTextSize(20);root.addView(header,new LinearLayout.LayoutParams(-1,90));
  ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setHorizontalScrollBarEnabled(false);scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  TextView footer=new TextView(this);footer.setText("Fixed footer - do not capture");root.addView(footer,new LinearLayout.LayoutParams(-1,86));
  setContentView(root);
  scroll.post(()->{
   final boolean chat=getIntent().getBooleanExtra("chat",false); final int w=scroll.getWidth(),h=scroll.getHeight()*3+137;
   if(w<1||h<1)throw new IllegalStateException("Fixture not laid out");
   Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
   int[] row=new int[w];for(int y=0;y<h;y++){int seed=y*1103515245+12345;for(int x=0;x<w;x++){int k=(x/19)*0x9e3779b9+seed;int v=(k^(k>>>16))&255;row[x]=0xff000000|(v<<16)|((v^255)<<8)|((y+x/8)&255);}bitmap.setPixels(row,0,w,0,y,w,1);}
   if(chat)drawConversation(bitmap);
   try{
    File tmp=new File(getFilesDir(),"reference.tmp"),dest=new File(getFilesDir(),"reference.png");
    try(FileOutputStream out=new FileOutputStream(tmp)){if(!bitmap.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("Fixture encoding failed");out.getFD().sync();}
    if(!tmp.renameTo(dest))throw new IOException("Fixture commit failed");
   }catch(IOException e){throw new RuntimeException(e);}
   View content=new View(this){
    @Override protected void onMeasure(int widthSpec,int heightSpec){setMeasuredDimension(w,h);}
    @Override protected void onDraw(Canvas c){c.drawBitmap(bitmap,0,0,null);}
   };content.setContentDescription("Long image reference");
   scroll.addView(content,new ScrollView.LayoutParams(w,h));scroll.scrollTo(0,0);
  });
 }
 private void drawConversation(Bitmap b){
  Canvas c=new Canvas(b);c.drawColor(0xff212121);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  float scale=b.getWidth()/1080f;int w=b.getWidth();p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
  String[] lines={"Clinical presentation","Ventricular septal defect","A small defect may be asymptomatic.","A large shunt increases pulmonary flow.","Tachypnea and poor feeding","Failure to thrive in infants","Diagnosis and investigations","Echocardiography confirms anatomy.","Treatment depends on the shunt.","Review and key learning points."};
  for(int i=0,y=40;y<b.getHeight();i++){
   p.setColor(0xffeeeeee);p.setTextSize(38*scale);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));c.drawText(lines[i%lines.length],44*scale,y+45*scale,p);
   p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setTextSize(26*scale);p.setColor(0xffd2d2d2);
   for(int l=0;l<5;l++)c.drawText((l==0?"Section "+(i+1)+": ":"")+lines[(i+l+2)%lines.length],44*scale,y+(100+43*l)*scale,p);
   y+=Math.round(360*scale);
   if(i%2==0){
    float left=44*scale,top=y,right=w-100*scale,bottom=y+280*scale;
    p.setColor(0xffe3e7e8);c.drawRoundRect(left,top,right,bottom,18*scale,18*scale,p);
    p.setColor(0xffc76470);c.drawOval(left+80*scale,top+40*scale,left+320*scale,top+230*scale,p);
    p.setColor(0xff6789c2);c.drawOval(left+220*scale,top+80*scale,left+470*scale,top+230*scale,p);
    p.setColor(0xff263238);p.setTextSize(27*scale);c.drawText("Illustration "+(i+1),left+490*scale,top+150*scale,p);
    y+=Math.round(360*scale);
   }
   if(i%3==0)y+=Math.round(120*scale);
  }
 }
}
