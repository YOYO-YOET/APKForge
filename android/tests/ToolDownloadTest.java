package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Network integration test. All writes are scoped to a dedicated empty fixture directory. */
public final class ToolDownloadTest {
  public static void main(String[] args) throws Exception {
    File base = new File(args[0]).getCanonicalFile();
    if (!base.mkdir()) throw new IOException("Use a new directory");
    try(Job job = new Job(new File(base,"report"))) {
      Setup setup = new Setup(base,job);
      if (args.length>1) {
        setup.local(new FileInputStream(args[1]));
        Plan.require(Setup.ready(base,ArmJdk.JAVA21),"JDK 21 not installed");
        System.out.println("PASS JDK 21 ARM64 verified package and extraction");
        return;
      }
      DistributionIndex index=new DistributionIndex(base,job);
      Plan.require(index.publisherGradle("8.7.3",false).equals("8.9"),"Publisher metadata");
      Plan.require(index.publisherGradle("8.7.3",true).equals("8.9"),"Offline metadata");
      System.out.println("PASS AGP 8.7.3 publisher metadata and offline cache");
      for (String target : new String[]{"gradle-8.10.1","sdk/platforms/android-29"}) {
        Setup.Part part=DistributionIndex.describe(target);
        Plan.require(part.digest.isEmpty(),"Fixture must exercise remote index");
        List<Setup.Part> list=Collections.singletonList(part);
        try {
          setup.prepareParts(true,list);
          throw new AssertionError("missing tool accepted offline");
        } catch(IOException expected) { Plan.require(expected.getMessage().contains("Offline"),expected.getMessage()); }
        setup.prepareParts(false,list);
        setup.prepareParts(true,list);
        Plan.require(Setup.ready(base,part),part.label);
        System.out.println("PASS "+part.label+" · online download + offline reuse · "+Setup.installedHash(new File(base,target)));
      }
    }
  }
}
