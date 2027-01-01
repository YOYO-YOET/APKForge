package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Fast path for pinned distributions, with official metadata for other stable versions. */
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
    new Part("SDK Platform 36","https://dl.google.com/android/repository/platform-36_r02.zip",65878410L,"37607369a28c5b640b3a7998868d45898ebcb777565a0e85f9acf36f29631d2e","android-36","sdk/platforms/android-36","android.jar"),
    new Part("Gradle 7.6.4","https://downloads.gradle.org/distributions/gradle-7.6.4-bin.zip",122701480L,"bed1da33cca0f557ab13691c77f38bb67388119e4794d113e051039b80af9bb1","gradle-7.6.4","gradle-7.6.4","lib/gradle-launcher-7.6.4.jar"),
    new Part("Gradle 8.0.2","https://downloads.gradle.org/distributions/gradle-8.0.2-bin.zip",124116070L,"ff7bf6a86f09b9b2c40bb8f48b25fc19cf2b2664fd1d220cd7ab833ec758d0d7","gradle-8.0.2","gradle-8.0.2","lib/gradle-launcher-8.0.2.jar"),
    new Part("Gradle 8.2","https://downloads.gradle.org/distributions/gradle-8.2-bin.zip",128689645L,"38f66cd6eef217b4c35855bb11ea4e9fbc53594ccccb5fb82dfd317ef8c2c5a3","gradle-8.2","gradle-8.2","lib/gradle-launcher-8.2.jar"),
    new Part("Gradle 8.4","https://downloads.gradle.org/distributions/gradle-8.4-bin.zip",130979468L,"3e1af3ae886920c3ac87f7a91f816c0c7c436f276a6eefdb3da152100fef72ae","gradle-8.4","gradle-8.4","lib/gradle-launcher-8.4.jar"),
    new Part("Gradle 8.5","https://downloads.gradle.org/distributions/gradle-8.5-bin.zip",132519731L,"9d926787066a081739e8200858338b4a69e837c3a821a33aca9db09dd4a41026","gradle-8.5","gradle-8.5","lib/gradle-launcher-8.5.jar"),
    new Part("Gradle 8.6","https://downloads.gradle.org/distributions/gradle-8.6-bin.zip",132788867L,"9631d53cf3e74bfa726893aee1f8994fee4e060c401335946dba2156f440f24c","gradle-8.6","gradle-8.6","lib/gradle-launcher-8.6.jar"),
    new Part("Gradle 8.8","https://downloads.gradle.org/distributions/gradle-8.8-bin.zip",138039528L,"a4b4158601f8636cdeeab09bd76afb640030bb5b144aafe261a5e8af027dc612","gradle-8.8","gradle-8.8","lib/gradle-launcher-8.8.jar"),
    new Part("Gradle 8.10.2","https://downloads.gradle.org/distributions/gradle-8.10.2-bin.zip",136715430L,"31c55713e40233a8303827ceb42ca48a47267a0ad4bab9177123121e71524c26","gradle-8.10.2","gradle-8.10.2","lib/gradle-launcher-8.10.2.jar"),
    new Part("Gradle 8.12.1","https://downloads.gradle.org/distributions/gradle-8.12.1-bin.zip",136556486L,"8d97a97984f6cbd2b85fe4c60a743440a347544bf18818048e611f5288d46c94","gradle-8.12.1","gradle-8.12.1","lib/gradle-launcher-8.12.1.jar"),
    new Part("Gradle 8.14.3","https://downloads.gradle.org/distributions/gradle-8.14.3-bin.zip",137393837L,"bd71102213493060956ec229d946beee57158dbd89d0e62b91bca0fa2c5f3531","gradle-8.14.3","gradle-8.14.3","lib/gradle-launcher-8.14.3.jar"),
    new Part("Gradle 9.1.0","https://downloads.gradle.org/distributions/gradle-9.1.0-bin.zip",134528013L,"a17ddd85a26b6a7f5ddb71ff8b05fc5104c0202c6e64782429790c933686c806","gradle-9.1.0","gradle-9.1.0","lib/gradle-launcher-9.1.0.jar"),
    new Part("Build Tools 30.0.3","https://dl.google.com/android/repository/build-tools_r30.0.3-linux.zip",53134793L,"24593500aa95d2f99fb4f10658aae7e65cb519be6cd33fa164f15f27f3c4a2d6","android-11","sdk/build-tools/30.0.3","core-lambda-stubs.jar"),
    new Part("Build Tools 33.0.1","https://dl.google.com/android/repository/build-tools_r33.0.1-linux.zip",56003178L,"0fdf2746200ee21d50a837451350e14cb11a544cbb40be5e539a89164cf3b8e5","android-13","sdk/build-tools/33.0.1","core-lambda-stubs.jar"),
    new Part("Build Tools 36.0.0","https://dl.google.com/android/repository/build-tools_r36_linux.zip",63737259L,"5d9ac77fb6ff43d9da518a337b4fcf8f9097113df531d99ccefe80ef7ce8250b","android-16","sdk/build-tools/36.0.0","core-lambda-stubs.jar"),
    new Part("SDK Platform 30","https://dl.google.com/android/repository/platform-30_r03.zip",52328361L,"f3f5b75744dbf6ee6ed3e8174a71e513bfee502d0bc3463ea97e517bff68d84e","android-11","sdk/platforms/android-30","android.jar"),
    new Part("SDK Platform 31","https://dl.google.com/android/repository/platform-31_r01.zip",56475526L,"1d69fe1d7f9788d82ff3a374faf4f6ccc9d1d372aa84a86b5bcfb517523b0b3f","android-12","sdk/platforms/android-31","android.jar"),
    new Part("SDK Platform 32","https://dl.google.com/android/repository/platform-32_r01.zip",66108299L,"01d8da1c900e70fcf5da39767d5444e39928935b1a5927055ce749fc348ca7ae","android-12","sdk/platforms/android-32","android.jar")
  };
  static List<Part> catalog(){
    List<Part> all=new ArrayList<>(Arrays.asList(PARTS));
    Collections.addAll(all,EXTRA);
    all.add(ArmJdk.JAVA21);
    return all;
  }
  static boolean supported(String version) { return Toolchain.stable(version); }

  static List<Part> requested(Plan p) {
    if (p==null) return Arrays.asList(PARTS);
    ArrayList<Part> parts=new ArrayList<>();
    if (p.jdkVersion==21) parts.add(ArmJdk.JAVA21);
    if (!p.gradle.isEmpty()) parts.add(DistributionIndex.describe("gradle-"+p.gradle));
    for (int api:p.platforms) parts.add(DistributionIndex.describe("sdk/platforms/android-"+api));
    for (String version:p.buildTools) parts.add(DistributionIndex.describe("sdk/build-tools/"+version));
    return parts;
  }

  static List<Part> installedCatalog(File base) {
    List<Part> all=catalog();
    Set<String> included=new HashSet<>();
    for(Part part:all) included.add(part.target);
    for(String parent:new String[]{"","sdk/platforms/","sdk/build-tools/"}) {
      File[] files=new File(base,parent).listFiles();
      if(files==null) continue;
      for(File folder:files) {
        String target=parent+folder.getName();
        if(included.contains(target) || !folder.isDirectory() || Files.isSymbolicLink(folder.toPath())) continue;
        try {
          Part part=DistributionIndex.describe(target);
          if (ready(base,part)) all.add(part);
        } catch(IllegalArgumentException ignored) { /* unrelated folder */ }
      }
    }
    return all;
  }

  final File base, archive, stage;
  final Job job;

  Setup(File base, Job job) throws IOException {
    this.base = base;
    this.job = job;
    if (Files.isSymbolicLink(base.toPath())) throw new IOException("Invalid tool path");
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
    try {
      File dest = Fileset.checkedChild(base, new File(base,p.target),"Invalid tool path");
      if (!Fileset.checkedChild(dest,new File(dest,p.probe),"Invalid tool path").isFile()) return false;
      if (!p.digest.isEmpty())
        return Fileset.checkedChild(dest,new File(dest,".forge-"+p.digest),"Invalid tool path").isFile();
      return installedHash(dest).length()>0;
    } catch(IOException | SecurityException invalid) {
      return false;
    }
  }

  static String installedHash(File dest) {
    String[] markers=dest.list((dir,name)->name.matches("[.]forge-(?:[a-f0-9]{40}|[a-f0-9]{64})"));
    if (markers==null || markers.length!=1) return "";
    try {
      if (!Fileset.checkedChild(dest,new File(dest,markers[0]),"Invalid tool path").isFile()) return "";
      return markers[0].substring(7);
    } catch(IOException | SecurityException invalid) {
      return "";
    }
  }

  static long missing(File base) {
    return missing(base,null);
  }

  static long missing(File base,Plan plan) {
    long n = 0;
    for (Part p : requested(plan)) if (!ready(base,p)) n += p.bytes>0?p.bytes:160*Fileset.M;
    return n;
  }

  static long required(File base,Plan plan) {
    long bytes=missing(base,plan);
    return 600*Fileset.M+bytes*3+(plan!=null && plan.gradle.isEmpty()?450*Fileset.M:0);
  }

  void install(Part p) throws Exception {
    job.phase("校验 " + p.label);
    String algorithm=p.digest.length()==40?"SHA-1":"SHA-256";
    String hash = Fileset.hash(archive,algorithm);
    job.log(algorithm+" "+hash);
    if (!hash.equals(p.digest) || p.bytes>0 && archive.length()!=p.bytes)
      throw new IOException("工具包校验失败，已拒绝安装");
    job.phase("安装 " + p.label);
    File src = new File(stage,p.folder);
    File dest = Fileset.checkedChild(base,new File(base,p.target),"Invalid tool path");
    File previous = Fileset.checkedChild(base,new File(dest.getParentFile(),dest.getName()+".previous"),
        "Invalid tool path");
    if (p==ArmJdk.JAVA21) ArmJdk.extract(job,archive,src);
    else Fileset.unpack(job,archive,stage,false);
    if (p.folder.isEmpty()) {
      File[] children=stage.listFiles();
      Plan.require(children!=null && children.length==1 && children[0].isDirectory(),"Invalid SDK layout");
      src=children[0];
    }
    if (!new File(src, p.probe).isFile()) throw new IOException("工具包内容不完整");
    Fileset.write(new File(src, ".forge-" + p.digest), p.label);
    job.check();
    if (!ready(base, p)) {
      Fileset.checkedChild(base,dest,"Invalid tool path");
      Fileset.checkedChild(base,previous,"Invalid tool path");
      if (!dest.exists() && previous.isDirectory() && !Files.isSymbolicLink(previous.toPath()))
        Fileset.move(previous,dest);
      if (dest.exists()) {
        Fileset.erase(previous);
        Fileset.move(dest,previous);
      }
      try {
        Fileset.move(src,dest);
      } catch (IOException ex) {
        if (previous.exists() && !dest.exists()) Fileset.move(previous,dest);
        throw ex;
      }
      Fileset.erase(previous);
    }
    job.log("安装完成 · " + p.label);
  }

  void local(InputStream in) throws Exception {
    job.phase("导入离线工具包");
    try {
      Fileset.receive(job, in, archive, 150 * Fileset.M, -1);
      for (Part p : catalog())
        if (p.bytes == archive.length()) {
          install(p);
          return;
        }
      throw new IOException("不是所需的官方 ZIP 版本，请核对 README 文件名和大小");
    } finally {
      clear();
    }
  }

  void prepare(boolean offline) throws Exception {prepare(offline,null);}
  void prepare(boolean offline,Plan plan) throws Exception {
    if (plan!=null) {
      Plan.require(plan.blockers.isEmpty(),String.join("\n",plan.blockers));
      if (plan.gradle.isEmpty()) {
        plan.gradle=new DistributionIndex(base,job).publisherGradle(plan.agp,offline);
        job.log("AGP " + plan.agp + " · publisher Gradle " + plan.gradle);
      }
    }
    prepareParts(offline,requested(plan),plan==null?"":plan.wrapperHash);
  }

  void prepareParts(boolean offline,List<Part> parts) throws Exception {
    prepareParts(offline,parts,"");
  }

  private void prepareParts(boolean offline,List<Part> parts,String wrapperHash) throws Exception {
    DistributionIndex index=new DistributionIndex(base,job);
    for (Part request:parts) {
      job.check();
      boolean installed=ready(base,request);
      if (!installed && offline)
        throw new IOException("离线缓存缺少 / Offline cache missing · "+request.label);
      Part p=!installed && request.digest.isEmpty()?index.resolve(request):request;
      if (p.target.startsWith("gradle-") && !wrapperHash.isEmpty()) {
        String digest=p.digest.isEmpty()?installedHash(new File(base,p.target)):p.digest;
        Plan.require(wrapperHash.equals(digest),"Gradle SHA-256 mismatch · Wrapper 与官方校验值不符");
      }
      if (installed) {
        job.log("已安装 " + p.label);
        continue;
      }
      boolean downloaded = false;
      try {
        for (int i = 1; ; i++) {
          try {
            download(p);
            downloaded = true;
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
      } catch (Exception failure) {
        // A verified download that failed during installation is reusable.
        // On retry ModelStore will check the exact size and digest again.
        if (downloaded && archive.isFile()) {
          try {
            File partial = downloadFile(p);
            if (!Files.exists(partial.toPath(), LinkOption.NOFOLLOW_LINKS)) {
              Fileset.move(archive,partial);
              job.log("已保留下载缓存，下次重试重新校验 / Download cached for verified retry");
            }
          } catch (IOException cacheFailure) {
            failure.addSuppressed(cacheFailure);
          }
        }
        throw failure;
      } finally {
        clear();
      }
    }
  }

  File downloadFile(Part p) throws IOException {
    Plan.require(p.digest.matches("[a-f0-9]{40}|[a-f0-9]{64}"),"Invalid tool digest");
    return Fileset.checkedChild(base,new File(base,"downloads/"+p.digest+".part"),"Invalid tool path");
  }

  void download(Part p) throws Exception {
    job.phase("下载 " + p.label + (p.bytes>0?" · "+Fileset.mb(p.bytes):""));
    File partial=downloadFile(p);
    ModelStore.fetch(job,p.url,partial,p.bytes,p.digest);
    Fileset.move(partial,archive);
  }

  void runtime(InputStream asset, String sha) throws Exception {
    try (InputStream in = asset) {
      File dest = Fileset.checkedChild(base,new File(base,"arm"),"Invalid tool path");
      File old = Fileset.checkedChild(base,new File(base,"arm.previous"),"Invalid tool path");
      if (Fileset.checkedChild(dest,new File(dest,".forge-"+sha),"Invalid tool path").isFile()
          && Fileset.checkedChild(dest,new File(dest,"jdk/lib/modules"),"Invalid tool path").isFile())
        return;
      job.phase("准备内置 ARM64 OpenJDK 17");
      Fileset.receive(job, in, archive, 130 * Fileset.M, -1);
      if (!Fileset.hash(archive).equals(sha)) throw new IOException("内置运行时校验失败");
      Fileset.unpack(job, archive, stage, false);
      Fileset.write(new File(stage, ".forge-" + sha), "17");
      Fileset.checkedChild(base,dest,"Invalid tool path");
      Fileset.checkedChild(base,old,"Invalid tool path");
      if (!dest.exists() && old.isDirectory()) Fileset.move(old,dest);
      if (dest.exists()) {
        Fileset.erase(old);
        Fileset.move(dest,old);
      }
      try {
        Fileset.move(stage,dest);
      } catch (IOException error) {
        if (!dest.exists() && old.isDirectory()) Fileset.move(old,dest);
        throw error;
      }
      Fileset.erase(old);
    } finally {
      clear();
    }
  }
}
