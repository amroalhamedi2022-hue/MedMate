package com.studyvault.offline;
import java.util.Arrays;
/** Match vertical shifts, with no OCR or output resampling. Reject ambiguous repeated content. */
public final class Overlap {
 public static final int NO_MATCH=-1;
 private Overlap(){}
 static int distance(int x,int y){return Math.abs((x>>16&255)-(y>>16&255))+Math.abs((x>>8&255)-(y>>8&255))+Math.abs((x&255)-(y&255));}
 public static int find(int[] a,int[] b,int w,int h){
  if(w<2||h<64||a.length!=w*h||b.length!=a.length)return -1;
  if(Arrays.equals(a,b))return 0;
  int exact=ExactRows.find(a,b,w,h);if(exact>=0)return exact;if(exact==-2)return -1;
  int[] ca=new int[h],cb=new int[h];
  for(int y=0;y<h;y++)for(int x=1;x<w;x++){int p=y*w+x;ca[y]+=distance(a[p],a[p-1]);cb[y]+=distance(b[p],b[p-1]);}
  double best=Double.MAX_VALUE,second=Double.MAX_VALUE;int result=-1;
  for(int s=0;s<=h-Math.max(32,h/3);s++){
   int count=0,rows=0;long error=0;int step=Math.max(1,(h-s)/180);
   for(int y=0;y<h-s;y+=step){
    if(ca[y+s]+cb[y]<24*w)continue;
    rows++;int p=(y+s)*w,q=y*w;
    for(int x=0;x<w;x++){error+=distance(a[p+x],b[q+x]);count++;}
   }
   if(rows<5||count==0)continue;
   double score=(double)error/count;
   if(score<best){second=best;best=score;result=s;}else if(score<second)second=score;
  }
  if(result<0||best>8||second-best<1.0)return -1;
  // Validate at every sampled row, including rows that were excluded from scoring.
  long error=0;int n=0, bad=0;
  for(int y=0;y<h-result;y++){
   long row=0;int p=(y+result)*w,q=y*w;
   for(int x=0;x<w;x++)row+=distance(a[p+x],b[q+x]);
   error+=row;n+=w;if(row>25L*w)bad++;
  }
  if(error>5L*n||bad>Math.max(2,(h-result)/40))return -1;
  return result;
 }
}
