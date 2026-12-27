package com.yoet.apkforge.mobile;
import java.io.*;
import java.nio.file.*;

public class PreflightAcceptance {
  public static void main(String[] args)throws Exception {
    File out=new File(args[0]);Fileset.mkdir(out);
    for(String name:new String[]{"java","kotlin","multi","bad-dependency","plain","source-jar","source-project","recover-include","local-jar","local-aar"}){
      File zip=new File(args[1],name+".zip");
      String hash=Fileset.hash(zip);
      File dir=new File(out,name);
      Fileset.erase(dir);Fileset.mkdir(dir);
      boolean ok=false;Plan inspected=null;
      try(Job j=new Job(new File(dir,"result"))){
        try{
          Fileset.unpack(j,zip,new File(dir,"src"),true);
          inspected=Plan.inspect(j,new File(dir,"src"),new File(dir,"work"));ok=true;
        }catch(IOException expected){j.fail(expected);}
        String report=Preflight.report(out,new File(out,"absent-native"),ok,false,hash,inspected,false);
        String english=Preflight.display(report,true), chinese=Preflight.display(report,false);
        if(english.matches("(?s).*[一-龥].*") || !chinese.contains("待实测") || !english.contains("PENDING"))throw new AssertionError(english);
        if(ok && !(english.contains("assembleDebug") && english.contains("Declared dependencies"))) throw new AssertionError(english);
        if(name.matches("source-jar|source-project|recover-include|local-jar|local-aar") &&
            !(english.contains("Working copy") && chinese.contains("工作副本")))throw new AssertionError(english);
        if(name.equals("source-jar") && !(english.contains("java-library") && english.contains("libs/core.jar")))throw new AssertionError(english);
        if(!ok && !english.contains("BLOCKED"))throw new AssertionError(english);
        Fileset.write(new File(j.dir,"preflight.txt"),report);
        if(ok==name.equals("plain") || !report.contains("MISSING") || !report.contains("PENDING") || !report.contains(hash) || !Fileset.hash(zip).equals(hash))
          throw new AssertionError(name);
        System.out.println("PASS "+name+" report / source integrity / missing-tool and dependency states");
      }
    }
    String en=Words.text(true,"选择源码 ZIP 并测试");
    if(!en.equals("Choose ZIP & test"))throw new AssertionError(en);
    if(!Words.text(false,"选择源码 ZIP 并测试").equals("选择源码 ZIP 并测试"))throw new AssertionError("zh");
    System.out.println("PASS bilingual labels and reports");
    if(args.length>2){
      File entries=new File(args[2]);
      if(!Preflight.absent(entries).isEmpty()) throw new AssertionError(Preflight.absent(entries));
      if(!Preflight.absent(new File(out,"no-entries")).contains("libwatch.so"))throw new AssertionError("native launcher check");
      System.out.println("PASS launcher inventory and missing monitor detection");
    }
  }
}
