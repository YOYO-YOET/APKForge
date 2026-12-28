package com.yoet.apkforge.mobile;
import java.io.*;
import java.nio.file.*;
public class SignerTest {
 public static void main(String[] args)throws Exception{
   char[] password=Files.readAllLines(Paths.get(args[1])).get(0).toCharArray();
   File out=new File(args[3]);
   try(InputStream in=new FileInputStream(args[0])){
     String cert=ReleaseKey.sign(in,password,"",new File(args[2]),out);
     for(char c:password)if(c!=0)throw new AssertionError();
     System.out.println("PASS disposable PKCS12 · "+cert+" · "+Fileset.hash(out));
   }
 }
}
