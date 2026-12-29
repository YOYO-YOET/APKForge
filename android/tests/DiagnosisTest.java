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
      check("warning: helper throws OutOfMemoryError\nFoo.java:7: error: cannot find symbol","symbol","Foo.java:7");
      check("w: file:///Foo.kt:1:1 OutOfMemoryError\nFoo.java:8: error: illegal start","source","Foo.java:8");
      check("e: file:///foo/Foo.kt:3:7: Unresolved reference: libs","symbol","Foo.kt:3");
      check("e: file:///foo/build.gradle.kts:3:7: Unresolved reference: libs","catalog","build.gradle.kts:3");
      check("Build file '/foo/build.gradle.kts' line: 7\nScript compilation error:","dsl","build.gradle.kts:7");
      if (Job.clean("Authorization: Bearer gated\nhttps://private_user:gated@test.invalid/x?a=gated\napi.key=gated").contains("gated"))
        throw new AssertionError("credential filter");
      if (args.length > 1) {
        for (String row : Files.readAllLines(Path.of(args[1]))) {
          String[] parts = row.split("\t",2);
          Files.writeString(log.toPath(), parts[1]);
          d = Diagnosis.analyze(new FileInputStream(table), log, "exit 1");
          if (!parts[0].equals(d.code())) throw new AssertionError(row + " -> " + d.code());
          System.out.println("PASS example " + d.code());
        }
      }
      String[] codes={"symbol","missing","method","exported","offline","dependency","dsl"};
      String[] locations={"MainActivity.java:8","AndroidManifest.xml:2","build.gradle:16","AndroidManifest.xml:3","","","build.gradle.kts:3"};
      for (int i=2; i<args.length; i++) {
        System.out.print(args[i]+" ");
        check(Files.readString(Path.of(args[i])), codes[i-2], locations[i-2]);
      }
    } finally {
      Files.delete(log.toPath());
    }
  }
}
