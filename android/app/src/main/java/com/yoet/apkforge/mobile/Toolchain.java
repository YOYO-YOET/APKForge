package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Stream;

/** Static compatibility floors, not an allowlist of downloadable versions. */
final class Toolchain {
  private static final String VERSION = "[1-9][0-9]{0,2}(?:[.][0-9]{1,3}){1,2}";
  static boolean stable(String value) { return value != null && value.matches(VERSION); }

  static int compare(String left, String right) {
    String[] a = left.split("[.]"), b = right.split("[.]");
    for (int i = 0; i < 3; i++) {
      int diff = (i<a.length ? Integer.parseInt(a[i]) : 0) - (i<b.length ? Integer.parseInt(b[i]) : 0);
      if (diff != 0) return diff;
    }
    return 0;
  }

  static String gradleFloor(String agp) {
    if (!stable(agp)) return "";
    String[] fields = agp.split("[.]");
    int minor = Integer.parseInt(fields[1]);
    String[] floors;
    switch (fields[0]) {
      case "7": floors = new String[]{"7.0.2","7.2","7.3.3","7.4","7.5"}; break;
      case "8": floors = new String[]{"8.0","8.0","8.2","8.4","8.6","8.7","8.7","8.9",
          "8.10.2","8.11.1","8.11.1","8.13","8.13","8.13"}; break;
      case "9": floors = new String[]{"9.1.0","9.3.1","9.4.1"}; break;
      default: return "";
    }
    return minor < floors.length ? floors[minor] : "";
  }

  static String defaultTools(String agp) {
    if (!stable(agp)) return "34.0.0";
    if (compare(agp,"9.0")>=0) return "36.0.0";
    if (compare(agp,"8.8")>=0) return "35.0.0";
    if (compare(agp,"8.2")>=0) return "34.0.0";
    return compare(agp,"8.1")>=0 ? "33.0.1" : "30.0.3";
  }

  static String kotlinFloor(String kotlin) {
    if (!stable(kotlin)) return "";
    if (compare(kotlin,"2.4")>=0) return "9.1.0";
    if (compare(kotlin,"2.3")>=0) return "8.13.2";
    if (compare(kotlin,"2.2")>=0) return "8.10";
    if (compare(kotlin,"2.1")>=0) return "8.6";
    if (compare(kotlin,"2.0")>=0) return "8.5";
    if (compare(kotlin,"1.9")>=0) return "8.0";
    return "";
  }

  static void select(Plan p) throws IOException {
    String floor = gradleFloor(p.agp);
    if (!p.wrapper) {
      if (p.agp.startsWith("7.")) p.gradle = "7.6.4";
      else if (!floor.isEmpty()) p.gradle = floor.equals("8.0") ? "8.0.2" : floor;
      else if (stable(p.agp)) p.gradle = ""; // Resolve the publisher's module metadata before install.
    }
    if (p.wrapper && !floor.isEmpty() && compare(p.gradle, floor)<0) {
      p.local.actions.add("AGP "+p.agp+" · Gradle "+p.gradle+" → "+floor+
          " (最低版本 / minimum, working copy only)");
      p.gradle = floor;
      p.wrapper = false;
      p.wrapperHash = "";
    }
    int target = p.requestedJava.isEmpty() ? 0 : Integer.parseInt(p.requestedJava);
    p.jdkVersion = target > 17 ? 21 : 17;
    // JDK 17 is the oldest VM shipped on Android. Match its Gradle runtime minimum,
    // and run on 8.5 or newer for JDK 21 without changing the imported wrapper.
    String runtimeFloor = p.jdkVersion==21 ? "8.5" : "7.3.3";
    if (!p.gradle.isEmpty() && compare(p.gradle,runtimeFloor)<0) {
      if (p.jdkVersion==21 && stable(p.agp) && compare(p.agp,"8.0")<0) {
        p.blockers.add("JDK 21 · AGP "+p.agp+" · 请更新插件 / update the Android plugin");
      } else {
        p.local.actions.add("JDK "+p.jdkVersion+" · Gradle "+p.gradle+" → "+runtimeFloor+
            " (工作副本 / working copy)");
        p.gradle=runtimeFloor;
        p.wrapper=false;
        p.wrapperHash="";
      }
    }
    if (target>21 || (p.exactJdk!=0 && p.exactJdk!=17 && p.exactJdk!=21))
      p.blockers.add("Java toolchain "+(p.exactJdk!=0?p.exactJdk:target)+" · 需要匹配 JDK / use desktop");
    String required = kotlinFloor(p.kotlinPlugin);
    if (!required.isEmpty() && stable(p.agp) && compare(p.agp,required)<0)
      p.blockers.add("Kotlin "+p.kotlinPlugin+" 至少需要 AGP "+required+" / requires AGP "+required);
    if (p.compose && stable(p.kotlinPlugin) && compare(p.kotlinPlugin,"2.0")>=0
        && !p.composePlugin && !p.original)
      p.blockers.add("Kotlin 2+ · 请应用 Compose 插件 / apply org.jetbrains.kotlin.plugin.compose");
    if (p.buildTools.isEmpty()) p.buildTools.add(p.defaultTools());
    else for (String version : new ArrayList<>(p.buildTools))
      if (compare(version,p.defaultTools())<0) p.buildTools.add(p.defaultTools());
    if (p.platforms.isEmpty()) {
      p.platforms.add(34);
      p.local.actions.add("未识别 compileSdk / compileSdk unresolved · SDK 34 fallback");
    }
  }

