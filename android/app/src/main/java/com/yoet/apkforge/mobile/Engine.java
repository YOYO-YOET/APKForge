package com.yoet.apkforge.mobile;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.android.apksig.ApkVerifier;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipFile;
import java.util.jar.*;

/** Same Gradle path and verification gates for the phone and host acceptance runner. */
final class Engine {
  final Job job;
  final File base, jdk, java, aapt, watch, home, tmp, cache, sdk;
  final boolean phone;
  String hint = "", cause = "";
  final Set<String> uncached = new LinkedHashSet<>();
  String distribution="8.7";
  int tasks, downloads;
  long downloaded;

  Engine(Job job, File base, File jdk, File java, File aapt, File watch, File cache, boolean phone)
      throws Exception {
    this.job = job;
    this.base = base;
    this.jdk = jdk;
    this.java = java;
    this.aapt = aaptEntry(base, aapt);
    this.watch = watch;
    this.cache = cache;
    this.phone = phone;
    sdk = new File(base, "sdk");
    home = new File(base, "profile");
    tmp = new File(home, "tmp");
    Fileset.mkdir(tmp);
    Fileset.mkdir(cache);
    Fileset.mkdir(new File(home, ".android"));
  }

  // AGP 8.5.2 checks the suffix, then reconstructs <parent>/aapt2.
  // Keep the installed executable in nativeLibraryDir. Do not canonicalize the alias.
  static File aaptEntry(File base, File installed) throws IOException {
    File binary = installed.getAbsoluteFile();
    if (!binary.isFile() || !binary.canExecute())
      throw new IOException("AAPT2 文件缺失或不可执行 · " + binary);
    if (binary.getName().equals("aapt2")) return binary;
    File parent = new File(base, "aapt2-entry");
    File entry = new File(parent, "aapt2").getAbsoluteFile();
    Path link = entry.toPath();
    try {
      if (Files.isSymbolicLink(parent.toPath())) throw new IOException("Unexpected symlink");
      Fileset.mkdir(parent);
      // Android may move the install directory on every upgrade.
      if (Files.isSymbolicLink(link)) Files.delete(link);
      Files.createSymbolicLink(link, binary.toPath());
      if (!entry.canExecute() || !Files.isSameFile(link, binary.toPath()))
        throw new IOException("AAPT2 target mismatch");
      return entry;
    } catch (IOException | UnsupportedOperationException | SecurityException failure) {
      throw new IOException("无法设置 AAPT2 启动路径 · " + entry, failure);
    }
  }

  Map<String, String> env(ProcessBuilder pb) {
    Map<String, String> e = pb.environment();
    // Keep platform runtime paths only. Never pass the parent process' credentials.
    e.keySet()
        .removeIf(
            k ->
                !k.matches(
                    "ANDROID_(ROOT|DATA|ART_ROOT|I18N_ROOT|TZDATA_ROOT|RUNTIME_ROOT)|EXTERNAL_STORAGE|SYSTEMSERVERCLASSPATH|BOOTCLASSPATH"));
    e.put("LANG", "en_US.UTF-8");
    e.put("HOME", home.getPath());
    e.put("TMPDIR", tmp.getPath());
    e.put("JAVA_HOME", jdk.getPath());
    e.put("PATH", jdk + "/bin:" + (phone ? "/system/bin" : "/usr/bin:/bin"));
    e.put("ANDROID_USER_HOME", home + "/.android");
    e.put("ANDROID_HOME", sdk.getPath());
    e.put("ANDROID_SDK_ROOT", sdk.getPath());
    e.put("GRADLE_USER_HOME", cache.getPath());
    if (phone) e.put("LD_LIBRARY_PATH", jdk + "/lib/server:" + jdk + "/lib:" + base + "/arm/lib");
    return e;
  }

  // Use Gradle's single-use worker JVM on Bionic. In-process execution can
  // hang while shutting down the Gradle UDP file-lock listener under QEMU.
  String workerArgs() {
    return phone
        ? "-Xmx"+job.heap+"m -Dfile.encoding=UTF-8 -XX:ActiveProcessorCount="+(job.workers+1)+" -XX:+UseSerialGC"
              + " -XX:-UsePerfData -XX:TieredStopAtLevel=1 -Dorg.gradle.native=false"
              + " -Djdk.lang.Process.launchMechanism=VFORK -Duser.home="
            + home
        : "";
  }

