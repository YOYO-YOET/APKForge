package com.yoet.apkforge.mobile;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** A single build, with a bounded live tail and a full disk log. */
final class Job implements Closeable {
  final long start = System.nanoTime();
  final File dir, transcript;
  volatile boolean cancelled, finished, success;
  volatile String stage = "准备工作区", detail = "", progress = "", summary = "", failure = "";
  volatile String whyZh = "", whyEn = "", shareZh = "", shareEn = "";
  volatile long end;
  volatile File apk; boolean repairTests, unsigned;
  volatile String unsignedDigest = "";
  String target="assembleDebug", flavor="";
  int workers=2, heap=1500;
  long pageBytes, availableMiB;
  boolean lowMemory;
  String sourceAlignment="", outputAlignment="";
  long cachedTasks;
  void memory(long available,int cpus,long free,boolean low) {
    availableMiB=available;
    lowMemory=low || available<1800;
    budget(available,cpus,free);
    if(lowMemory) {
      workers=1;
      heap=Math.min(768,heap);
      log("低内存配置 / Low memory · "+heap+" MiB · 1 worker");
    }
  }
  void budget(long available,int cpus,long free){
    heap=(int)Math.min(2560,Math.max(512,available*40/100));
    workers=Math.max(1,Math.min(Math.min(4,Math.max(1,cpus/2)),heap/700));
    if(free<1800)workers=1;
    log("JVM "+heap+" MiB · "+workers+" workers · "+available+" MiB available");
  }
  boolean bundle(){return target.startsWith("bundle");}
  boolean release(){return target.endsWith("Release");}
  String variant(){return release()?"release":"debug";}
  volatile Process active;
  volatile Closeable stream;
  private final PrintWriter out;
  private final StringBuilder tail = new StringBuilder();
  private static final Pattern SECRET = Pattern.compile(
      "(?i)((?:password|passwd|passphrase|storepass|keypass|authorization|secret|token|api[_.-]?key|credential|signing[.]key)\\b['\"]?\\s*[:=])[^\\r\\n]*");
  private static final Pattern AUTH = Pattern.compile("(?i)(https?://)[^/\\s]+@");
  private static final Pattern QUERY = Pattern.compile("(?i)(https?://[^\\s?]+)\\?[^\\s]+");

  Job(File dir) throws IOException {
    this.dir = dir;
    Fileset.mkdir(dir);
    transcript = new File(dir, "build.log");
    out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(transcript), UTF_8), true);
  }

  private static final Pattern CLI_SECRET = Pattern.compile(
      "(?i)((?:--?(?:storepass|keypass|ks-pass|key-pass|password|token)|Bearer)\\s+)[^\\r\\n]+");
  static String clean(String line) {
    String safe = AUTH.matcher(CLI_SECRET.matcher(line).replaceAll("$1***")).replaceAll("$1***@");
    safe = QUERY.matcher(safe).replaceAll("$1?***");
    return SECRET.matcher(safe).replaceAll("$1***");
  }

  synchronized void log(String msg) {
    if (msg.length()>32768) msg=msg.substring(0,32768)+" … [truncated]";
    String line = clean(msg);
    out.println(line);
    tail.append(line).append('\n');
    if (tail.length() > 14000) tail.delete(0, tail.length() - 10000);
  }

  synchronized void clearLog(){
    if(finished)tail.setLength(0);
  }

  synchronized String recent() {
    return tail.toString();
  }

  void phase(String name) {
    stage = name;
    progress = "";
    log("\n▶ " + name);
  }

  long seconds() {
    return TimeUnit.NANOSECONDS.toSeconds((end == 0 ? System.nanoTime() : end) - start);
  }

  void check() throws IOException {
    if (cancelled) throw new InterruptedIOException("已取消");
    if (seconds() >= 3600) throw new InterruptedIOException("任务超时，已达到 60 分钟上限");
  }

  void cancel() {
    if (finished) return;
    cancelled = true;
    stage = "正在停止";
    new Thread(
            () -> {
              try {
                Process p = active;
                if (p != null) p.getOutputStream().close();
              } catch (IOException ignored) {
              }
              try {
                Closeable c = stream;
                if (c != null) c.close();
              } catch (IOException ignored) {
              }
            },
            "cancel-forge")
        .start();
  }

  void fail(Throwable e) {
    failure =
        cancelled
            ? "已取消"
            : clean(e.getClass().getSimpleName() + " · " + String.valueOf(e.getMessage()));
    stage = cancelled ? "已取消" : "任务失败";
    log(stage + "  " + failure);
    if (!cancelled) {
      StringWriter sw = new StringWriter();
      e.printStackTrace(new PrintWriter(sw));
      log(sw.toString());
    }
  }

  @Override
  public synchronized void close() {
    end = System.nanoTime();
    log("用时 " + seconds() + " 秒");
    out.close();
    finished = true;
  }
}
