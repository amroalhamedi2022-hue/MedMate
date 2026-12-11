package com.studyvault.offline;
import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
final class Archive{
 static File root(Context c){File f=new File(c.getFilesDir(),"captures");f.mkdirs();return f;}
 static File[] pages(File d){File[] fs=d.listFiles((p,n)->n.matches("[0-9]{8}\\.png"));if(fs==null)return new File[0];Arrays.sort(fs);return fs;}
 static void save(File d,int n,Bitmap b)throws IOException{
  File out=new File(d,String.format(Locale.US,"%08d.png",n)),tmp=new File(out+".tmp");
  try(FileOutputStream f=new FileOutputStream(tmp)){if(!b.compress(Bitmap.CompressFormat.PNG,100,f))throw new IOException("Encode failed");f.getFD().sync();}
  if(!tmp.renameTo(out))throw new IOException("Commit failed");
 }
 static void write(File d,String key,String value){try{Files.write(new File(d,key+".txt").toPath(),value.getBytes(StandardCharsets.UTF_8));}catch(IOException ignored){}}
 static String read(File d,String key,String fallback){try{return new String(Files.readAllBytes(new File(d,key+".txt").toPath()),StandardCharsets.UTF_8);}catch(Exception e){return fallback;}}
}