  static void scan(Plan p,File root) throws Exception {
    File props = new File(root,"gradle/wrapper/gradle-wrapper.properties");
    if (props.isFile()) {
      Properties values = new Properties();
      values.load(new StringReader(Fileset.read(props)));
      Matcher distribution = Plan.match("(?:^|/)gradle-("+VERSION+")-(bin|all)[.]zip$",
          values.getProperty("distributionUrl",""));
      Plan.require(distribution.find(),"无法识别 Gradle 版本 / Invalid Gradle distribution");
      p.gradle=distribution.group(1);
      p.wrapper=true;
      if ("bin".equals(distribution.group(2))) {
        p.wrapperHash = values.getProperty("distributionSha256Sum","").trim().toLowerCase(Locale.ROOT);
        Plan.require(p.wrapperHash.matches("[a-f0-9]{64}|"),"Invalid Wrapper SHA-256");
      } else p.local.actions.add("Gradle all → bin · 仅使用官方二进制 / official binaries only");
    }
    p.catalog = new File(root,"gradle/libs.versions.toml").isFile();
    try(Stream<Path> stream = Files.walk(p.work.toPath())){
      Iterator<Path> it = stream.iterator();
      while(it.hasNext()){
        p.job.check();
        File file = it.next().toFile();
        String name = file.getName();
        if (name.equals("buildSrc") || name.equals("build-logic")) p.buildLogic=true;
        if (!file.isFile() || !name.matches("(build|settings)[.]gradle([.]kts)?") || file.length()>131072) continue;
        String relative = p.work.toPath().relativize(file.toPath()).toString().replace(File.separatorChar,'/');
        if (relative.matches("(.*/)?(src|build|[.]gradle|[.]git|node_modules)/.*")) continue;
        String script = Fileset.read(file);
        try { script = Plan.withoutComments(script); }
        catch(IOException e) { if (!p.original) throw e; }
        scanScript(p,script);
      }
    }
    select(p);
    p.job.log(p.versionsText());
    for (String error : p.blockers) p.job.log(error);
  }

