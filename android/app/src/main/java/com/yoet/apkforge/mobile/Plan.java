package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Stream;

/**
 * Declarative subset, fail closed. Copy only accepted statements and src/. No imported Gradle init
 * script, wrapper, buildSrc, catalog or project properties execute.
 */
final class Plan {
  static final String APP = "com.android.application",
      LIB = "com.android.library",
      KT = "org.jetbrains.kotlin.android";
  static final String REPOS =
      "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\n"
          + "dependencyResolutionManagement { repositories { google(); mavenCentral() } }\n";
  static final String MOD = ":[A-Za-z][A-Za-z0-9_-]{0,60}";
  static final String QMOD = "[\"']" + MOD + "[\"']";
  final List<String> modules = new ArrayList<>(),
      deps = new ArrayList<>(),
      links = new ArrayList<>();
  final Set<String> versions = new HashSet<>();
  final LocalLibraries local = new LocalLibraries(this);
  final File work;
  final Job job;
  String layout="Gradle", app, name = "Android", lang = "", extra = "";
  boolean androidX = false;

  private Plan(Job job, File work) {
    this.work = work;
    this.job = job;
  }

  static Plan inspect(Job job, File unpacked, File work) throws Exception {
    job.phase("识别工程与构建脚本");
    Plan p = new Plan(job, work);
    p.prepare(unpacked);
    job.detail =
        p.name
            + " · "
            + p.lang
            + " · "
            + p.modules.size()
            + " 个模块\n"
            + p.app
            + ":assembleDebug · API 34";
    job.log(
        job.detail
            + "\nGradle 8.7 · AGP 8.5.2"
            + (p.versions.contains(KT) ? " · Kotlin 1.9.24" : ""));
    for (String dep : p.deps) job.log("依赖声明 " + dep);
    return p;
  }

  static void require(boolean ok, String msg) throws IOException {
    if (!ok) throw new IOException(msg);
  }

  static File script(File base, String type) throws Exception {
    File a = new File(base, type + ".gradle"), b = new File(base, type + ".gradle.kts");
    require(a.isFile() ^ b.isFile(), "缺少或重复 " + base.getName() + "/" + type + ".gradle(.kts)");
    return a.isFile() ? a : b;
  }

