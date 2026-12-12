package com.studyvault.offline;
import android.graphics.Bitmap;
/**
 * Match a central region independently of changing side scroll indicators.
 * Verify a unique exact central match and conservative agreement of the full overlap.
 * No OCR, no native dependencies, no image rescaling in the stored archive.
 */
final class RobustMatch{
 static int find(Bitmap a,Bitmap b){
  int w=a.getWidth(),h=a.getHeight(),left=Math.max(1,w/20),right=w-left,n=96;
  if(w<100||h<96||b.getWidth()!=w||b.getHeight()!=h)return -1;
  int[] aa=new int[n*h],bb=new int[n*h],ar=new int[w],br=new int[w];
  for(int y=0;y<h;y++){
   a.getPixels(ar,0,w,0,y,w,1);b.getPixels(br,0,w,0,y,w,1);
   for(int x=0;x<n;x++){int p=left+(int)((x+.5)*(right-left)/n);aa[y*n+x]=ar[p];bb[y*n+x]=br[p];}
  }
  int s=ExactRows.find(aa,bb,n,h);if(s<0)return -1;
  long middle=0,edge=0;int bad=0,rows=h-s;
  for(int y=0;y<rows;y++){
   a.getPixels(ar,0,w,0,y+s,w,1);b.getPixels(br,0,w,0,y,w,1);
   long err=0;
   for(int x=0;x<w;x++){int d=Overlap.distance(ar[x],br[x]);if(x>=left&&x<right)err+=d;else edge+=d;}
   if(err>8L*(right-left))bad++;middle+=err;
  }
  // A small scrollbar can differ; never accept a major change in the document.
  if(middle>2L*(right-left)*rows||bad>Math.max(1,rows/100)||edge>70L*2*left*rows)return -1;
  return s;
 }
}
