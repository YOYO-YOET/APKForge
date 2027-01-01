package com.yoet.apkforge.mobile;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.jar.*;
final class BundleCheck {
  static void verify(Job job,File file)throws Exception{
    boolean signed=false,plain=false,metadata=false;
    Set<String> names=new HashSet<>(),certs=new HashSet<>();
    long bytes=0;
    try(JarFile jar=new JarFile(file,true)){
      Enumeration<JarEntry> entries=jar.entries();
      byte[] buf=new byte[65536];
      while(entries.hasMoreElements()){
        JarEntry e=entries.nextElement();
        String name=e.getName();
        Plan.require(names.add(name)&&!name.contains("../")&&!name.startsWith("/")&&names.size()<100000,"Invalid AAB entry");
        if(e.isDirectory())continue;
        try(InputStream in=jar.getInputStream(e)){
          for(int n;(n=in.read(buf))!=-1;){
            job.check();bytes+=n;
            Plan.require(bytes<=2147483648L,"AAB too large");
          }
        }
        if(name.toUpperCase(Locale.ROOT).matches("META-INF/[^/]+[.](SF|RSA|DSA|EC)")){metadata=true;continue;}
        if(name.equalsIgnoreCase("META-INF/MANIFEST.MF"))continue;
        if(e.getCertificates()==null)plain=true;
        else{
          signed=true;
          certs.add(Fileset.hex(MessageDigest.getInstance("SHA-256").digest(e.getCertificates()[0].getEncoded())));
        }
      }
      ElfPages elf=new ElfPages();
      elf.apk(job,jar);
      if(elf.count>0)job.outputAlignment=elf.summary();
      for(String n:new String[]{"BundleConfig.pb","base/manifest/AndroidManifest.xml"})
        Plan.require(jar.getEntry(n)!=null&&jar.getEntry(n).getSize()>0,"Invalid AAB: "+n);
    }
    Plan.require((signed&&!plain&&certs.size()==1)||(!signed&&!metadata),"AAB 签名缺失或不完整 / Invalid JAR signature");
    job.unsigned=!signed;
    job.summary=file.getName()+" · "+Fileset.mb(file.length())+"\n"+(signed?"JAR verified · "+certs:"UNSIGNED / 未签名")+"\nSHA-256 "+Fileset.hash(file);
    if(!job.outputAlignment.isEmpty())job.summary+="\n"+job.outputAlignment;
    job.log(job.summary);
  }

}
