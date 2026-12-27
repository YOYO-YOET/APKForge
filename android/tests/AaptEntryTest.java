package com.yoet.apkforge.mobile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AaptEntryTest {
  private static void check(boolean ok) {
    if (!ok) throw new AssertionError();
  }
  private static void rejected(File base,File binary)throws Exception {
    try {
      Engine.aaptEntry(base,binary);
      throw new AssertionError("An invalid entry was accepted");
    }catch(IOException expected) {
      System.out.println("PASS "+expected.getMessage());
    }
  }
  public static void main(String[] args)throws Exception {
    File base=Files.createTempDirectory("forge-test").toFile();
    try {
      Path source=new File(args[0]).toPath().toAbsolutePath();
      File first=new File(base,"install-v1/libaapt2.so");
      File second=new File(base,"install-v2/libaapt2.so");
      rejected(base,first);
      Fileset.mkdir(first.getParentFile());
      Fileset.mkdir(second.getParentFile());
      Files.createSymbolicLink(first.toPath(),source);
      Files.createSymbolicLink(second.toPath(),source);
      File entry=Engine.aaptEntry(base,first);
      check(entry.getName().equals("aapt2") && Files.isSameFile(entry.toPath(),source));
      check(Engine.aaptEntry(base,first).equals(entry));
      Files.delete(first.toPath());
      check(!entry.exists());
      check(Engine.aaptEntry(base,second).equals(entry) && entry.canExecute());
      check(Files.readSymbolicLink(entry.toPath()).equals(second.toPath()));
      check(new ProcessBuilder(entry.getPath(),"version").inheritIO().start().waitFor()==0);
      System.out.println("PASS: refresh after upgrade, executable alias, same target");
      Files.delete(entry.toPath());
      Fileset.write(entry,"keep me");
      rejected(base,second);
      check(Fileset.read(entry).equals("keep me"));
      Files.delete(entry.toPath());
      Files.delete(entry.getParentFile().toPath());
      Files.createSymbolicLink(entry.getParentFile().toPath(),second.getParentFile().toPath());
      rejected(base,second);
      check(!new File(second.getParentFile(),"aapt2").exists());
      System.out.println("PASS: preserved unrelated file and rejected symlinked parent");
      try(Job j=new Job(new File(base,"logs"))){
        Engine engine=new Engine(j,base,base,base,source.toFile(),base,base,false);
        engine.onLine("FAILURE: Build failed with an exception.");
        engine.onLine("Caused by: java.lang.IllegalStateException: Custom AAPT2 location does not point to an AAPT2 executable: /test/libaapt2.so");
        engine.onLine("Failed to apply plugin");
        check(engine.hint.contains("AAPT2") && engine.cause.contains("libaapt2.so"));
        System.out.println("PASS: actionable AAPT2 diagnostic");
      }
    }finally{ Fileset.erase(base); }
  }
}
