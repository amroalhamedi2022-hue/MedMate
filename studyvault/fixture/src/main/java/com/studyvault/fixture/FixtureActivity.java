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
   final int w=scroll.getWidth(),h=scroll.getHeight()*3+137;
   if(w<1||h<1)throw new IllegalStateException("Fixture not laid out");
   Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
   int[] row=new int[w];for(int y=0;y<h;y++){int seed=y*1103515245+12345;for(int x=0;x<w;x++){int k=(x/19)*0x9e3779b9+seed;int v=(k^(k>>>16))&255;row[x]=0xff000000|(v<<16)|((v^255)<<8)|((y+x/8)&255);}bitmap.setPixels(row,0,w,0,y,w,1);}
   try(FileOutputStream out=openFileOutput("reference.png",MODE_PRIVATE)){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}catch(IOException e){throw new RuntimeException(e);}
   View content=new View(this){
    @Override protected void onMeasure(int widthSpec,int heightSpec){setMeasuredDimension(w,h);}
    @Override protected void onDraw(Canvas c){c.drawBitmap(bitmap,0,0,null);}
   };content.setContentDescription("Long image reference");
   scroll.addView(content,new ScrollView.LayoutParams(w,h));scroll.scrollTo(0,0);
  });
 }
}
