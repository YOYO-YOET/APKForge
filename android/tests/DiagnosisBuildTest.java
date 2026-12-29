package com.yoet.apkforge.mobile;

import java.io.*;

/** Host integration: import an actual archive, run Gradle offline and analyse the recorded failure. */
public class DiagnosisBuildTest {
  public static void main(String[] args) throws Exception {
    HostAcceptance.base = new File(args[0]).getCanonicalFile();
    File archive = new File(args[1]), dir = new File(args[2]);
    String expected = args[4], sha = Fileset.hash(archive);
    try (Job j = new Job(new File(dir, "report"))) {
      File input = new File(dir, "src");
      Fileset.unpack(j, archive, input, true);
      Plan p = Plan.auto(j, input, new File(dir, "project"), true, false);
      Engine e = HostAcceptance.engine(j);
      e.probe();
      try {
        e.build(p, true);
        if (!expected.equals("success") || j.apk == null || !j.apk.isFile())
          throw new AssertionError("Unexpected result");
        System.out.println("PASS " + archive.getName() + " verified APK");
      } catch (IOException ex) {
        Diagnosis d = Diagnosis.analyze(new FileInputStream(args[3]), j.transcript, String.valueOf(ex.getMessage()));
        j.fail(ex);
        if (expected.equals("method") && j.failure.contains("依赖或插件解析失败")) throw new AssertionError("Misleading dependency hint");
        if (!expected.equals(d.code()) || d.line < 1) throw new AssertionError(d.display(false),ex);
        System.out.println("PASS " + archive.getName() + " " + d.code() + " " + d.location + " log=" + d.line);
      }
      if (!sha.equals(Fileset.hash(archive))) throw new AssertionError("Input changed");
    }
  }
}
