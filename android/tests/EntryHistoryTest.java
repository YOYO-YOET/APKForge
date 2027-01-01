package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class EntryHistoryTest {
  private static void check(boolean ok){if(!ok)throw new AssertionError();}
  private static File write(File base,String name)throws IOException{
    File f=new File(base,name);Fileset.write(f,name);return f;
  }
  private static void block(HistoryStore store,File f,File active)throws Exception{
    try {store.delete(Collections.singletonList(f),active);throw new AssertionError(f);}
    catch(IOException expected){check(f.exists());}
  }
  public static void main(String[] args)throws Exception{
    check(EntryPolicy.next(0,0)==EntryPolicy.Screen.RISKS);
    check(EntryPolicy.next(0,602)==EntryPolicy.Screen.RISKS);
    check(EntryPolicy.next(1,601)==EntryPolicy.Screen.NEWS);
    check(EntryPolicy.next(1,602)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,700)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,701)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,800)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,900)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,901)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,902)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,903)==EntryPolicy.Screen.NEWS);check(EntryPolicy.next(1,904)==EntryPolicy.Screen.HOME);
    check(EntryPolicy.next(2,602)==EntryPolicy.Screen.RISKS);
    System.out.println("PASS: fresh install, unconfirmed restart, release notes, returning user, changed notice");
    File tmp=Files.createTempDirectory("forge-history").toFile();
    try{
      File root=new File(tmp,"Output");
      HistoryStore store=new HistoryStore(root);
      check(store.list(0).isEmpty());
      File a=new File(root,"1750000000001"),b=new File(root,"1750000000002");
      File apk=write(a,"app-debug.apk"),log=write(a,"build.log"),report=write(a,"preflight.txt");
      File bLog=write(b,"build.log"),bApk=write(b,"client-debug.apk");
      File key=write(tmp,"tools/profile/.android/debug.keystore"),other=write(a,"keep.txt");
      File exported=write(tmp,"exports/1750000000001/other.apk");
      File source=write(tmp,"original.zip"),cache=write(tmp,"tools/cache");
      File symlink=new File(root,"1750000000003");
      Files.createSymbolicLink(symlink.toPath(),exported.getParentFile().toPath());
      File fake=new File(a,"linked.apk");
      Files.createSymbolicLink(fake.toPath(),exported.toPath());
      check(store.list(0).size()==5 && store.list(1).size()==2 && store.list(2).size()==2 && store.list(3).size()==1);
      check(store.list(1).get(0).equals(bApk));
      block(store,apk,a);block(store,key,null);block(store,other,null);block(store,fake,null);
      block(store,new File(symlink,exported.getName()),null);
      block(store,exported,null);
      System.out.println("PASS: file categories, newest first, active job, paths outside Output, file and directory links");
      check(store.delete(Collections.singletonList(apk),null)==1 && !apk.exists() && report.isFile() && log.isFile());
      check(store.delete(store.list(2),null)==2 && !log.exists() && !bLog.exists() && bApk.exists());
      List<File> snapshot=store.list(0);
      File added=write(b,"preflight.txt");
      check(store.delete(snapshot,null)==2 && added.isFile() && !bApk.exists() && !report.exists());
      check(store.delete(store.list(0),null)==1 && !b.exists() && store.list(0).isEmpty());
      for(File f:Arrays.asList(other,key,source,cache,exported))check(f.isFile());
      System.out.println("PASS: single, log-only and bulk deletion, confirmation snapshot, empty folders and protected data");
      try(Job j=new Job(b)){
        j.log("retain during build");j.clearLog();check(!j.recent().isEmpty());
        j.close();j.clearLog();check(j.recent().isEmpty());
      }
      System.out.println("PASS: log buffer retained while busy, cleared after completion");
    }finally{Fileset.erase(tmp);}
  }
}
