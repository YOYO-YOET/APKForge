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
      throw new IOException("不是所需的官方 ZIP 版本，请核对 README 文件名和大小");
    } finally {
      clear();
    }
  }

  void prepare(boolean offline) throws Exception {
    for (Part p : PARTS) {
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
