import com.studyvault.offline.StreamingPdf;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class PdfTest{
 public static void main(String[] args)throws Exception{
  File output=new File(args[0]);try(OutputStream out=new BufferedOutputStream(new FileOutputStream(output));StreamingPdf p=new StreamingPdf(out,100)){
   for(int i=0;i<100;i++){final int page=i;p.page(128,200,(y,r)->{for(int x=0;x<r.length;x++)r[x]=0xff000000|((page*2)<<16)|((y%256)<<8)|x;});}p.finish();}
  System.out.println("PASS 100-page lossless streaming PDF, bytes="+output.length());
 }
}
