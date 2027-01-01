package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.zip.*;

public final class Regression093 {
  static void check(boolean ok,String label) {
    if (!ok) throw new AssertionError(label);
    System.out.println("PASS "+label);
  }

  static byte[] elf(int alignment) {
    ByteBuffer b=ByteBuffer.allocate(120).order(ByteOrder.LITTLE_ENDIAN);
    b.putInt(0,0x464c457f).put(4,(byte)2).put(5,(byte)1).putLong(32,64);
    b.putShort(54,(short)56).putShort(56,(short)1).putInt(64,1).putLong(112,alignment);
    return b.array();
  }

  public static void main(String[] args) throws Exception {
    Path temp=Files.createTempDirectory("forge-regress");
    try (Job job=new Job(temp.resolve("report").toFile())) {
      for(String option:new String[]{"--ks-pass pass:","-storepass ","Bearer ","--key-pass pass:","--token "})
        check(!Job.clean("tool "+option+"sensitive").contains("sensitive"),"redact "+option);
      File partial = temp.resolve("ready.part").toFile();
      Files.write(partial.toPath(),new byte[]{1,2,3});
      String wanted=Fileset.hash(partial);
      ModelStore.fetch(job,"unused",partial,3,wanted);
      check(wanted.equals(Fileset.hash(partial)),"reuse verified complete download offline");
      Files.write(partial.toPath(),new byte[]{3,2,1});
      try {
        ModelStore.fetch(job,"https://example.invalid/missing",partial,3,wanted);
        throw new AssertionError("bad cache accepted");
      } catch(IOException expected) {
        check(!partial.exists(),"discard same-length corrupted download before retry");
      }
      job.memory(1500,8,9000,false);
      check(job.lowMemory && job.workers==1 && job.heap==600,"low RAM worker and heap limit");
      job.memory(8000,8,9000,true);
      check(job.workers==1 && job.heap<=768,"system low-memory flag");
      job.memory(8000,8,9000,false);
      check(!job.lowMemory && job.workers>1 && job.heap<=2560,"normal memory cap");
      check("8.9".equals(Toolchain.gradleFloor("8.7.3")) &&
            Toolchain.compare("8.10.1","8.9")>0 &&
            !Toolchain.stable("../8.9"),"Gradle floor and version parsing");
      Path src=Files.createDirectories(temp.resolve("source"));
      Path module=Files.createDirectories(src.resolve("app"));
      Path main=Files.createDirectories(module.resolve("src/main"));
      Files.write(Files.createDirectories(main.resolve("jniLibs/arm64-v8a")).resolve("libgood.so"),elf(16384));
      try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(module.resolve("library.aar")))){
        zip.putNextEntry(new ZipEntry("jni/arm64-v8a/libold.so"));
        zip.write(elf(4096));
      }
      ElfPages pages=new ElfPages();
      pages.sources(job,src.toFile());
      check(pages.count==2 && pages.incompatible==1 && pages.unknown==0,"16 KiB jniLibs and 4 KiB AAR");
      Path file=Files.createDirectories(module.resolve("backup/res/drawable")).resolve("logo.xml");
      Path duplicate=Files.createDirectories(module.resolve("original/res/drawable")).resolve("logo.xml");
      Files.writeString(file,"<shape/>");
      Files.writeString(duplicate,"<vector/>");
      Repair repair=new Repair("sample",0);
      check(!repair.restoreResource(src.toFile(),module.toFile(),main.toFile(),"drawable","logo"),"ambiguous resource skipped");
      Files.delete(duplicate);
      Path result=main.resolve("res/drawable/logo.xml");
      check(repair.restoreResource(src.toFile(),module.toFile(),main.toFile(),"drawable","logo") &&
            !Files.exists(result) && repair.preview().contains(Fileset.hash(file.toFile())),"preview before applying");
      repair.apply(src.toFile(),job);
      check(Files.readString(result).equals(Files.readString(file)) &&
            !new Repair("sample",0).restoreResource(src.toFile(),module.toFile(),main.toFile(),"drawable","logo"),"archive restored without overwriting");
    } finally {
      try (java.util.stream.Stream<Path> paths=Files.walk(temp)) {
        for(Path file:paths.sorted(java.util.Comparator.reverseOrder()).toArray(Path[]::new)) Files.delete(file);
      }
    }
  }
}
