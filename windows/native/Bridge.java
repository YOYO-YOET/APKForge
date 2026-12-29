package com.yoet.apkforge.mobile;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Standalone JVM adapter for the desktop client. No project classes on the classpath. */
public final class Bridge {
  public static void main(String[] args) throws Exception {
    if(args.length==2 && args[0].equals("--verify-bundle")){
      File temp=Files.createTempDirectory("bundle-check").toFile();
      try(Job job=new Job(temp)){
        BundleCheck.verify(job,new File(args[1]));
        System.out.println(job.unsigned?"UNSIGNED":"VERIFIED");
      }finally{Fileset.erase(temp);}
      return;
    }
    if(args.length==3 && args[0].equals("--layout")){
      File target=new File(args[2]).getCanonicalFile();
      if(target.exists())throw new IOException("Output already exists");
      try(Job j=new Job(new File(target.getParent(),"layout-report"))){
        Plan p=Plan.inspect(j,new File(args[1]).getCanonicalFile(),target);
        System.out.println(p.layout);
      }
      return;
    }
    File root = new File(args[0]).getCanonicalFile();
    File work = root.getParentFile();
    try (Job j = new Job(new File(work, "analysis"))) {
      Repair r = new Repair(args[1], 0);
      BufferedReader input = new BufferedReader(new InputStreamReader(System.in, UTF_8));
      Repair.Predictor model =
          q -> {
            System.out.println(Base64.getEncoder().encodeToString(q.getBytes(UTF_8)));
            return new String(Base64.getDecoder().decode(input.readLine()), UTF_8);
          };
      r.scan(j, root, args[2].equals("model") ? model : null, "");
      r.apply(root, j);
      File plan = new File(work, "changes");
      Fileset.write(new File(work, "diff.txt"), r.preview());
      for (String path : r.additions.keySet())
        Fileset.write(Repair.safe(plan, path), r.additions.get(path));
      ArrayList<String> names = new ArrayList<>();
      for (Map.Entry<String, String> e : r.binaries.entrySet())
        names.add(e.getKey() + "\t" + e.getValue());
      Files.write(new File(work, "copies.txt").toPath(), names, UTF_8);
    }
  }
}
