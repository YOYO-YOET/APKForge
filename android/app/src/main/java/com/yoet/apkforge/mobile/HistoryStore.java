package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Only completed build outputs directly below Output/<timestamp> are manageable. */
final class HistoryStore {
  static final int ALL=0, APK=1, LOG=2, REPORT=3;
  private final File root;
  HistoryStore(File root){this.root=root.getAbsoluteFile();}

  static int kind(File f){
    String n=f.getName();
    if(n.endsWith(".apk")||n.endsWith(".aab"))return APK;
    if(n.equals("build.log"))return LOG;
    if(n.equals("preflight.txt"))return REPORT;
    return -1;
  }

  private boolean runDir(File dir){
    return dir!=null && root.equals(dir.getParentFile()) && dir.getName().matches("[0-9]{12,14}")
        && Files.isDirectory(dir.toPath(),LinkOption.NOFOLLOW_LINKS);
  }

  boolean allowed(File f){
    return f!=null && kind(f)>0 && !Files.isSymbolicLink(root.toPath()) && runDir(f.getParentFile())
        && Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS);
  }

  List<File> list(int filter)throws IOException{
    List<File> items=new ArrayList<>();
    if(!root.exists())return items;
    if(Files.isSymbolicLink(root.toPath()))throw new IOException("Output");
    File[] dirs=root.listFiles();
    if(dirs==null)throw new IOException("Output");
    Arrays.sort(dirs,Comparator.reverseOrder());
    for(File dir:dirs){
      if(!runDir(dir))continue;
      File[] files=dir.listFiles();
      if(files==null)throw new IOException(dir.getName());
      Arrays.sort(files,Comparator.comparingInt(HistoryStore::kind));
      for(File f:files)if((filter==ALL || filter==kind(f)) && allowed(f))items.add(f);
    }
    return items;
  }

  // Validate the exact snapshot confirmed by the user, never erase the root recursively.
  int delete(List<File> selection,File active)throws IOException{
    Set<File> files=new LinkedHashSet<>(selection);
    for(File file:files)
      if(!allowed(file) || file.getParentFile().equals(active))throw new IOException("Output / "+file.getName());
    Set<File> dirs=new HashSet<>();
    for(File file:files){
      if(!allowed(file))throw new IOException(file.getName());
      Files.delete(file.toPath());
      dirs.add(file.getParentFile());
    }
    for(File dir:dirs)if(runDir(dir)){
      try { Files.delete(dir.toPath()); }catch(DirectoryNotEmptyException keepOtherFiles){ /* partial selection */ }
    }
    return files.size();
  }
}