  List<String> gradle() {
    List<String> args =
        new ArrayList<>(
            Arrays.asList(
                java.getPath(),
                "-XX:TieredStopAtLevel=1",
                "-XX:+UseSerialGC",
                "-XX:ActiveProcessorCount="+(job.workers+1),
                "-XX:-UsePerfData",
                phone ? (job.lowMemory?"-Xmx192m":"-Xmx320m") : "-Xmx1500m",
                "-Djava.io.tmpdir=" + tmp,
                "-Duser.home=" + home,
                "-Dfile.encoding=UTF-8",
                "-Dorg.gradle.jvmargs=" + workerArgs(),
                "-Dorg.gradle.native=false",
                "-Dorg.gradle.internal.instrumentation.agent=false",
                "-Djdk.lang.Process.launchMechanism=VFORK"));
    for (String s :
        "java.base/java.util java.base/java.lang java.base/java.lang.invoke java.prefs/java.util.prefs java.base/java.nio.charset java.base/java.net java.base/java.util.concurrent.atomic"
            .split(" ")) args.add("--add-opens=" + s + "=ALL-UNNAMED");
    File lib=new File(base,"gradle-"+distribution+"/lib");
    File cli=new File(lib,"gradle-gradle-cli-main-"+distribution+".jar");
    Collections.addAll(
        args,
        "-cp",
        (cli.isFile()?cli:new File(lib,"gradle-launcher-"+distribution+".jar")).getPath(),
        "org.gradle.launcher.GradleMain");
    return args;
  }

  void probe() throws Exception {
    job.phase("检查运行时与 AAPT2");
    run(
        base,
        Arrays.asList(java.getPath(), "-XX:-UsePerfData", "-XX:+UseSerialGC", "-version"),
        90);
    job.log("AAPT2 · " + aapt);
    run(base, Arrays.asList(aapt.getPath(), "version"), 40);
  }

