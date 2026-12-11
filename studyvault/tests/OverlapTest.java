import com.studyvault.offline.Overlap;
import java.util.*;
public class OverlapTest{
 static final int W=96,H=700;
 static int[] content(int rows,long seed){Random r=new Random(seed);int[] a=new int[W*rows];Arrays.fill(a,0xffffff);for(int y=0;y<rows;y++){if(y%49<13)for(int x=10;x<W-8;x++){if(r.nextBoolean())a[y*W+x]=0x202020;}else if(y>400&&y<580)for(int x=12;x<60;x++)a[y*W+x]=r.nextInt(0x1000000);}return a;}
 static int[] frame(int[] a,int y){return Arrays.copyOfRange(a,y*W,(y+H)*W);}
 static void eq(int expect,int actual,String label){if(expect!=actual)throw new AssertionError(label+": "+actual+" != "+expect);System.out.println("PASS "+label);}
 public static void main(String[] args){int[] c=content(2000,42);for(int s:new int[]{1,50,237,315,450,467})eq(s,Overlap.find(frame(c,0),frame(c,s),W,H),"shift "+s);
 eq(0,Overlap.find(frame(c,0),frame(c,0),W,H),"unchanged");
 eq(-1,Overlap.find(frame(c,0),frame(content(2000,11),0),W,H),"unrelated");
 eq(-1,Overlap.find(frame(c,0),frame(c,600),W,H),"insufficient overlap");
 int[] b=new int[W*H];Arrays.fill(b,0xffffff);int[] b2=b.clone();b2[200]=0;eq(-1,Overlap.find(b,b2,W,H),"ambiguous blank");
 int[] changed=frame(c,237);for(int y=20;y<100;y++)Arrays.fill(changed,y*W,(y+1)*W,0x112233);eq(-1,Overlap.find(frame(c,0),changed,W,H),"changed overlap");
 System.out.println("11 cases passed");}
}
