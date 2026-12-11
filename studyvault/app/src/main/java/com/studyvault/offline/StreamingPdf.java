package com.studyvault.offline;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.*;
/** Incremental, lossless PDF image pages. Never accumulates previous page bitmaps. */
public final class StreamingPdf implements AutoCloseable {
 @FunctionalInterface public interface Rows { void get(int y,int[] row); }
 private final OutputStream out;private final long[] offsets;private final int count;
 private long position;private int pages;private boolean finished;
 public StreamingPdf(OutputStream out,int count)throws IOException{
  if(count<1||count>100000)throw new IOException("Unsupported page count");
  this.out=out;this.count=count;offsets=new long[3+count*4];
  ascii("%PDF-1.4\n");write(new byte[]{'%',(byte)0xe2,(byte)0xe3,(byte)0xcf,(byte)0xd3,'\n'});
  obj(1);ascii("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
  obj(2);ascii("<< /Type /Pages /Count "+count+" /Kids [");
  for(int i=0;i<count;i++)ascii((3+4*i)+" 0 R ");
  ascii("] >>\nendobj\n");
 }
 private void ascii(String s)throws IOException{write(s.getBytes(StandardCharsets.US_ASCII));}
 private void write(byte[] b)throws IOException{out.write(b);position+=b.length;}
 private void obj(int id)throws IOException{offsets[id]=position;ascii(id+" 0 obj\n");}
 public void page(int w,int h,Rows rows)throws IOException{
  if(finished||pages>=count||w<=0||h<=0||w>32768||h>32768)throw new IOException("Invalid page");
  int p=3+pages*4,img=p+1,cmd=p+2,len=p+3;
  obj(p);ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "+w+" "+h+"] /Resources << /XObject << /Im0 "+img+" 0 R >> >> /Contents "+cmd+" 0 R >>\nendobj\n");
  obj(img);ascii("<< /Type /XObject /Subtype /Image /Width "+w+" /Height "+h+" /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode /Length "+len+" 0 R >>\nstream\n");
  long start=position;
  Deflater def=new Deflater(6);
  OutputStream sink=new OutputStream(){public void write(int b)throws IOException{out.write(b);position++;}public void write(byte[] b,int o,int n)throws IOException{out.write(b,o,n);position+=n;}};
  try{
   DeflaterOutputStream z=new DeflaterOutputStream(sink,def,32768);
   int[] row=new int[w];byte[] rgb=new byte[w*3];
   for(int y=0;y<h;y++){rows.get(y,row);for(int x=0;x<w;x++){int v=row[x];rgb[x*3]=(byte)(v>>16);rgb[x*3+1]=(byte)(v>>8);rgb[x*3+2]=(byte)v;}z.write(rgb);}
   z.finish();
  }finally{def.end();}
  long length=position-start;ascii("\nendstream\nendobj\n");
  obj(len);ascii(length+"\nendobj\n");
  byte[] content=("q\n"+w+" 0 0 "+h+" 0 0 cm\n/Im0 Do\nQ\n").getBytes(StandardCharsets.US_ASCII);
  obj(cmd);ascii("<< /Length "+content.length+" >>\nstream\n");write(content);ascii("endstream\nendobj\n");pages++;
 }
 public void finish()throws IOException{
  if(finished)return;if(pages!=count)throw new IOException("Incomplete PDF");
  long xref=position;ascii("xref\n0 "+offsets.length+"\n0000000000 65535 f \n");
  for(int i=1;i<offsets.length;i++){if(offsets[i]<=0||offsets[i]>9999999999L)throw new IOException("PDF offset out of range");ascii(String.format(Locale.ROOT,"%010d 00000 n \n",offsets[i]));}
  ascii("trailer\n<< /Size "+offsets.length+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n");out.flush();finished=true;
 }
 @Override public void close(){} // caller owns stream; incomplete files never get a valid trailer
}