  private static void scanScript(Plan p, String s) throws IOException {
    p.compose |= s.contains("composeOptions") || s.contains("androidx.compose") ||
        Plan.match("\\bcompose\\s*=?\\s*true\\b",s).find();
    p.nativeBuild |= Plan.match("\\bexternalNativeBuild\\s*\\{",s).find();
    p.composePlugin |= s.contains(Plan.COMPOSE);
    Matcher alias = Plan.match("alias\\s*\\(\\s*libs\\.plugins\\.([\\w.]+)\\s*\\)",s);
    while(alias.find()) {
      String spec=p.aliases.plugins.get(alias.group(1));
      if (spec!=null) {
        String[] parts=spec.split(":");
        p.pluginVersion(parts[0],parts[1]);
      }
    }
    Matcher id = Plan.match("(com[.]android[.](?:application|library)|org[.]jetbrains[.]kotlin[.](?:android|plugin[.]compose))[\"']\\s*\\)?\\s*version\\s*\\(?\\s*[\"']("+VERSION+")[\"']",s);
    while (id.find()) p.pluginVersion(id.group(1),id.group(2));
    if (p.agp.isEmpty()) p.agp=Plan.findVersion("com[.]android[.]tools[.]build:gradle:("+VERSION+")[\"']",s);
    if (p.kotlinPlugin.isEmpty())
      p.kotlinPlugin=Plan.findVersion("(?:kotlin-gradle-plugin:|kotlin\\([\"']android[\"']\\)\\s*version\\s*[\"'])("+VERSION+")[\"']",s);
    Matcher sdk = Plan.match("\\bcompileSdk(?:Version)?\\s*(?:=|\\()?\\s*[\"']?(?:android-)?([1-9]\\d{1,2})\\b",s);
    while(sdk.find()) p.platforms.add(Integer.parseInt(sdk.group(1)));
    Matcher release = Plan.match("\\bcompileSdk\\s*\\{[^{}]{0,2048}?\\b(?:version\\s*=\\s*release\\s*\\(|apiLevel\\s*=)\\s*([1-9]\\d{1,2})\\b",s);
    while(release.find()) p.platforms.add(Integer.parseInt(release.group(1)));
    Matcher language = Plan.match("\\b(?:sourceCompatibility|targetCompatibility)\\s*=?\\s*[\"']?(1[.]8|[1-9]\\d?)\\b",s);
    while(language.find()){
      int level=language.group(1).equals("1.8")?8:Integer.parseInt(language.group(1));
      if(p.requestedJava.isEmpty() || Integer.parseInt(p.requestedJava)<level)p.requestedJava=String.valueOf(level);
    }
    Matcher ref = Plan.match("\\bcompileSdk(?:Version)?\\s*(?:=|\\()?\\s*libs\\.versions\\.([\\w.]+?)\\.get\\(",s);
    while(ref.find()) {
      String value = p.aliases.values.getOrDefault(ref.group(1),"");
      if (value.matches("[1-9]\\d{1,2}")) p.platforms.add(Integer.parseInt(value));
    }
    Matcher bt = Plan.match("buildToolsVersion\\s*=?\\s*[\"']([1-9][0-9]{1,2}(?:[.][0-9]{1,3}){2})[\"']",s);
    while(bt.find()) p.buildTools.add(bt.group(1));
    if (p.ndkVersion.isEmpty()) p.ndkVersion=Plan.findVersion("\\bndkVersion\\s*=?\\s*[\"']([0-9]{1,3}(?:[.][0-9]{1,10}){2})[\"']",s);
    if (p.cmakeVersion.isEmpty()) p.cmakeVersion=Plan.findVersion("\\bcmake\\s*\\{[^{}]{0,4096}?\\bversion\\s*=?\\s*[\"']("+VERSION+")[\"']",s);
    Matcher java = Plan.match("(JavaVersion[.]VERSION_|jvmToolchain\\s*\\(\\s*|JavaLanguageVersion[.]of\\s*\\(\\s*|jvmTarget\\s*=?\\s*[\"']|JvmTarget[.]JVM_)(1[._]8|[0-9]{1,2})\\b",s);
    while (java.find()) {
      int v=java.group(2).startsWith("1_") || java.group(2).contains(".") ? 8 : Integer.parseInt(java.group(2));
      if (p.requestedJava.isEmpty() || Integer.parseInt(p.requestedJava)<v) p.requestedJava=String.valueOf(v);
      if (java.group(1).contains("(")) {
        if (p.exactJdk!=0 && p.exactJdk!=v) p.blockers.add("多个 JDK 工具链 / Multiple Java toolchains");
        p.exactJdk=v;
      }
    }
    if (p.original) {
      Matcher coord = Plan.match("[\"']([a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+)[\"']",s);
      while (coord.find() && p.deps.size()<200) if (!p.deps.contains(coord.group(1))) p.deps.add(coord.group(1));
      Matcher lib=Plan.match("\\blibs\\.([\\w.]+)",s);
      while (lib.find() && p.deps.size()<200) {
        String dep=p.aliases.libraries.get(lib.group(1));
        if(dep!=null && !p.deps.contains(dep)) p.deps.add(dep);
      }
    }
  }
}