  void build(Plan plan, boolean offline) throws Exception {
    hint = cause = "";
    uncached.clear();
    job.check();
    job.phase("准备 Gradle 工作副本");
    distribution=plan.gradle;
    Plan.require(Setup.supported(distribution),"Invalid Gradle version · "+distribution);
    if (phone) Plan.require(plan.blockers.isEmpty(),String.join("\n",plan.blockers));
    Plan.require(new File(base,"gradle-"+distribution+"/lib/gradle-launcher-"+distribution+".jar").isFile(),
        "Gradle missing / 缺少 Gradle "+distribution);
    Plan.require(job.target.matches("(assemble|bundle)(Debug|Release)"),"Invalid build task");
    job.unsigned=false;
    job.unsignedDigest="";
    String properties =
        plan.extra
            + "org.gradle.jvmargs="
            + workerArgs()
            + "\nandroid.aapt2FromMavenOverride="
            + aapt
            + "\n"
            + "org.gradle.java.installations.auto-detect=false\n"
            + "org.gradle.java.installations.auto-download=false\n"
            + "android.builder.sdkDownload=false\n"
            + "org.gradle.caching=true\n"
            + "org.gradle.parallel=false\n"
            + "kotlin.incremental=true\n"
            + "kotlin.compiler.execution.strategy=in-process\n"
            + (job.lowMemory ? "org.gradle.workers.max=1\norg.gradle.vfs.watch=false\n" : "");
    Fileset.write(new File(plan.work, "gradle.properties"), properties);
    job.log("运行参数 · 独立 Gradle 缓存、"+job.workers+" workers、Kotlin 进程内编译，SDK 自动下载关闭");
    job.log("AAPT2 · " + aapt);
    List<String> args = gradle();
    Collections.addAll(
        args,
        "--no-daemon",
        "--no-watch-fs",
        "--no-configuration-cache",
        "--max-workers="+job.workers,
        "--build-cache",
        "--console=plain",
        "--stacktrace");
    if (!job.lowMemory) args.add("--info");
    if (offline) args.add("--offline");
    else {
      File transfers = new File(base, "transfers.gradle");
      if (distribution.equals("8.7") && transfers.isFile()) Collections.addAll(args, "--init-script", transfers.getPath());
    }
    // Map only the reviewed Android plugin IDs to the exact artifact already in the cache.
    if (offline && !plan.original && Toolchain.stable(plan.agp)) {
      File mapping = new File(plan.work,"forge-android.init.gradle");
      Fileset.write(mapping,"beforeSettings { s -> s.pluginManagement.resolutionStrategy.eachPlugin { "
          + "if (requested.id.id in ['com.android.application','com.android.library'] && "
          + "requested.version == '"+plan.agp+"') useModule('com.android.tools.build:gradle:"+plan.agp+"') } }");
      Collections.addAll(args,"--init-script",mapping.getPath());
      job.log("Offline · Android plugins → com.android.tools.build:gradle:"+plan.agp);
    }
    args.add(plan.task());
    if(job.repairTests&&!job.release()){
      for(String mod:plan.modules){
        File tests=new File(plan.work,mod.substring(1).replace(':','/')+"/src/test");
        if(Layouts.has(tests,".java")||Layouts.has(tests,".kt")){
          args.add(mod+(plan.local.generated.contains(mod)?":test":":testDebugUnitTest"));
        }
      }
      job.log(args.get(args.size()-1).endsWith(":assembleDebug")?"No src/test sources / 未发现本地单测":"Unit tests requested / 已请求执行单测");
    }
    job.phase("Gradle 正在配置项目及解析依赖");
    job.log(
        "org.gradle.launcher.GradleMain "
            + String.join(
                " ",
                args.subList(args.indexOf("org.gradle.launcher.GradleMain") + 1, args.size())));
    File prior = new File(plan.work,plan.appDir()+"build/outputs/"+(job.bundle()?"bundle":"apk"));
    if (prior.exists()) {
      Plan.require(prior.getCanonicalFile().equals(prior.getAbsoluteFile()),"Invalid output path");
      Fileset.erase(prior);
    }
    run(plan.work, args, 3000);
    job.check();
    job.phase("验证产物 / Verify output");
    File folder=prior;
    String suffix=job.bundle()?".aab":".apk";
    List<File> outputs=new ArrayList<>();
    if(folder.isDirectory())try(java.util.stream.Stream<Path> stream=Files.walk(folder.toPath(),6)){
      for(Iterator<Path> it=stream.iterator();it.hasNext();){
        job.check();
        Path p=it.next();
        if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||!p.toString().endsWith(suffix))continue;
        String variant=p.getParent().getFileName().toString().toLowerCase(Locale.ROOT);
        String requested=job.flavor.toLowerCase(Locale.ROOT);
        boolean match=requested.isEmpty()?variant.endsWith(job.variant()):
            variant.equals(requested+job.variant()) || (variant.equals(job.variant()) &&
              p.getParent().getParent().getFileName().toString().equalsIgnoreCase(requested));
        if(match && p.toFile().getCanonicalPath().startsWith(plan.work.getCanonicalPath()+File.separator))outputs.add(p.toFile());
      }
    }
    Plan.require(outputs.size()==1,"请检查渠道名或 ABI 拆分 / Expected one output, check flavor and splits · "+job.target+" · "+outputs.size());
    File built=outputs.get(0);
    if(job.bundle())BundleCheck.verify(job,built);else verify(built);
    File out=new File(job.dir,built.getName());
    job.check();
    Fileset.move(built,out);
    job.apk=out;
  }

  static boolean noSigningData(File apk)throws IOException{
    try(ZipFile zip=new ZipFile(apk)){
      if(zip.stream().anyMatch(e->e.getName().toUpperCase(Locale.ROOT).matches("META-INF/[^/]+[.](SF|RSA|DSA|EC)")))return false;
    }
    try(InputStream in=new BufferedInputStream(new FileInputStream(apk))){
      byte[] buf=new byte[65536+16];
      for(int keep=0,n;(n=in.read(buf,keep,65536))!=-1;){
        int size=keep+n;
        if(new String(buf,0,size,"ISO-8859-1").contains("APK Sig Block 42"))return false;
        keep=Math.min(16,size); System.arraycopy(buf,size-keep,buf,0,keep);
      }
    }
    return true;
  }

  void verify(File apk) throws Exception {
    try (ZipFile z = new ZipFile(apk)) {
      ElfPages elf=new ElfPages();
      elf.apk(job,z);
      if(elf.count>0) {
        job.outputAlignment=elf.summary();
        job.log(job.outputAlignment);
      }
      for (String entry : new String[] {"AndroidManifest.xml", "classes.dex"})
        if (z.getEntry(entry) == null || z.getEntry(entry).getSize() <= 0)
          throw new IOException("无效 APK · 缺少 " + entry);
    }
    ApkVerifier.Result r = new ApkVerifier.Builder(apk).build().verify();
    if(!r.isVerified()&&job.release()&&noSigningData(apk)&&apk.getName().endsWith("-unsigned.apk")&&r.getSignerCertificates().isEmpty()){
      job.unsigned=true;
      job.unsignedDigest=Fileset.hash(apk);
      job.summary=apk.getName()+" · UNSIGNED / 未签名，不能安装 · SHA-256 "+job.unsignedDigest;
      job.log(job.summary);
      return;
    }
    if (!r.isVerified() || r.getSignerCertificates().isEmpty())
      throw new IOException("签名验证失败 · " + r.getErrors());
    String cert =
        Fileset.hex(
            MessageDigest.getInstance("SHA-256")
                .digest(r.getSignerCertificates().get(0).getEncoded()));
    job.summary =
        apk.getName()
            + " · "
            + Fileset.mb(apk.length())
            + " · "+job.variant()+"\n已验签  v1 "
            + r.isVerifiedUsingV1Scheme()
            + "  v2 "
            + r.isVerifiedUsingV2Scheme()
            + "  v3 "
            + r.isVerifiedUsingV3Scheme()
            + "\nSHA-256  "
            + Fileset.hash(apk);
    if (!job.outputAlignment.isEmpty()) job.summary+="\n"+job.outputAlignment;
    job.summary+="\nFROM-CACHE · "+job.cachedTasks;
    job.log(job.summary + "\n签名证书 SHA-256 " + cert);
  }

  void onLine(String s) {
    job.log(s);
    String lower = s.toLowerCase(Locale.ROOT);
    if (s.startsWith("[ForgeBytes] ") || s.startsWith("[ForgeRead] ")) {
      String[] tokens = s.split(" ");
      try {
        long value = Long.parseLong(tokens[1]);
        if (tokens[0].equals("[ForgeRead]")) {
          downloaded += Math.max(0, value);
          job.progress = "已读取依赖仓库数据 " + Fileset.mb(downloaded);
        } else if (tokens.length == 3) {
          long total = Long.parseLong(tokens[2]);
          job.progress = "当前传输 " + Fileset.mb(value) + (total > 0 ? " / " + Fileset.mb(total) : "");
        }
      } catch (NumberFormatException ignored) {
      }
      return;
    }
    if (s.startsWith("> Task ")) {
      tasks++;
      if(s.endsWith(" FROM-CACHE")) job.cachedTasks++;
      job.stage = s.substring(7, Math.min(s.length(), 115));
      job.progress = "收到 " + tasks + " 条任务状态 · 仓库读取 " + Fileset.mb(downloaded);
    } else if (s.startsWith("Downloading ")) {
      downloads++;
      String remote = s.split(" to ", 2)[0];
      String artifact = remote.substring(remote.lastIndexOf('/') + 1);
      job.progress =
          "依赖下载 " + downloads + " · " + artifact.substring(0, Math.min(artifact.length(), 120));
    }
    if (s.trim().startsWith("at ")) return;
    if (lower.contains("custom aapt2 location does not point to an aapt2 executable")) {
      hint = "Android 构建插件拒绝 AAPT2 路径，请重新运行环境自检";
      cause = s.trim();
      return;
    }
    if (cause.contains("Custom AAPT2 location")) return;
    if (lower.contains("no cached version of ") && uncached.size()<12) {
      String item=s.substring(lower.indexOf("no cached version of ")+"no cached version of ".length()).trim().split(" ",2)[0];
      if(item.matches("[A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+")) uncached.add(item);
    }
    if(s.matches(".*(?:build|settings)[.]gradle(?:[.]kts)?.*(?:line:|:)[ ]*[0-9]+.*")){
      hint="Gradle 脚本位置 / Gradle script";cause=s;
    } else if (lower.contains("could not find method ") || lower.contains("could not set unknown property")
        || lower.contains("could not get unknown property")) {
      hint = "Gradle 脚本配置错误 / Gradle configuration error";
      cause = s;
    } else if (lower.contains("could not resolve ")
        || lower.contains("could not find ")
        || lower.contains("no cached version")
        || lower.contains("could not get resource")
        || lower.contains("was not found in any")
        || lower.contains("offline mode")) {
      hint = "依赖或插件解析失败。检查版本、仓库网络和离线缓存";
      cause = s;
    } else if (lower.contains("manifest merger failed")) {
      hint = "清单合并冲突，请查看冲突的组件与属性";
      cause = s;
    } else if (lower.contains("android resource linking failed")
        || lower.contains("aapt2") && lower.contains("failed")) {
      hint = "资源处理失败，请检查 AAPT2 输出和资源路径";
      cause = s;
    } else if (s.contains(".kt:") || s.contains(".java:")) {
      hint = "源码编译错误，检查下方文件与行号";
      cause = s;
    } else if (lower.contains("outofmemoryerror") || lower.contains("cannot allocate memory")) {
      hint = "可用内存不足，请关闭后台应用再试";
      cause = s;
    } else if (lower.contains("permission denied") || lower.contains("cannot link executable")) {
      hint = "系统阻止进程启动或动态库不可用，请导出日志核对";
      cause = s;
    } else if (lower.contains("failed to find target")
        || lower.contains("sdk location not found")) {
      hint = "SDK 平台缺失，请重新检查环境";
      cause = s;
    } else if (lower.contains("pkix path") || lower.contains("unknownhostexception")) {
      hint = "仓库证书或域名解析失败，请检查网络与设备时间";
      cause = s;
    } else if (cause.isEmpty()
        && (s.startsWith("Execution failed") || s.startsWith("Error:") || s.startsWith("FAILURE:")))
      cause = s;
  }

  void run(File cwd, List<String> command, int limit) throws Exception {
    job.check();
    ArrayList<String> all = new ArrayList<>();
    all.add(watch.getPath());
    all.addAll(command);
    ProcessBuilder pb = new ProcessBuilder(all).directory(cwd).redirectErrorStream(true);
    env(pb);
    long start = System.nanoTime();
    Process p = pb.start();
    job.active = p;
    AtomicReference<Throwable> readError = new AtomicReference<>();
    Thread pump =
        new Thread(
            () -> {
              try (BufferedReader reader =
                  new BufferedReader(new InputStreamReader(p.getInputStream(), UTF_8), 32768)) {
                char[] buf=new char[8192];
                StringBuilder line=new StringBuilder();
                for (int n;(n=reader.read(buf))!=-1;) {
                  for(int i=0;i<n;i++) {
                    if(buf[i]=='\n') {
                      onLine(line.toString());
                      line.setLength(0);
                    } else if (buf[i]!='\r' && line.length()<32768) line.append(buf[i]);
                  }
                }
                if(line.length()>0) onLine(line.toString());
              } catch (Throwable e) {
                readError.set(e);
                try {
                  p.getOutputStream().close();
                } catch (IOException ignored) {
                }
              }
            },
            "forge-output");
    pump.start();
    try {
      while (!p.waitFor(300, TimeUnit.MILLISECONDS)) {
        job.check();
        if (TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start) > limit)
          throw new IOException("进程超时，已请求停止整个构建进程组");
      }
      pump.join(5000);
      job.check();
      if (pump.isAlive() || readError.get() != null)
        throw new IOException("日志流异常", readError.get());
      int code = p.exitValue();
      job.log("进程退出码 " + code);
      if (code != 0)
        throw new IOException(
            (hint.isEmpty() ? "进程失败，请导出日志查看首个错误" : hint) + " · " + code + "\n" + cause
            + (uncached.isEmpty() ? "" : "\n离线缓存缺少以下版本。联网后关闭离线模式重试，若仍失败请核对坐标和仓库\n"
            + String.join("\n",uncached)));
    } finally {
      try {
        p.getOutputStream().close();
      } catch (IOException ignored) {
      }
      if (!p.waitFor(5, TimeUnit.SECONDS)) p.destroyForcibly();
      pump.join(1500);
      job.active = null;
    }
  }
}
