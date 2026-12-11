package com.studyvault.offline;
/** Exact row signatures support sparse text and low-contrast dark backgrounds.
 * A match must contain distinctive, separated nonuniform rows and agree across the full overlap.
 * Ambiguous alignments never become accepted seams. */
final class ExactRows {
 private static long hash(int[] p,int start,int w){long v=0xcbf29ce484222325L;for(int x=0;x<w;x++){v^=p[start+x]&0xffffff;v*=0x100000001b3L;}return v;}
 private static boolean informative(int[] p,int start,int w){int first=p[start]&0xffffff;for(int x=1;x<w;x++)if((p[start+x]&0xffffff)!=first)return true;return false;}
 static int find(int[] a,int[] b,int w,int h){
  long[] ah=new long[h],bh=new long[h];boolean[] useful=new boolean[h];
  for(int y=0;y<h;y++){ah[y]=hash(a,y*w,w);bh[y]=hash(b,y*w,w);useful[y]=informative(b,y*w,w);}
  int found=-1;
  for(int s=0;s<=h-Math.max(32,h/3);s++){
   int n=0,first=-1,last=-1;long distinct=0;int changes=0;boolean ok=true;
   for(int y=0;y<h-s;y++){
    if(ah[y+s]!=bh[y]){ok=false;break;}
    if(useful[y]){if(first<0)first=y;last=y;n++;if(n==1||bh[y]!=distinct){changes++;distinct=bh[y];}}
   }
   if(!ok||n<5||changes<4||last-first<12)continue;
   if(found>=0)return -1;found=s;
  }
  if(found<0)return -1;
  for(int i=0;i<(h-found)*w;i++)if((a[found*w+i]&0xffffff)!=(b[i]&0xffffff))return -1;
  return found;
 }
}
