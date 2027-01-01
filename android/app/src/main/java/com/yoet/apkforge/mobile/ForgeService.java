package com.yoet.apkforge.mobile;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.*;
import android.system.Os;
import android.system.OsConstants;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public final class ForgeService extends Service {
  static final String[] EXAMPLES = {
    "java",
    "kotlin",
    "multi",
    "bad-dependency",
    "plain",
    "classic",
    "bare-kotlin",
    "no-settings",
    "source-jar",
    "recover-include",
    "missing-jar",
    "ai-repair"
  };
  static final String ARM_SHA = "11fee4e556cd604566b76703ff80bb866b2d34ab70c026a1eaed15d7e2860d3f";
  static volatile Job latest;
  static volatile Repair proposal;
  static volatile String errorSha = "", diagnostic = "";

  static void resetRepair() {
    tested = false;
    proposal = null;
  }

  static volatile String testedSource = "", testedHash = "";
  static volatile boolean tested = false, needsTrust=false;
  static final String CHANNEL = "forgeBuild";
  private int lastStart;
  final ExecutorService worker = Executors.newSingleThreadExecutor();

  static String key(Intent i) {
    return i.getBooleanExtra("rules",false)+":"+i.getBooleanExtra("ai",false)+":"+i.getIntExtra("model",0)+":"+i.getBooleanExtra("quick",false)+":"+i.getStringExtra("flavor")+":"+i.getStringExtra("target")+":"+(i.getBooleanExtra("original",false) ? "original:" : "managed:") + (i.getIntExtra("example", -1) >= 0
        ? "sample:" + i.getIntExtra("example", -1)
        : String.valueOf(i.getData()));
  }

  static File root(Context c) {
    return new File(c.getNoBackupFilesDir(), "tools");
  }

  static File history(Context c) {
    return new File(c.getNoBackupFilesDir(), "Output");
  }

  @Override
  public IBinder onBind(Intent i) {
    return null;
  }

  @Override
  public void onCreate() {
    super.onCreate();
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(
        new NotificationChannel(CHANNEL, t("本地构建"), NotificationManager.IMPORTANCE_LOW));
  }

  String t(String s) {
    return Words.text(
        DisplayPolicy.english(
            getSharedPreferences("MainActivity", 0).getString("language", "system"),
            getResources().getConfiguration().getLocales().get(0).getLanguage()),
        s);
  }

  Notification notification() {
    PendingIntent open =
        PendingIntent.getActivity(
            this,
            3,
            new Intent(this, MainActivity.class).setAction("com.yoet.apkforge.SHOW_TASK"),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    return new Notification.Builder(this, CHANNEL)
        .setContentTitle(t("APK Forge 正在工作"))
        .setContentText(t("点按查看实时日志或取消任务"))
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setContentIntent(open)
        .setOngoing(true)
        .build();
  }

  @Override
  public int onStartCommand(Intent i, int flags, int id) {
    if (i==null || i.getAction()==null) {stopSelf(id);return START_NOT_STICKY;}
    startForeground(27, notification());
    lastStart=id;
    if (latest != null && !latest.finished) return START_NOT_STICKY;
    try {
      Job job = new Job(new File(history(this), String.valueOf(System.currentTimeMillis())));
      latest = job;
      worker.execute(
          () -> {
            File scratch = new File(getNoBackupFilesDir(), "scratch");
            try {
              Fileset.erase(scratch);
              Fileset.mkdir(scratch);
              execute(job, scratch, i);
              job.check();
              job.success = true;
              job.stage =
                  "get-tool".equals(i.getAction()) || "drop-tool".equals(i.getAction())
                      ? "工具管理完成 / Tools updated"
                      : i.getAction().startsWith("ai-")
                      ? "AI · 完成 / Done"
                      : "test".equals(i.getAction())
                          ? "源码测试完成"
                          : job.apk != null
                              ? (job.unsigned?"未签名产物 / Unsigned":"构建完成 · 已验签")
                              : Setup.missing(root(this)) == 0 ? "环境检查完成" : "仅导入部分工具";
              job.log(job.stage);
            } catch (Throwable t) {
              if (job.apk != null) {
                job.apk.delete();
                job.apk = null;
              }
              if ("build".equals(i.getAction())
                  && !job.cancelled
                  && job.recent().contains("error:")) {
                errorSha = testedHash;
                StringBuilder errors = new StringBuilder();
                for (String line : job.recent().split("\n"))
                  if (line.contains("error:") || line.contains("symbol:"))
                    errors.append(Repair.clip(line, 180)).append("\n");
                diagnostic = Repair.clip(errors.toString(), 500);
              }
              String failedAt = job.stage;
              if (!job.cancelled) {
                try (InputStream table = getAssets().open("diagnostics.tsv")) {
                  Diagnosis d = Diagnosis.analyze(table, job.transcript, String.valueOf(t.getMessage()));
                  job.whyZh = d.display(false);
                  job.whyEn = d.display(true);
                  job.shareZh = d.share(false);
                  job.shareEn = d.share(true);
                } catch (Exception ignored) {
                  // The original exception and log remain available if analysis fails.
                }
              }
              job.fail(t);
              if ("build".equals(i.getAction()) && job.failure.contains("源码已变化")) tested = false;
              String note =
                  "\n"
                      + (job.cancelled ? "CANCELLED / 已取消" : "FAILED / 失败")
                      + " — "
                      + failedAt
                      + "\n"
                      + job.failure;
              if (!job.whyZh.isEmpty() && !job.cancelled)
                note += "\n\n" + job.whyZh + "\n\n" + job.whyEn;
              if (job.failure.contains("依赖或插件解析失败"))
                note += "\nDependency resolution / 依赖解析: FAILED";
              if (job.summary.startsWith("APK Forge")) {
                if (note.contains("依赖解析: FAILED"))
                  job.summary = job.summary.replace("依赖解析: PENDING", "依赖解析: FAILED");
                if (failedAt.contains("验证产物"))
                  job.summary = job.summary.replace("编译及验签: PENDING", "编译及验签: FAILED");
              }
              if ("test".equals(i.getAction())) tested = false;
              try {
                Fileset.write(
                    new File(job.dir, "preflight.txt"),
                    job.summary + note + "\nSee build.log / 参阅构建日志");
              } catch (IOException ignore) {
              }
            } finally {
              try {
                Fileset.erase(scratch);
              } catch (Exception e) {
                job.log("工作副本清理失败 · " + e);
              }
              job.progress = "";
              job.close();
              new Handler(Looper.getMainLooper()).post(()->{
                if (latest==job) stopSelfResult(lastStart);
              });
            }
          });
    } catch (Exception e) {
      android.widget.Toast.makeText(
              this, t("无法创建工作区 · ") + e.getMessage(), android.widget.Toast.LENGTH_LONG)
          .show();
      stopSelf();
    }
    return START_NOT_STICKY;
  }

  @Override
  public void onDestroy() {
    Job j = latest;
    if (j != null && !j.finished) j.cancel();
    worker.shutdown();
    super.onDestroy();
  }

  InputStream open(Uri uri) throws Exception {
    if (uri == null || !"content".equals(uri.getScheme())) throw new IOException("请从系统文件选择器重新导入");
    InputStream in = getContentResolver().openInputStream(uri);
    if (in == null) throw new IOException("文件不可读");
    return in;
  }

  void execute(Job j, File tmp, Intent i) throws Exception {
    boolean offline = i.getBooleanExtra("offline", false);
    String action = i.getAction();
    File base = root(this), nativeDir = new File(getApplicationInfo().nativeLibraryDir);
    if("drop-tool".equals(action)||"get-tool".equals(action)){
      String target=i.getStringExtra("tool");
      Plan.require(target!=null,"Invalid tool");
      Setup.Part part=DistributionIndex.describe(target);
      if("get-tool".equals(action)){
        new Setup(base,j).prepareParts(offline,java.util.Collections.singletonList(part));
        j.summary=part.label+" · 已校验安装 / Verified and installed";
        return;
      }
      File dir=new File(base,part.target);
      Plan.require(dir.getCanonicalFile().equals(dir.getAbsoluteFile()),"Invalid path");
      Fileset.erase(dir);
      j.summary=part.label+" · 已删除 / Deleted";
      return;
    }
    ModelStore store = new ModelStore(base);
    int index = i.getIntExtra("model", 0);
    if (index < 0 || index > 2) throw new IOException("Model ID");
    if (action.startsWith("ai-")) {
      if (action.equals("ai-fetch") && !offline && index < 2) store.download(j, index);
      else if (action.equals("ai-import")) store.load(j, open(i.getData()));
      else if (action.equals("ai-delete")) store.remove(index);
      else if (action.equals("ai-clean")) {
        Fileset.erase(new File(base, "gradle-user/caches/modules-2"));
        Fileset.erase(new File(base, "gradle-original/caches/modules-2"));
        for(String home:new String[]{"gradle-user","gradle-original"}){
          Fileset.erase(new File(base,home+"/caches/build-cache-1"));
        }
        Fileset.erase(new File(base, "downloads"));
      } else throw new IOException("Offline / 离线模式或不支持的操作");
      j.summary =
          action.equals("ai-clean")
              ? "缓存已清理 / Cache cleared"
              : ModelStore.names[index] + " · " + store.model(index).length() + " B";
      return;
    }
    Setup setup = new Setup(base, j);
    j.pageBytes=Os.sysconf(OsConstants._SC_PAGESIZE);
    j.log(
        "APK Forge 0.9.3 · Android API "
            + Build.VERSION.SDK_INT
            + " · "
            + Arrays.toString(Build.SUPPORTED_ABIS)
            + " · 页大小 "
            + j.pageBytes
            + " · 剩余 "
            + Fileset.mb(base.getUsableSpace()));
    if (!android.os.Process.is64Bit() || !Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a"))
      throw new IOException("需要 Android ARM64 进程");
    Plan plan = null;
    if ("build".equals(action) || "test".equals(action)) {
      j.target=i.getStringExtra("target");
      if(j.target==null)j.target="assembleDebug";
      Plan.require(j.target.matches("(assemble|bundle)(Debug|Release)"),"Invalid task");
      ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
      ActivityManager manager=getSystemService(ActivityManager.class);
      manager.getMemoryInfo(info);
      j.memory(Math.max(0,info.availMem-info.threshold)/Fileset.M,
          Runtime.getRuntime().availableProcessors(),base.getUsableSpace()/Fileset.M,
          manager.isLowRamDevice() || info.lowMemory);
      if ("test".equals(action)) {
        needsTrust=false;
        tested = false;
        testedHash = "";
        testedSource = "";
      }
      j.phase("复制源码到私有目录");
      int sample = i.getIntExtra("example", -1);
      File zip = new File(tmp, "input.zip"), src = new File(tmp, "unpacked");
      InputStream in =
          sample >= 0
              ? getAssets().open("samples/" + EXAMPLES[sample] + ".zip")
              : open(i.getData());
      Fileset.receive(j, in, zip, 192 * Fileset.M, -1);
      String sha = Fileset.hash(zip);
      if ("build".equals(action)
          && (!tested || !key(i).equals(testedSource) || !sha.equals(testedHash)))
        throw new IOException("Source changed / 源码已变化，请重新测试");
      j.summary = Preflight.report(base, nativeDir, false, false, sha);
      j.phase("检查并解压源码包");
      Fileset.unpack(j, zip, src, true);
      Fileset.erase(zip);
      boolean original = i.getBooleanExtra("original", false);
      boolean ai = i.getBooleanExtra("ai", false);
      boolean repair = ai || i.getBooleanExtra("rules",false);
      Plan.require(!original || !repair, "Original mode excludes repair");
      if ("test".equals(action)) {
        proposal = null;
        if (repair) {
          j.phase("扫描与补齐 / Scan & repair");
          Repair next = new Repair(sha, index);
          File[] checked = {null};
          Repair.Predictor predictor =
              ai && store.model(index).exists()
                  ? prompt -> {
                    if (checked[0] == null) checked[0] = store.checked(index);
                    return Inference.ask(this, j, checked[0], prompt);
                  }
                  : null;
          if (ai && predictor == null) next.notes.add("未安装模型，仅规则扫描 / No model: rules only");
          next.scan(j, src, predictor, sha.equals(errorSha) ? diagnostic : "");
          j.check();
          proposal = next;
        }
      }
      Repair r = proposal;
      if (repair != (r != null) || repair && (!sha.equals(r.sha) || index != r.model))
        throw new IOException("Retest / 请重新测试");
      if (r != null) {
        r.apply(src, j);
        j.log(String.join("\n", r.notes));
      }
      j.flavor=i.getStringExtra("flavor");
      if(j.flavor==null)j.flavor="";
      plan=Plan.auto(j,src,new File(tmp,"project"),original,repair||i.getBooleanExtra("quick",false));
      if("test".equals(action))needsTrust=plan.original;
      else if(plan.original && (!needsTrust||!i.getBooleanExtra("trustedScripts",false)))
        throw new IOException("原始脚本需授权 / Review original scripts");
      Fileset.erase(src);
      ElfPages nativeFiles=new ElfPages();
      nativeFiles.sources(j,plan.work);
      if(nativeFiles.count>0)j.sourceAlignment=nativeFiles.summary();
      if (j.pageBytes==16384 && nativeFiles.incompatible>0)
        plan.local.actions.add("4 KiB ELF · 目标设备可能无法加载 / Rebuild for 16 KiB");
      if (plan.nativeBuild) plan.blockers.add("NDK "+plan.ndkVersion+" · CMake "+plan.cmakeVersion+
          " · 缺少 Android ARM64 宿主工具，请用桌面端编译或导入 jniLibs / Android host tools unavailable, use desktop or prebuilt jniLibs");
      if(j.availableMiB<768)plan.blockers.add("可用内存不足 / Low memory · "+j.availableMiB+" MiB");
      j.summary = Preflight.report(base, nativeDir, true, false, sha, plan, false);
      if (r != null) j.summary += "\n" + r.preview();
      String missing = Preflight.absent(nativeDir);
      if (!missing.isEmpty()) throw new IOException("系统没有解出可执行入口 · " + missing);
      Fileset.write(new File(j.dir, "preflight.txt"), j.summary);
      j.log(j.summary);
      Plan.require(plan.blockers.isEmpty(),String.join("\n",plan.blockers));
      if ("test".equals(action)) {
        testedSource = key(i);
        testedHash = sha;
        tested = true;
        return;
      }
    }
    long required=Setup.required(base,plan);
    if (!"import".equals(action) && base.getUsableSpace()<required)
      throw new IOException("可用空间不足，请至少释放至 " + Fileset.mb(required));
    if ("import".equals(action)) {
      ArrayList<Uri> list = i.getParcelableArrayListExtra("archives");
      if (list == null || list.size() > 3) throw new IOException("一次最多导入 3 个官方 ZIP");
      for (Uri uri : list) setup.local(open(uri));
      long more = Setup.missing(base);
      if (more != 0) {
        j.detail = "离线包已导入，还缺 " + Fileset.mb(more);
        j.log(j.detail);
        j.summary = j.detail;
        return;
      }
    }
    setup.runtime(getAssets().open("arm-runtime.zip"), ARM_SHA);
    setup.prepare(offline,plan);
    File jdk = ArmJdk.home(base,plan);
    ArmJdk.trustStore(base,jdk);
    // Android installd owns the executable files. Refresh links after package updates.
    for (String tool :
        "java javac jar jarsigner javadoc javap jlink jmod keytool jspawnhelper".split(" ")) {
      File exe = new File(nativeDir, "libjdk" + tool + ".so");
      if (!exe.canExecute()) throw new IOException("系统没有解出可执行入口 · " + exe.getName());
      File link = new File(jdk, (tool.equals("jspawnhelper") ? "lib/" : "bin/") + tool);
      Fileset.mkdir(link.getParentFile());
      Files.deleteIfExists(link.toPath());
      Os.symlink(exe.getAbsolutePath(), link.getAbsolutePath());
    }
    Engine e =
        new Engine(
            j,
            base,
            jdk,
            new File(nativeDir, "libjdkjava.so"),
            new File(nativeDir, "libaapt2.so"),
            new File(nativeDir, "libwatch.so"),
            new File(base, plan!=null && plan.original ? "gradle-original" : "gradle-user"),
            true);
    e.probe();
    if (plan != null)
      j.summary = Preflight.report(base, nativeDir, true, false, testedHash, plan, true);
    if (plan == null) {
      j.phase("检查 Gradle 8.7");
      List<String> args = e.gradle();
      args.add("--version");
      e.run(base, args, 180);
      j.summary = "JDK、AAPT2 和 Gradle 启动通过，平台文件就绪。项目依赖在首次构建时解析。";
      j.log(j.summary);
      Fileset.write(
          new File(j.dir, "preflight.txt"),
          "JDK 17 + AAPT2 + Gradle 8.7: PASS\n"
              + "SDK Platform 34 + Build Tools 34.0.0: PRESENT\n"
              + "Dependencies / 依赖: PENDING");
      return;
    }
    if (!offline) {
      try (InputStream observer = getAssets().open("transfers.gradle")) {
        Files.copy(
            observer,
            new File(base, "transfers.gradle").toPath(),
            StandardCopyOption.REPLACE_EXISTING);
      }
    }
    j.summary = Preflight.report(base, nativeDir, true, false, testedHash, plan, true);
    j.log(j.summary);
    if (proposal != null) j.repairTests = true;
    try {
      e.build(plan, offline);
    } catch (IOException ex) {
      j.check();
      if (plan.original
          || offline
          || !j.recent()
              .matches("(?is).*(read timed out|connection reset|HTTP 503|connect timed out).*"))
        throw ex;
      j.log("网络异常，重试一次 / One retry after transient network failure");
      e.build(plan, offline);
    }
    errorSha = "";
    diagnostic = "";
    if(j.bundle()){
      Fileset.write(new File(j.dir,"preflight.txt"),Preflight.report(base,nativeDir,true,true,testedHash,plan,true)+"\n"+j.summary);
      return;
    }
    PackageInfo pi = getPackageManager().getPackageArchiveInfo(j.apk.getPath(), 0);
    if (pi == null || pi.applicationInfo == null) throw new IOException("Android 无法读取 APK 包信息");
    String metadata =
        pi.packageName
            + " · "
            + pi.versionName
            + " ("
            + pi.getLongVersionCode()
            + ")\nminSdk "
            + pi.applicationInfo.minSdkVersion
            + " · targetSdk "
            + pi.applicationInfo.targetSdkVersion;
    j.log(metadata);
    j.summary = metadata + "\n" + j.summary;
    Fileset.write(
        new File(j.dir, "preflight.txt"),
        Preflight.report(base, nativeDir, true, true, testedHash, plan, true)
            + "\n"
            + j.summary
            + (proposal == null ? "" : "\n" + proposal.preview()));
  }
}
