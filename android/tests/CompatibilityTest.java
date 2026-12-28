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
   }finally{Fileset.erase(tmp);}
 }
}