  void prepare(File unpacked) throws Exception {
    List<File> roots = new ArrayList<>(), builds = new ArrayList<>(), manifests = new ArrayList<>();
    boolean web=false;
    try (Stream<Path> files = Files.walk(unpacked.toPath())) {
      for (Iterator<Path> it = files.iterator(); it.hasNext(); ) {
        job.check();
        File f = it.next().toFile();
        String s = f.getName();
        require(
            !s.equals("buildSrc") && !s.equals("build-logic"), "拒绝自定义构建逻辑 buildSrc / build-logic");
        require(!s.equals("pubspec.yaml"), "检测到 Flutter / Dart，本版仅运行原生 Android Gradle 工程");
        require(!s.equals("libs.versions.toml"), "暂不支持版本目录，请使用直接插件版本及依赖坐标");
        if(!f.isFile())continue;
        if(s.equals("settings.gradle")||s.equals("settings.gradle.kts"))roots.add(f.getParentFile());
        if(s.equals("build.gradle")||s.equals("build.gradle.kts"))builds.add(f.getParentFile());
        if(s.equals("AndroidManifest.xml"))manifests.add(f);
        if(s.equalsIgnoreCase("index.html"))web=true;
      }
    }
    require(roots.size()<=1,"检测到多个根工程，请一次导入一个项目");
    File base=roots.isEmpty()?Layouts.adapt(this,unpacked,builds,manifests,web):roots.get(0);
    File wrapper = new File(base, "gradle/wrapper/gradle-wrapper.properties");
    if (wrapper.exists()) {
      Properties props = new Properties();
      props.load(new StringReader(Fileset.read(wrapper)));
      require(
          props.getProperty("distributionUrl", "").matches(".*/gradle-8\\.7-(bin|all)\\.zip"),
          "仅支持 Gradle 8.7，未更改项目指定版本");
    } else job.log("项目未指定 Wrapper，使用内置配置 8.7");
    File properties = new File(base, "gradle.properties");
    if (properties.exists()) {
      for (String s : Fileset.read(properties).split("\n")) {
        s = s.trim();
        if (s.isEmpty() || s.startsWith("#")) continue;
        if (s.startsWith("org.gradle.jvmargs=")
            || s.startsWith("org.gradle.workers.max=")
            || s.startsWith("org.gradle.daemon=")
            || s.startsWith("kotlin.compiler.execution.strategy=")) {
          job.log("运行参数由移动端管理，跳过 " + s.split("=")[0]);
          continue;
        }
        require(
            s.matches(
                "(android\\.(useAndroidX|nonTransitiveRClass|nonFinalResIds|enableJetifier)|kotlin\\.code\\.style)=(true|false|official|obsolete)"),
            "gradle.properties 含未支持的设置，不加载");
        extra += s + "\n";
      }
    }
    local.root = base;
    accept(script(base,"settings"),work,"settings");
    if (new File(base,"build.gradle").exists() || new File(base,"build.gradle.kts").exists())
      accept(script(base,"build"),work,"root");
    require(!modules.isEmpty() && modules.size() <= 24, "需要 1 到 24 个顶层模块");
    boolean java = false, kotlin = false;
    Set<String> declared = new HashSet<>(modules);
    List<String> pending = new ArrayList<>();
    for (int index=0; index<modules.size(); index++) {
      String m = modules.get(index);
      if (local.generated.contains(m)) { java=true; continue; }
      String rel = m.substring(1);
      File src = new File(base, rel), dst = new File(work, rel);
      if (!new File(src,"build.gradle").exists() && !new File(src,"build.gradle.kts").exists()) {
        pending.add(m);
        continue;
      }
      int firstLink=links.size();
      Set<String> plugins = accept(script(src, "build"), dst, m);
      require(declared.contains(m) || plugins.contains(LIB), "仅可自动接入库模块 · " + m);
      for (int i=firstLink;i<links.size();i++) {
        String link=links.get(i);
        require(!link.matches(":forgeAuto[0-9]+"), "自动模块命名冲突 · " + link);
        if (!modules.contains(link)) {
          require(new File(base,link.substring(1)).isDirectory(), "缺少库目录 · " + link);
          local.include(link);
        }
      }
      require(
          plugins.contains(APP) ^ plugins.contains(LIB),
          "模块须应用 Android application 或 library 插件 · " + m);
      require(
          versions.containsAll(plugins), "找不到受支持的插件版本 · " + m + "，需要 AGP 8.5.2 / Kotlin 1.9.24");
      if (plugins.contains(APP)) {
        require(app == null, "发现多个应用模块，暂不自动选择");
        app = m;
      }
      File input = new File(src, "src");
      require(
          new File(input, "main/AndroidManifest.xml").isFile(),
          "缺少 " + m + " 的 src/main/AndroidManifest.xml");
      try (Stream<Path> stream = Files.walk(input.toPath())) {
        for (Iterator<Path> it = stream.iterator(); it.hasNext(); ) {
          job.check();
          Path f = it.next();
          if (Files.isDirectory(f)) continue;
          String path = input.toPath().relativize(f).toString();
          if (path.endsWith(".java")) java = true;
          if (path.endsWith(".kt")) {
            kotlin = true;
            require(plugins.contains(KT), "发现 .kt 但模块未声明 Kotlin Android 插件");
          }
          require(
              !path.endsWith(".aidl")
                  && !path.endsWith(".rs")
                  && !path.endsWith(".so")
                  && !path.endsWith(".jks")
                  && !path.endsWith(".keystore"),
              "不支持 AIDL、原生库、RenderScript 或项目密钥");
          File to = new File(dst, "src/" + path);
          Fileset.mkdir(to.getParentFile());
          Files.copy(f, to.toPath());
        }
      }
    }
    for (String id : pending) {
      require(links.contains(id), "缺少模块构建脚本 · " + id);
      local.javaOnly(id,new File(base,id.substring(1)),new File(work,id.substring(1)));
      java=true;
    }
    require(app != null, "只有库模块，无法生成 APK");
    require(modules.containsAll(links), "模块依赖指向未包含的工程");
    lang = kotlin ? (java ? "Java + Kotlin" : "Kotlin") : (java ? "Java" : "资源工程");
    job.log("工作副本仅使用通过检查的 Gradle 声明、模块 src 和显式本地库，忽略原有产物、local.properties 和 Wrapper 二进制");
  }

  static Matcher match(String regex, String s) {
    return Pattern.compile(regex).matcher(s);
  }

