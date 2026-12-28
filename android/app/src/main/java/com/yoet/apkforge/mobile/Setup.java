package com.yoet.apkforge.mobile;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Pinned distributions. Source project never controls URLs, checksums or extraction paths. */
final class Setup {
  static final class Part {
    final String label, url, digest, folder, target, probe;
    final long bytes;

    Part(
        String label,
        String url,
        long bytes,
        String digest,
        String folder,
        String target,
        String probe) {
      this.label = label;
      this.url = url;
      this.bytes = bytes;
      this.digest = digest;
      this.folder = folder;
      this.target = target;
      this.probe = probe;
    }
  }

  static final Part[] PARTS = {
    new Part(
        "Gradle 8.7",
        "https://downloads.gradle.org/distributions/gradle-8.7-bin.zip",
        134184980,
        "544c35d6bd849ae8a5ed0bcea39ba677dc40f49df7d1835561582da2009b961d",
        "gradle-8.7",
        "gradle-8.7",
        "lib/gradle-launcher-8.7.jar"),
    new Part(
        "SDK Platform 34",
        "https://dl.google.com/android/repository/platform-34-ext7_r03.zip",
        63180081,
        "16fdb74c55e59ae3ef52def135aec713508467bd56d7dabcd8c9be31fa8b20f3",
        "android-34",
        "sdk/platforms/android-34",
        "android.jar"),
    new Part(
        "Build Tools 34.0.0",
        "https://dl.google.com/android/repository/build-tools_r34-linux.zip",
        61224257,
        "e858c4b60069d0431051b225d384413b1643e1289b00a4825aed347f25bd510f",
        "android-14",
        "sdk/build-tools/34.0.0",
        "core-lambda-stubs.jar")
  };
  static final Part[] EXTRA={
    new Part("Build Tools 35.0.0","https://dl.google.com/android/repository/build-tools_r35_linux.zip",61958799L,"bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88","android-15","sdk/build-tools/35.0.0","core-lambda-stubs.jar"),
    new Part("Gradle 8.11.1","https://downloads.gradle.org/distributions/gradle-8.11.1-bin.zip",136920070L,"f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6","gradle-8.11.1","gradle-8.11.1","lib/gradle-launcher-8.11.1.jar"),
    new Part("Gradle 8.13","https://downloads.gradle.org/distributions/gradle-8.13-bin.zip",136983045L,"20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78","gradle-8.13","gradle-8.13","lib/gradle-launcher-8.13.jar"),
    new Part("Gradle 8.9","https://downloads.gradle.org/distributions/gradle-8.9-bin.zip",136114148L,"d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab","gradle-8.9","gradle-8.9","lib/gradle-launcher-8.9.jar"),
    new Part("SDK Platform 33","https://dl.google.com/android/repository/platform-33-ext3_r03.zip",67334237L,"b32b10f787867987f03ae8e101d217e053a9065b7136379fb353b388379aed1d","android-13","sdk/platforms/android-33","android.jar"),
    new Part("SDK Platform 35","https://dl.google.com/android/repository/platform-35_r02.zip",64273788L,"0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0","android-35","sdk/platforms/android-35","android.jar"),
    new Part("SDK Platform 36","https://dl.google.com/android/repository/platform-36_r02.zip",65878410L,"37607369a28c5b640b3a7998868d45898ebcb777565a0e85f9acf36f29631d2e","android-36","sdk/platforms/android-36","android.jar")
  };
  static List<Part> requested(Plan p){
    if(p==null)return Arrays.asList(PARTS);
    ArrayList<Part> parts=new ArrayList<>();
    List<Part> all=new ArrayList<>(Arrays.asList(PARTS));
    Collections.addAll(all,EXTRA);
    for(Part part:all){
      if(part.target.equals("gradle-"+p.gradle)||part.target.equals("sdk/build-tools/34.0.0")
          ||part.target.equals("sdk/build-tools/35.0.0")&&(p.tools.equals("35.0.0")||p.agp.matches("8[.](?:[89]|1[0-9])[.].*"))
          ||part.target.startsWith("sdk/platforms/android-") && (p.platforms.isEmpty()?part==PARTS[1]:p.platforms.contains(Integer.parseInt(part.target.substring("sdk/platforms/android-".length())))))parts.add(part);
    }
    return parts;
  }

