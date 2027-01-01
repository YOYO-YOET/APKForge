package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** The /data/user/0 vs /data/data shape, without requiring a rooted Android device. */
public final class PathAliasTest {
  interface Check { void run() throws Exception; }

  static void pass(boolean ok, String name) {
    if (!ok) throw new AssertionError(name);
    System.out.println("PASS "+name);
  }

  static void refuse(Check check, String name) throws Exception {
    boolean failed = false;
    try { check.run(); } catch(IOException expected) { failed = true; }
    pass(failed,name);
  }

  static File archive(File loc, String root, String probe) throws Exception {
    try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(loc))) {
      z.putNextEntry(new ZipEntry(root+"/"+probe));
      z.write(new byte[]{1,2,3,4});
      z.closeEntry();
    }
    return loc;
  }

  static Setup.Part part(File zip,String folder,String target,String probe) throws Exception {
    return new Setup.Part(target,"https://example.invalid/not-needed",zip.length(),
        Fileset.hash(zip),folder,target,probe);
  }

  public static void main(String[] args) throws Exception {
    Path temp=Files.createTempDirectory("forge-android-alias-");
    try {
      Path real=Files.createDirectories(temp.resolve("data/data"));
      Path alias=Files.createDirectories(temp.resolve("data/user")).resolve("0");
      Files.createSymbolicLink(alias,real);
      File base=alias.resolve("app/no_backup/tools").toFile();
      File outside=Files.createDirectories(temp.resolve("outside")).toFile();
      File sentinel=new File(outside,"preserve.txt");
      Fileset.write(sentinel,"unchanged");
      try (Job j=new Job(alias.resolve("app/no_backup/Output/1750000000000").toFile())) {
        Setup s=new Setup(base,j);
        File oldPath=new File(base,"gradle-8.7");
        pass(!oldPath.getCanonicalFile().equals(oldPath.getAbsoluteFile()),
            "reproduced 0.9.3 false rejection with Android-style ancestor alias");
        pass(Fileset.checkedChild(base,oldPath,"Invalid tool path").equals(oldPath),
            "legitimate ancestor alias accepted");
        File g=archive(temp.resolve("fixture.zip").toFile(),"gradle-8.7","lib/gradle-launcher-8.7.jar");
        Setup.Part gp=part(g,"gradle-8.7","gradle-8.7","lib/gradle-launcher-8.7.jar");
        Files.copy(g.toPath(),s.archive.toPath());
        s.install(gp);
        pass(Setup.ready(base,gp),"Gradle install and validation through aliased app directory");
        s.clear();
        s.prepareParts(true,Collections.singletonList(gp));
        pass(Setup.ready(base,gp),"Gradle offline reuse through directory alias");

        for (String target:new String[]{"sdk/platforms/android-35","sdk/build-tools/34.0.0"}) {
          boolean platform=target.contains("platforms");
          String folder=platform?"android-35":"android-14", probe=platform?"android.jar":"core-lambda-stubs.jar";
          File zip=archive(temp.resolve(folder+".zip").toFile(),folder,probe);
          Setup.Part p=part(zip,folder,target,probe);
          Files.copy(zip.toPath(),s.archive.toPath());
          s.install(p);
          pass(Setup.ready(base,p),target+" installed below aliased root");
          s.clear();
        }
        Path runtimeZip=temp.resolve("runtime.zip");
        archive(runtimeZip.toFile(),"jdk/lib","modules");
        s.runtime(new FileInputStream(runtimeZip.toFile()),Fileset.hash(runtimeZip.toFile()));
        pass(new File(base,"arm/jdk/lib/modules").isFile(),"embedded runtime installed through alias");
        s.runtime(new FileInputStream(runtimeZip.toFile()),Fileset.hash(runtimeZip.toFile()));
        pass(new File(base,"arm/jdk/lib/modules").isFile(),"embedded runtime reused through alias");

        File work=alias.resolve("app/no_backup/scratch/project").toFile();
        Fileset.mkdir(work);
        File prior=new File(work,"app/build/outputs/apk");
        Fileset.write(new File(prior,"old.apk"),"old");
        Fileset.erase(Fileset.checkedChild(work,prior,"Invalid output path"));
        pass(!prior.exists(),"existing build output removed through alias");
        Repair repair=new Repair("fixture",0);
        File newResource=new File(work,"app/src/main/res/values/restore.xml");
        repair.put(work,newResource,"<resources/>","fixture");
        repair.apply(work,j);
        pass(newResource.isFile(),"resource preview and apply through directory alias");

        refuse(()->Fileset.checkedChild(base,base,"Invalid tool path"),"root itself refused");
        refuse(()->Fileset.checkedChild(base,new File(base,"../escape"),"Invalid tool path"),
            "dot-dot traversal refused");
        refuse(()->Fileset.checkedChild(base,new File(base.getPath()+"-other/tool"),"Invalid tool path"),
            "sibling-prefix escape refused");
        Path link=new File(base,"escape").toPath();
        Files.createSymbolicLink(link,outside.toPath());
        refuse(()->Fileset.checkedChild(base,link.resolve("preserve.txt").toFile(),"Invalid tool path"),
            "nested link outside trusted root refused");
        Files.delete(link);
        Files.createSymbolicLink(link,oldPath.toPath());
        refuse(()->Fileset.checkedChild(base,link.resolve("lib").toFile(),"Invalid tool path"),
            "nested link inside trusted root refused");
        Files.delete(link);
        Files.createSymbolicLink(link,temp.resolve("missing"));
        refuse(()->Fileset.checkedChild(base,link.toFile(),"Invalid tool path"),"dangling link refused");
        Files.delete(link);
        Files.createSymbolicLink(link,outside.toPath());
        refuse(()->new Setup(link.toFile(),j),"symbolic tool root refused");
        Files.delete(link);
        Path worklink=new File(work,"unsafe").toPath();
        Files.createSymbolicLink(worklink,outside.toPath());
        refuse(()->Repair.safe(work,"unsafe/preserve.txt"),"resource restore through symlink refused");
        refuse(()->Repair.safe(work,"../escape"),"resource restore traversal refused");
        refuse(()->Repair.safe(work,"/absolute"),"absolute resource restore refused");
        Files.delete(worklink);

        // Force installation to fail after using a completely cached download,
        // then retry without contacting any network.
        File retry=archive(temp.resolve("retry.zip").toFile(),"gradle-8.8","lib/gradle-launcher-8.8.jar");
        Setup.Part rp=part(retry,"gradle-8.8","gradle-8.8","lib/gradle-launcher-8.8.jar");
        File cached=s.downloadFile(rp);
        Fileset.mkdir(cached.getParentFile());
        Files.copy(retry.toPath(),cached.toPath());
        Path blocked=new File(base,rp.target).toPath();
        Files.createSymbolicLink(blocked,outside.toPath());
        pass(!Setup.ready(base,rp),"installed symlink is never treated as valid cache");
        refuse(()->s.prepareParts(false,Collections.singletonList(rp)),"unsafe install target refused");
        pass(cached.isFile() && Fileset.hash(cached).equals(rp.digest) && !s.archive.exists(),
            "verified download preserved after failed install");
        pass(Files.readString(sentinel.toPath()).equals("unchanged"),"external sentinel preserved");
        Files.delete(blocked);
        s.prepareParts(false,Collections.singletonList(rp));
        pass(Setup.ready(base,rp)&&!cached.exists(),"retry reused verified archive without network");
        File deleteMe=Fileset.checkedChild(base,new File(base,rp.target),"Invalid tool path");
        Fileset.erase(deleteMe);
        pass(!Setup.ready(base,rp),"tool removal succeeds through alias");

        // Optional integration run with actual, already downloaded official archives.
        for(String arg:args) {
          File zip=new File(arg);
          Setup.Part official=null;
          for(Setup.Part p:Setup.catalog()) if(p.bytes==zip.length() && p.digest.equals(Fileset.hash(zip))) {
            official=p;
            break;
          }
          if (official==null) throw new AssertionError("Unknown official archive "+zip.getName());
          Fileset.erase(Fileset.checkedChild(base,new File(base,official.target),"Invalid tool path"));
          s.local(new FileInputStream(zip));
          pass(Setup.ready(base,official),"real archive install "+official.label);
          s.prepareParts(true,Collections.singletonList(official));
          pass(Setup.ready(base,official),"real archive offline reuse "+official.label);
        }
      }
    } finally {
      Fileset.erase(temp.toFile());
    }
  }
}
