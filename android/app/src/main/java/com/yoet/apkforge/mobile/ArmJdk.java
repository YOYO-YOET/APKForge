package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;
import org.tukaani.xz.SingleXZInputStream;

/** Extract only the JDK data and libraries from a digest-verified Bionic package.
 * Entrypoints always come from the installed APK. No Debian scripts or archive links run.
 */
final class ArmJdk {
  static final Setup.Part JAVA21 = new Setup.Part("OpenJDK 21 · ARM64",
      "https://packages.termux.dev/apt/termux-main/pool/main/o/openjdk-21/openjdk-21_21.0.13.1_aarch64.deb",
      106019064L,"2cfd61fab6bdc76bc78030199f4b339aa641afd1ff3f21122a7ca018446a7a83",
      "jdk","jdk-21","lib/modules");

  private static String field(byte[] bytes,int offset,int length) {
    int end=offset;
    while(end<offset+length && bytes[end]!=0) end++;
    return new String(bytes,offset,end-offset,StandardCharsets.UTF_8).trim();
  }

  private static void transfer(Job job,InputStream in,OutputStream out,long size,byte[] buf) throws IOException {
    while(size>0) {
      job.check();
      int n=in.read(buf,0,(int)Math.min(size,buf.length));
      if(n<0) throw new EOFException("Incomplete JDK archive");
      if(out!=null)out.write(buf,0,n);
      size-=n;
    }
  }

  static void extract(Job job,File archive,File dest) throws Exception {
    byte[] buffer=new byte[65536];
    try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
      byte[] header=new byte[60];
      in.readFully(header,0,8);
      Plan.require(field(header,0,8).equals("!<arch>"),"Invalid JDK package");
      for(int i=0;i<6;i++){
        in.readFully(header);
        long size=Long.parseLong(field(header,48,10));
        Plan.require(size>0 && size<=archive.length(),"Invalid JDK section");
        if (field(header,0,16).matches("data[.]tar[.]xz/?")) {
          try(DataInputStream tar=new DataInputStream(new SingleXZInputStream(in,65536))) {
            unpack(job,tar,dest,buffer);
          }
          return;
        }
        transfer(job,in,null,size+(size&1),buffer);
      }
      throw new IOException("Missing JDK data");
    }
  }

  private static void unpack(Job job,DataInputStream tar,File dest,byte[] buffer) throws Exception {
    String prefix="./data/data/com.termux/files/usr/lib/jvm/java-21-openjdk/";
    byte[] header=new byte[512];
    long total=0;
    String longName=null;
    for(int i=0;i<15000;i++){
      tar.readFully(header);
      if(header[0]==0)break;
      String name=longName!=null?longName:field(header,0,100);
      longName=null;
      long size=Long.parseLong(field(header,124,12),8);
      total+=size;
      Plan.require(size>=0 && size<=200*Fileset.M && total<=600*Fileset.M,"JDK extraction limit");
      if(header[156]=='L'){
        Plan.require(size>0 && size<=1024,"JDK name length");
        tar.readFully(buffer,0,(int)size);
        longName=field(buffer,0,(int)size);
        transfer(job,tar,null,(512-size%512)%512,buffer);
        continue;
      }
      boolean regular=header[156]=='0' || header[156]==0;
      String relative=name.startsWith(prefix)?name.substring(prefix.length()):"";
      if (regular && (relative.equals("release") || relative.startsWith("conf/") ||
          relative.startsWith("legal/") || relative.startsWith("lib/") || relative.startsWith("jmods/"))
          && !relative.equals("lib/jspawnhelper") && !relative.endsWith("src.zip")) {
        File file=new File(dest,relative);
        Plan.require(file.getCanonicalPath().startsWith(dest.getCanonicalPath()+File.separator),"JDK path");
        Fileset.mkdir(file.getParentFile());
        try(OutputStream out=Files.newOutputStream(file.toPath(),StandardOpenOption.CREATE_NEW)) {
          transfer(job,tar,out,size,buffer);
        }
      } else transfer(job,tar,null,size,buffer);
      transfer(job,tar,null,(512-size%512)%512,buffer);
    }
    for(String path: Arrays.asList("lib/modules","lib/libjli.so","lib/server/libjvm.so",
        "lib/libjava.so","conf/security/java.security","jmods/java.base.jmod","release",
        "conf/security/policy/unlimited/default_local.policy","conf/security/policy/unlimited/default_US_export.policy"))
      Plan.require(new File(dest,path).isFile(),"Incomplete JDK: "+path);
    Plan.require(Fileset.read(new File(dest,"release")).contains("JAVA_VERSION=\"21."),"JDK version mismatch");
  }

  static File home(File base,Plan plan) {
    return new File(base,plan!=null && plan.jdkVersion==21?JAVA21.target:"arm/jdk");
  }

  static void trustStore(File base,File jdk) throws IOException {
    File trusted=new File(base,"arm/jdk/lib/security/cacerts");
    File target=new File(jdk,"lib/security/cacerts");
    if (target.equals(trusted) || target.isFile()) return;
    Fileset.mkdir(target.getParentFile());
    File stage=new File(target.getParentFile(),"cacerts.tmp");
    Files.copy(trusted.toPath(),stage.toPath(),StandardCopyOption.REPLACE_EXISTING);
    Fileset.move(stage,target);
  }
}