  final File base, archive, stage;
  final Job job;

  Setup(File base, Job job) throws IOException {
    this.base = base;
    this.job = job;
    Fileset.mkdir(base);
    archive = new File(base, "pending.part");
    stage = new File(base, "staging");
    clear();
  }

  void clear() throws IOException {
    Fileset.erase(archive);
    Fileset.erase(stage);
  }

  static boolean ready(File base, Part p) {
    File dest = new File(base, p.target);
    return new File(dest, p.probe).isFile() && new File(dest, ".forge-" + p.digest).isFile();
  }

  static long missing(File base) {
    long n = 0;
    for (Part p : PARTS) if (!ready(base, p)) n += p.bytes;
    return n;
  }

  void install(Part p) throws Exception {
    job.phase("校验 " + p.label);
    String hash = Fileset.hash(archive);
    job.log("SHA-256 " + hash);
    if (!hash.equals(p.digest) || archive.length() != p.bytes)
      throw new IOException("工具包校验失败，已拒绝安装");
    job.phase("安装 " + p.label);
    Fileset.unpack(job, archive, stage, false);
    File src = new File(stage, p.folder), dest = new File(base, p.target);
    if (!new File(src, p.probe).isFile()) throw new IOException("工具包内容不完整");
    Fileset.write(new File(src, ".forge-" + p.digest), p.label);
    job.check();
    if (!ready(base, p)) {
      Fileset.erase(dest);
      Fileset.move(src, dest);
    }
    job.log("安装完成 · " + p.label);
  }

  void local(InputStream in) throws Exception {
    job.phase("导入离线工具包");
    try {
      Fileset.receive(job, in, archive, 150 * Fileset.M, -1);
      for (Part p : PARTS)
        if (p.bytes == archive.length()) {
          install(p);
          return;
        }
      for(Part p:EXTRA)if(p.bytes==archive.length()){install(p);return;}
      throw new IOException("不是所需的官方 ZIP 版本，请核对 README 文件名和大小");
    } finally {
      clear();
    }
  }

  void prepare(boolean offline) throws Exception {prepare(offline,null);}
  void prepare(boolean offline,Plan plan) throws Exception {
    if(plan!=null){
      Plan.require(plan.gradle.matches("8[.](7|9|11[.]1|13)"),"Gradle "+plan.gradle+" · available: 8.7 / 8.9 / 8.11.1 / 8.13");
      for(int api:plan.platforms)Plan.require(api>=33&&api<=36,"SDK "+api+" · available: 33–36");
    }
    for (Part p : requested(plan)) {
      job.check();
      if (ready(base, p)) {
        job.log("已安装 " + p.label);
        continue;
      }
      if (offline) throw new IOException("离线模式缺少 " + p.label + "，请导入对应 ZIP");
      try {
        for (int i = 1; ; i++) {
          try {
            download(p);
            break;
          } catch (IOException e) {
            job.check();
            job.log("下载失败 · " + p.label + " · " + e);
            if (i >= 3)
              throw new IOException("下载 " + p.label + " 失败，可改用离线导入 · " + e.getMessage(), e);
            Thread.sleep(i * 1000L);
          }
        }
        install(p);
      } finally {
        clear();
      }
    }
  }

  void download(Part p) throws Exception {
    job.phase("下载 " + p.label + " · " + Fileset.mb(p.bytes));
    File partial=new File(base,"downloads/"+p.digest+".part");
    ModelStore.fetch(job,p.url,partial,p.bytes,p.digest);
    Fileset.move(partial,archive);
  }

  void runtime(InputStream asset, String sha) throws Exception {
    try (InputStream in = asset) {
      File dest = new File(base, "arm");
      if (new File(dest, ".forge-" + sha).exists() && new File(dest, "jdk/lib/modules").isFile())
        return;
      job.phase("准备内置 ARM64 OpenJDK 17");
      Fileset.receive(job, in, archive, 130 * Fileset.M, -1);
      if (!Fileset.hash(archive).equals(sha)) throw new IOException("内置运行时校验失败");
      Fileset.unpack(job, archive, stage, false);
      Fileset.write(new File(stage, ".forge-" + sha), "17");
      Fileset.erase(dest);
      Fileset.move(stage, dest);
    } finally {
      clear();
    }
  }
}
