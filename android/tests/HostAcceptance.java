package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class HostAcceptance {
  static File base;

  static File path(String s) {
    return new File(base, s);
  }

  static Engine engine(Job j) throws Exception {
    if (System.getProperty("forge.guest") != null) {
      File armjdk = new File(System.getProperty("forge.guest"));
      return new Engine(
          j,
          base,
          armjdk,
          new File(armjdk, "bin/java"),
          new File(armjdk, "bin/aapt2"),
          path("watch"),
          path("gradle-cache"),
          false);
    }
    File jdk = new File(System.getProperty("java.home"));
    return new Engine(
        j,
        base,
        jdk,
        new File(jdk, "bin/java"),
        new File(System.getProperty("forge.aapt",path("sdk/build-tools/34.0.0/aapt2").getPath())),
        path("watch"),
        path("gradle-cache"),
        false);
  }

  public static void main(String[] args) throws Exception {
    base = new File(args[0]).getCanonicalFile();
    if (args[1].equals("install")) {
      try (Job j = new Job(path("results/environment"))) {
        Setup setup = new Setup(base, j);
        for (int i = 2; i < 5; i++) setup.local(new FileInputStream(args[i]));
        setup.prepare(true);
        setup.runtime(
            new FileInputStream(args[5]),
            "11fee4e556cd604566b76703ff80bb866b2d34ab70c026a1eaed15d7e2860d3f");
        path("sdk/build-tools/34.0.0/aapt2").setExecutable(true);
        engine(j).probe();
      }
      return;
    }
    int errors = 0;
    for (int i = 2; i < args.length; i++) {
      String name = args[i];
      File zip = new File(args[1], name + ".zip");
      String before = Fileset.hash(zip);
      File run = path("results/" + name), temp = path("jobs/" + name);
      Fileset.erase(temp);
      Fileset.erase(run);
      Fileset.mkdir(temp);
      boolean want = name.matches("web-only|java|kotlin|multi|common|legacy|rift|classic|bare-kotlin|only-module|solo-kotlin|no-settings|source-jar|source-project|recover-include|local-jar|local-aar|kotlin-source-jar");
      Job j = new Job(run);
      try {
        File src = new File(temp, "unpacked");
        Fileset.unpack(j, zip, src, true);
        Plan plan = Plan.inspect(j, src, new File(temp, "project"));
        if (name.equals("cancel"))
          new Thread(
                  () -> {
                    try {
                      Thread.sleep(1600);
                      j.cancel();
                    } catch (Exception e) {
                      throw new AssertionError(e);
                    }
                  })
              .start();
        Engine e = engine(j);
        if (System.getProperty("forge.aapt")!=null) e.probe();
        e.build(plan, true);
        j.success = true;
      } catch (Exception e) {
        j.fail(e);
      } finally {
        j.close();
        Fileset.erase(temp);
      }
      boolean pass =
          j.success == want && before.equals(Fileset.hash(zip)) && (j.apk != null) == want;
      if (name.equals("bad-dependency"))
        pass &= j.failure.contains("does-not-exist") || j.recent().contains("does-not-exist");
      if (name.equals("cancel")) pass &= j.cancelled && j.seconds() < 12;
      if (name.equals("injection")) pass &= j.failure.contains("未知 Gradle");
      if (name.matches("unsafe-xml|unsafe-build|flat-key|malformed|ambiguous"))
        pass &= !j.recent().contains("GradleMain") && !j.success;
      if(name.matches("missing-jar|bad-jar|absent-project|source-mixed|processor-jar|unsafe-recovery|slip-jar|bomb-jar|split-jar|unsafe-aar|unsafe-path")) {
        pass &= !j.recent().contains("GradleMain");
        if(name.equals("missing-jar")) pass &= j.failure.contains("libs/core.jar");
        if(name.equals("absent-project")) pass &= j.failure.contains(":core");
        if(name.equals("source-mixed")) pass &= j.failure.contains("独立 Java");
        if(name.matches("bad-jar|processor-jar|slip-jar|bomb-jar|split-jar|unsafe-aar")) pass &= j.failure.contains("本地库无效");
        if(name.matches("unsafe-recovery|unsafe-path")) pass &= j.failure.contains("未知 Gradle");
      }
      if (!pass) errors++;
      System.out.println(
          (pass ? "PASS " : "FAIL ")
              + name
              + " "
              + j.seconds()
              + "s "
              + (j.success ? j.summary : j.failure));
    }
    if (errors != 0) throw new AssertionError(errors + " failures");
  }
}