  Set<String> accept(File source, File dest, String role) throws Exception {
    String body = Fileset.read(source);
    boolean settings = role.equals("settings"),
        root = role.equals("root"),
        module = !root && !settings;
    Set<String> plugins = new HashSet<>();
    boolean sdk = false;
    Deque<String> scope = new ArrayDeque<>();
    scope.push("top");
    StringBuilder safe = new StringBuilder();
    // Narrow character set rules out interpolation, escapes and multi-line tokens.
    int line = 0;
    for (String raw : body.split("\n")) {
      line++;
      String row = raw.split("//", 2)[0].trim();
      require(
          row.length() < 4096 && !row.contains("\\") && !row.contains("$") && !row.contains("/*"),
          "不允许转义、插值或块注释 · " + role + " 第 " + line + " 行");
      for (String item :
          row.replace("{", "{\n").replace("}", "\n}\n").replace(';', '\n').split("\n")) {
        String s = item.trim();
        if (s.isEmpty()) continue;
        String at = scope.peek();
        boolean ok = false;
        if (s.equals("}")) {
          require(scope.size() > 1, "Gradle 大括号不匹配");
          scope.pop();
          ok = true;
        } else if (s.endsWith("{")) {
          String next = s.substring(0, s.length() - 1).trim();
          if (settings)
            ok =
                at.equals("top") && next.matches("pluginManagement|dependencyResolutionManagement")
                    || at.matches("pluginManagement|dependencyResolutionManagement")
                        && next.equals("repositories");
          else
            ok =
                at.equals("top")
                        && (next.equals("plugins")
                            || module && next.matches("android|dependencies"))
                    || at.equals("android")
                        && next.matches(
                            "defaultConfig|kotlinOptions|compileOptions|buildFeatures|buildTypes")
                    || at.equals("buildTypes") && next.matches("release|debug");
          if (ok) scope.push(next);
        } else if (settings) {
          if (at.equals("repositories"))
            ok = s.matches("(google|mavenCentral|gradlePluginPortal)\\(\\)");
          if (at.equals("dependencyResolutionManagement"))
            ok =
                s.matches(
                    "repositoriesMode\\.set\\(RepositoriesMode\\.(FAIL_ON_PROJECT_REPOS|PREFER_SETTINGS)\\)");
          if (at.equals("top")) {
            Matcher title =
                match("rootProject\\.name\\s*=\\s*[\"']([\\p{L}0-9_. -]{1,80})[\"']", s);
            if (title.matches()) {
              name = title.group(1);
              ok = true;
            }
            if (s.matches("include\\s*\\(?\\s*" + QMOD + "(\\s*,\\s*" + QMOD + ")*\\s*\\)?")) {
              Matcher m = match(MOD, s);
              while (m.find()) {
                require(!modules.contains(m.group()), "重复模块");
                modules.add(m.group());
              }
              ok = true;
            }
          }
        } else if (at.equals("plugins")) {
          Matcher p =
              match(
                  "id\\s*\\(?\\s*[\"'](com\\.android\\.(?:application|library)|org\\.jetbrains\\.kotlin\\.android)[\"']\\s*\\)?(?:\\s+version\\s+[\"']([0-9.]+)[\"'])?(\\s+apply\\s+false)?",
                  s);
          if (p.matches()) {
            String id = p.group(1), ver = p.group(2);
            if (ver != null) {
              require(
                  ver.equals(id.equals(KT) ? "1.9.24" : "8.5.2"), "插件版本不支持 · " + id + " " + ver);
              versions.add(id);
            }
            ok = root ? p.group(3) != null : p.group(3) == null;
            plugins.add(id);
          }
        } else if (at.equals("dependencies")) {
          String resolved = local.resolve(s,role,source.getParentFile(),dest);
          if (resolved!=null) {
            safe.append(resolved).append('\n');
            continue;
          }
          Matcher d =
              match(
                  "(implementation|api|compileOnly|runtimeOnly|testImplementation|androidTestImplementation)\\s*\\(?\\s*(project\\(\\s*"
                      + QMOD
                      + "\\s*\\)|[\"'][a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+[\"'])\\s*\\)?",
                  s);
          if (d.matches()) {
            String value = d.group(2);
            require(!value.contains("..") && !value.contains("SNAPSHOT"), "依赖需使用固定版本");
            if (value.startsWith("project")) {
              Matcher m = match(MOD, value);
              if (m.find()) links.add(m.group());
            }
            deps.add(value);
            ok = true;
          }
        } else if (at.equals("android")) {
          ok =
              s.matches("namespace\\s*=?\\s*[\"'][A-Za-z][\\w.]*[\"']")
                  || s.matches("buildToolsVersion\\s*=?\\s*[\"']34\\.0\\.0[\"']");
          if (s.startsWith("compileSdk")) {
            require(s.matches("compileSdk(Version)?\\s*=?\\s*34"), "当前平台仅支持 compileSdk 34");
            sdk = true;
            ok = true;
          }
        } else if (at.equals("defaultConfig")) {
          ok =
              s.matches("(minSdk(Version)?|targetSdk(Version)?|versionCode)\\s*=?\\s*[0-9]{1,9}")
                  || s.matches(
                      "(applicationId|versionName|testInstrumentationRunner)\\s*=?\\s*[\"'][A-Za-z0-9_."
                          + " -]+[\"']");
        } else if (at.equals("compileOptions")) {
          ok =
              s.matches(
                  "(sourceCompatibility|targetCompatibility)\\s*=?\\s*JavaVersion\\.VERSION_(1_8|11|17)");
        } else if (at.equals("kotlinOptions"))
          ok = s.matches("jvmTarget\\s*=?\\s*[\"'](1\\.8|11|17)[\"']");
        else if (at.equals("buildFeatures"))
          ok = s.matches("(viewBinding|buildConfig)\\s*=?\\s*(true|false)");
        else if (at.matches("debug|release"))
          ok =
              s.matches(
                  "(minifyEnabled|isMinifyEnabled|shrinkResources|isShrinkResources)\\s*=?\\s*false");
        require(
            ok, "拒绝未知 Gradle 语句 · " + role + " / " + source.getName() + " 第 " + line + " 行，未执行脚本");
        safe.append(s).append('\n');
      }
    }
    require(scope.size() == 1, "Gradle 块未闭合");
    require(!module || sdk, "模块需要明确声明 compileSdk 34");
    Fileset.write(new File(dest, source.getName()), safe.toString());
    return plugins;
  }
}
