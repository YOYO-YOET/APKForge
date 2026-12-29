package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;

public class DiagnosisTest {
  static File table, log;
  static Diagnosis check(String raw, String code, String location) throws Exception {
    Files.writeString(log.toPath(), raw);
    Diagnosis d = Diagnosis.analyze(new FileInputStream(table), log, "exit 1");
    if (!code.equals(d.code()) || !location.equals(d.location))
      throw new AssertionError(d.display(false));
    for (boolean en : new boolean[]{true, false})
      if (d.share(en).contains("private_user") || d.share(en).contains("gated"))
        throw new AssertionError("unsafe copy");
    System.out.println("PASS " + code + " " + d.location + " line=" + d.line + " count=" + d.count);
    return d;
  }
  public static void main(String[] args) throws Exception {
    table = new File(args[0]);
    log = File.createTempFile("forge", ".txt");
    try {
      String error = "e: file:///private_user/gated.kt:21:3 Unresolved reference: gated\n";
      Diagnosis d = check(error.repeat(2) + "detail\n".repeat(600) + "b.java:44: error: cannot find symbol",
          "symbol", "gated.kt:21");
      if (d.count != 2 || d.line != 1) throw new AssertionError();
      check("拒绝未知 Gradle 语句 · :app / build.gradle 第 11 行，未执行脚本", "script", "build.gradle:11");
      check("PKIX path building failed\n网络异常，重试一次 / One retry after transient network failure\n"+error,"symbol","gated.kt:21");
      check("at failed(Engine.java:315)\nFAILURE: Build failed","unknown","");
      check("Could not GET https://private_user:gated@example.com/\nPKIX path building failed","tls","");
      check("x".repeat(200000) + "\nNo space left on device", "disk", "");
      check("Could not resolve all files\nCould not find example.lib:foo:1.0","dependency","");
      String[] codes={"symbol","missing","method","exported","offline","dependency"};
      String[] locations={"MainActivity.java:8","AndroidManifest.xml:2","build.gradle:16","AndroidManifest.xml:3","",""};
      for (int i=1; i<args.length; i++) {
        System.out.print(args[i]+" ");
        check(Files.readString(Path.of(args[i])), codes[i-1], locations[i-1]);
      }
    } finally {
      Files.delete(log.toPath());
    }
  }
}
