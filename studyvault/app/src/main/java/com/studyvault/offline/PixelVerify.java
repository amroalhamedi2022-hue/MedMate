package com.studyvault.offline;
import android.graphics.Bitmap;
/** Confirm every overlapping source pixel, not just the downsampled match. */
final class PixelVerify{
 static boolean matches(Bitmap a,Bitmap b,int shift){
  int w=a.getWidth(),h=a.getHeight();if(shift<0||shift>=h||b.getWidth()!=w||b.getHeight()!=h)return false;
  int[] ar=new int[w],br=new int[w];long total=0;int bad=0;
  for(int y=0;y<h-shift;y++){
   a.getPixels(ar,0,w,0,y+shift,w,1);b.getPixels(br,0,w,0,y,w,1);
   long row=0;for(int x=0;x<w;x++)row+=Overlap.distance(ar[x],br[x]);
   if(row>25L*w)bad++;
   total+=row;
  }
  return total<=5L*w*(h-shift)&&bad<=Math.max(2,(h-shift)/40);
 }
}
