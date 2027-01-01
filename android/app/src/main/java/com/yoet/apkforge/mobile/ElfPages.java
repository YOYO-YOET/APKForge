package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.*;

/** Read only ELF headers. Never load libraries from an imported project. */
final class ElfPages {
  int count, incompatible, unknown;
  final List<String> examples=new ArrayList<>();

  static int alignment(InputStream input) throws IOException {
    DataInputStream in=new DataInputStream(new BufferedInputStream(input));
    byte[] header=new byte[64];
    in.readFully(header);
    ByteBuffer h=ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
    if(h.getInt(0)!=0x464c457f || h.get(4)!=2 || h.get(5)!=1) return 0;
    long offset=h.getLong(32);
    int size=h.getShort(54)&65535, entries=h.getShort(56)&65535;
    if(offset<64 || offset>65536 || size<56 || size>256 || entries<1 || entries>256) return 0;
    if(in.skipBytes((int)offset-64)!=offset-64) return 0;
    byte[] program=new byte[size];
    ByteBuffer p=ByteBuffer.wrap(program).order(ByteOrder.LITTLE_ENDIAN);
    int alignment=16384;
    boolean load=false;
    for(int i=0;i<entries;i++){
      in.readFully(program);
      if(p.getInt(0)!=1) continue;
      load=true;
      long value=p.getLong(48);
      if(value<4096 || (value&(value-1))!=0 || ((p.getLong(8)-p.getLong(16))&4095)!=0) return 0;
      if(value<16384 || ((p.getLong(8)-p.getLong(16))&16383)!=0) alignment=4096;
    }
    return load?alignment:0;
  }

  private void inspect(String name,InputStream in) {
    count++;
    int size=0;
    try(InputStream stream=in){ size=alignment(stream); }
    catch(IOException ignored) { /* report an unreadable header separately */ }
    if(size==0)unknown++;
    else if(size<16384)incompatible++;
    if(size<16384 && examples.size()<4)examples.add(new File(name).getName());
  }

  void sources(Job job,File work) throws IOException {
    try(Stream<Path> paths=Files.walk(work.toPath())){
      for(Iterator<Path> it=paths.iterator();it.hasNext();){
        job.check();
        Path p=it.next();
        if(p.toString().matches(".*/jniLibs/(arm64-v8a|x86_64)/[^/]+[.]so") && Files.isRegularFile(p))
          inspect(p.toString(),Files.newInputStream(p));
        if (p.getFileName().toString().endsWith(".aar") && Files.isRegularFile(p)) {
          try(ZipFile archive=new ZipFile(p.toFile())){
            apk(job,archive);
          } catch(ZipException invalid) {
            // An unused archive should not stop preflight. Gradle validates selected dependencies.
            job.log("AAR inspection skipped · "+p.getFileName());
          }
        }
      }
    }
  }

  void apk(Job job,ZipFile zip) throws IOException {
    for(Enumeration<? extends ZipEntry> e=zip.entries();e.hasMoreElements();) {
      job.check();
      ZipEntry item=e.nextElement();
      if(item.getName().matches("(?:jni|(?:[^/]+/)?lib)/(arm64-v8a|x86_64)/[^/]+[.]so"))
        inspect(item.getName(),zip.getInputStream(item));
    }
  }

  String summary() {
    return "ELF64 · 16 KiB "+(count-unknown-incompatible)+"/"+count+" · 4 KiB "+incompatible+
        " · ? "+unknown+(examples.isEmpty()?"":" · "+String.join(", ",examples));
  }
}
