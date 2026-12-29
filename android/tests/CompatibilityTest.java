package com.yoet.apkforge.mobile;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public class CompatibilityTest {
 static void check(String title,boolean pass){
   if(!pass)throw new AssertionError(title);
   System.out.println("PASS "+title);
 }
 public static void main(String[] args)throws Exception{
   File tmp=Files.createTempDirectory("compat").toFile();
   try(Job job=new Job(new File(tmp,"log"))){
     File base=new File(tmp,"input"), app=new File(base,"app");
     Fileset.write(new File(base,"settings.gradle.kts"),Plan.REPOS+"include(\":app\")");
     File build=new File(app,"build.gradle.kts");
     String script="plugins { id(\"com.android.application\") version \"8.5.2\" }\n"
       +"android { namespace = \"demo.test\"; compileSdk = 34\n"
       +"defaultConfig { ndk { abiFilters += setOf(\"arm64-v8a\", \"x86_64\") } }\n"
       +"/* comment */ packaging { jniLibs { keepDebugSymbols += \"**/*.so\"; useLegacyPackaging = true } }\n"
       +"androidResources { noCompress += listOf(\"zip\",\"dat\") }\n"
       +"buildTypes { debug { isDebuggable = false } } }";
     Fileset.write(build,script);
     Fileset.write(new File(app,"src/main/AndroidManifest.xml"),"<manifest><application/></manifest>");
     Fileset.write(new File(app,"src/main/java/Test.java"),"package demo.test;\nclass Test {int a=android.R.string.ok,b=R.drawable.my_icon;}");
     Plan p=Plan.inspect(job,base,new File(tmp,"normal"));
     check("Kotlin DSL lists / glob",Fileset.read(new File(p.work,"app/build.gradle.kts")).contains("**/*.so"));
     check("ABI paths",Plan.nativePath("debug/jniLibs/x86_64/libc++_shared.so")&&!Plan.nativePath("main/assets/libx.so"));
     Repair r=new Repair("test",0);r.scan(job,base,null,"");
     check("local resource retained, framework ignored",r.preview().contains("my_icon")&&!r.preview().contains("string/ok"));
     Fileset.write(build,script+"\nval releaseLabel = \"custom\"");
     try {Plan.inspect(job,base,new File(tmp,"invalid"));throw new AssertionError();}
     catch(IOException e){check("unknown statement diagnostic",e.getMessage().contains("releaseLabel")||e.getMessage().contains("val"));}
     Fileset.write(new File(base,"gradle/libs.versions.toml"),"[versions]");
     Fileset.write(new File(base,"local.properties"),"sdk.dir=/ignored");
     Fileset.write(new File(base,"gradle.properties"),"custom=true\norg.gradle.jvmargs=-Xmx6g");
     Fileset.write(new File(base,"app/build/outputs/apk/debug/old.apk"),"old");
     Plan orig=Plan.original(job,base,new File(tmp,"orig"));
     check("original scripts preserved",orig.original&&orig.app.equals(":app")&&Fileset.hash(build).equals(Fileset.hash(new File(orig.work,"app/build.gradle.kts"))));
     check("catalog, project properties, no stale APK",new File(orig.work,"gradle/libs.versions.toml").isFile()&&orig.extra.contains("custom=true")&&!orig.extra.contains("6g")&&!new File(orig.work,"app/build").exists()&&!new File(orig.work,"local.properties").exists());
     job.flavor="freeChina";
     job.target="bundleRelease";
     Plan trusted=Plan.auto(job,base,new File(tmp,"fallback"),false,false);
     check("fallback and flavor",trusted.original&&trusted.task().equals(":app:bundleFreeChinaRelease"));
     try {Plan.auto(job,base,new File(tmp,"quick"),false,true);throw new AssertionError();}
     catch(IOException expected){check("quick/repair never execute fallback",true);}
     job.flavor="free --init-script test";
     try {Plan.auto(job,base,new File(tmp,"badTask"),true,false);throw new AssertionError();}
     catch(IOException expected){check("invalid flavor blocked",expected.getMessage().contains("Invalid product flavor"));}
     job.flavor="";
     Set<String> versions=new HashSet<>();
     for(Setup.Part part:Setup.catalog())check(part.label+" unique pin",versions.add(part.target)&&part.digest.matches("[a-f0-9]{64}")&&part.bytes>0);
     check("Gradle catalog",Setup.supported("7.6.4")&&Setup.supported("8.10.2")&&Setup.supported("9.1.0")&&!Setup.supported("../gradle-8.7"));
     File sites=new File(tmp,"sites");
     Fileset.write(new File(sites,"index.html"),"<html>home</html>");
     Fileset.write(new File(sites,".env"),"private");
     Plan site=Plan.inspect(job,sites,new File(tmp,"site"));
     check("site excludes secrets",!new File(site.work,"app/src/main/assets/site/.env").exists());
     Fileset.write(new File(sites,"other/index.html"),"<html/>");
     try{Plan.inspect(job,sites,new File(tmp,"ambiguous"));throw new AssertionError();}
     catch(IOException expected){check("multiple sites refused",expected.getMessage().contains("index.html"));}
   }finally{Fileset.erase(tmp);}
 }
}
