package com.yoet.apkforge.mobile;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class RepairTest {
  static void ok(String label, boolean condition) {
    if (!condition) throw new AssertionError(label);
    System.out.println("PASS " + label);
  }

  interface Action {
    void run() throws Exception;
  }

  static void reject(String label, Action a) throws Exception {
    try {
      a.run();
      throw new AssertionError(label);
    } catch (IOException expected) {
      ok(label, true);
    }
  }

  public static void main(String[] args) throws Exception {
    File dir = Files.createTempDirectory("forge").toFile();
    try (Job j = new Job(new File(dir, "log"))) {
      ok(
          "https allowlist",
          ModelStore.allowed(new URL("https://cas-bridge.xethub.hf.co/x"))
              && !ModelStore.allowed(new URL("https://huggingface.co.evil.org"))
              && !ModelStore.allowed(new URL("http://dl.google.com")));
      ok("206 resume", ModelStore.offset(206, "bytes 128-255/256", 128, 128, 256) == 128);
      ok("200 restarts", ModelStore.offset(200, null, 128, 256, 256) == 0);
      reject("bad range", () -> ModelStore.offset(206, "bytes 0-255/256", 128, 256, 256));
      File bad = new File(dir, "bad.part");
      Fileset.write(bad, "wrong");
      reject(
          "corrupt complete download",
          () -> ModelStore.fetch(j, "https://huggingface.co", bad, 5, "bad"));
      ok("quarantine", !bad.exists());
      reject("path escape", () -> Repair.safe(dir, "../outside"));
      ok("reject script", Repair.value("string", "<script/>").isEmpty());
      ok(
          "allow numeric helper",
          Repair.javaAllowed(
              "Maths",
              "public class Maths { public static int add(int a, int b) { return a+b; } }"));
      ok(
          "interface",
          Repair.javaAllowed("Price", "public interface Price { int doubleIt(int x); }"));
      ok(
          "reject command",
          !Repair.javaAllowed(
              "X",
              "public class X {public int go(int x){ Runtime.getRuntime().exec(x); return x; }}"));
      ok(
          "reject dummy",
          !Repair.javaAllowed("X", "public class X {public int go(int x){return 0;} }"));
      File zip = new File(dir, "example.zip");
      String java =
          "package demo.app;\n"
              + "public class MainActivity extends android.app.Activity { protected void"
              + " onCreate(android.os.Bundle"
              + " b){super.onCreate(b);setTitle(R.string.welcome_message);} }\n";
      try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zip))) {
        z.putNextEntry(new ZipEntry("app/src/main/java/demo/app/MainActivity.java"));
        z.write(java.getBytes(UTF_8));
        z.closeEntry();
      }
      String sha = Fileset.hash(zip);
      File src = new File(dir, "src");
      Fileset.unpack(j, zip, src, true);
      Repair r = new Repair(sha, 0);
      r.scan(
          j,
          src,
          q -> {
            if (args.length == 0) return "Welcome";
            Process p =
                new ProcessBuilder(args[0], args[1])
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();
            try (OutputStream out = p.getOutputStream()) {
              out.write(q.getBytes(UTF_8));
            }
            String result = new String(p.getInputStream().readAllBytes(), UTF_8);
            if (p.waitFor() != 0) throw new IOException("inference");
            System.out.println("actual model: " + result);
            return result;
          },
          "");
      ok("staged and not written", !new File(src, "app/build.gradle").exists());
      System.out.println(r.preview());
      r.apply(src, j);
      ok("manifest + build + resource", r.additions.size() == 4);
      Plan plan = Plan.inspect(j, src, new File(dir, "work"));
      ok("plan accepted", plan.app.equals(":app"));
      reject("no overwrite", () -> r.apply(src, j));
      ok("original ZIP unchanged", sha.equals(Fileset.hash(zip)));
      if (args.length > 2) Layouts.copy(j, plan.work, new File(args[2]));
      File other = new File(dir, "other");
      Fileset.unpack(j, zip, other, true);
      Repair fail = new Repair(sha, 0);
      fail.scan(j, other, q -> "<bad/>", "");
      ok("invalid result, limited retry", fail.calls == 2 && fail.additions.size() == 3);
      j.cancel();
      reject("cancel", () -> r.apply(other, j));
    } finally {
      Fileset.erase(dir);
    }
  }
}
