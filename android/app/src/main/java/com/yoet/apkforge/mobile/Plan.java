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
      KT = "org.jetbrains.kotlin.android",
      COMPOSE = "org.jetbrains.kotlin.plugin.compose";
  static final String REPOS =
      "pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }\n"
          + "dependencyResolutionManagement { repositories { google(); mavenCentral() } }\n";
  static final String MOD = ":[A-Za-z][A-Za-z0-9_-]{0,60}(?::[A-Za-z][A-Za-z0-9_-]{0,60}){0,7}";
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

  final Set<Integer> platforms=new TreeSet<>();
  final Set<String> buildTools = new TreeSet<>(), blockers = new LinkedHashSet<>();
  String gradle="8.7", agp="", kotlinPlugin="", requestedJava="", wrapperHash="";
  String ndkVersion="", cmakeVersion="";
  int jdkVersion=17, exactJdk;
  VersionCatalog aliases = new VersionCatalog();
  boolean composePlugin;
  void pluginVersion(String id, String version) throws IOException {
    if (id.equals(APP) || id.equals(LIB)) {
      require(original || agp.isEmpty() || agp.equals(version),"AGP 版本冲突 / Conflicting AGP versions");
      if (agp.isEmpty()) agp=version;
    } else if (id.equals(KT) || id.equals(COMPOSE)) {
      require(original || kotlinPlugin.isEmpty() || kotlinPlugin.equals(version),"Kotlin / Compose 版本冲突");
      if (kotlinPlugin.isEmpty()) kotlinPlugin=version;
      composePlugin |= id.equals(COMPOSE);
    }
  }
  boolean nativeBuild,compose,catalog,buildLogic,wrapper;
  String physicalApp;
  String appDir(){if(physicalApp!=null)return physicalApp;return app.equals(":")?"":app.substring(1).replace(':','/')+"/";}
  String task(){
    String v=job.release()?"Release":"Debug";
    String flavor=job.flavor.isEmpty()?"":Character.toUpperCase(job.flavor.charAt(0))+job.flavor.substring(1);
    return (app.equals(":")?"":app)+":"+(job.bundle()?"bundle":"assemble")+flavor+v;
  }
  String defaultTools(){ return Toolchain.defaultTools(agp); }
  String versionsText(){
    return "Gradle "+(gradle.isEmpty()?"AGP metadata":gradle)+(wrapper?" (wrapper)":" (auto)")+" · JDK "+jdkVersion
      +(requestedJava.isEmpty()?"":" · Java target "+requestedJava)
      +(agp.isEmpty()?"":" · AGP "+agp)+(kotlinPlugin.isEmpty()?"":" · Kotlin "+kotlinPlugin)
      +" · SDK "+platforms+" · Build Tools "+buildTools
      +(compose?" · Compose":"")+(catalog?" · TOML":"")+(buildLogic?" · buildSrc/build-logic":"")
      +(nativeBuild?" · NDK "+ndkVersion+" / CMake "+cmakeVersion:"");
  }
  static String findVersion(String pattern,String text){
    Matcher m=match(pattern,text);return m.find()?m.group(1):"";
  }

  // Preflight never runs project code. Only the explicit build action authorizes original scripts.
  static Plan auto(Job job,File src,File work,boolean forceOriginal,boolean repaired) throws Exception {
    require(job.flavor.matches("[A-Za-z][A-Za-z0-9_]{0,63}|"),"无效渠道 / Invalid product flavor");
    Plan plan;
    try{
      plan=forceOriginal?original(job,src,work):inspect(job,src,work);
    }catch(IOException unsupported){
      job.check();
      if(forceOriginal||repaired)throw unsupported;
      String reason=String.valueOf(unsupported.getMessage());
      if(reason.contains("本地库无效")||reason.contains("本地库路径无效")||reason.contains("本地库数量")
          ||reason.contains("空间不足")||reason.contains("缺少本地库"))throw unsupported;
      Fileset.erase(work);
      try {plan=original(job,src,work);}
      catch(IOException ambiguous){throw new IOException(unsupported.getMessage()+" / "+ambiguous.getMessage(),ambiguous);}
      job.log("已选择原始脚本 / Original scripts selected · "+unsupported.getMessage());
    }
    if (plan.original) Toolchain.scan(plan,plan.work);
    job.detail=plan.task()+" · "+plan.versionsText();
    return plan;
  }

  boolean original;

  // The caller binds this mode to the reviewed ZIP digest. Preflight never evaluates scripts.
  static Plan original(Job job, File unpacked, File work) throws Exception {
    job.phase("原始脚本 · 仅检查目录 / Original scripts · layout only");
    List<Path> roots=new ArrayList<>();
    Path input=unpacked.toPath();
    int depth=Integer.MAX_VALUE;
    try(Stream<Path> stream=Files.walk(input)){
      for(Iterator<Path> it=stream.iterator();it.hasNext();){
        job.check();
        Path f=it.next();
        if(!Files.isRegularFile(f) || !f.getFileName().toString().matches("settings[.]gradle([.]kts)?"))continue;
        int d=f.getNameCount();
        if(d<depth){depth=d;roots.clear();}
        if(d==depth)roots.add(f.getParent());
      }
    }
    require(roots.size()==1,"原始模式需要唯一顶层 settings.gradle(.kts) / Select one Gradle root");
    Path root=roots.get(0);
    Plan p=new Plan(job,work);
    p.original=true;
    p.layout="Original Gradle · review before execution / 原始脚本需审核";
    p.name=root.getFileName().toString();
    p.lang="Gradle";
    List<String> apps=new ArrayList<>();
    // Gradle project IDs may differ from their physical directories. Resolve only literal, in-tree mappings.
    String settings=Fileset.read(script(root.toFile(),"settings"));
    try { p.aliases = VersionCatalog.read(root.toFile()); }
    catch (IOException ex) { p.local.actions.add("TOML · "+ex.getMessage()); }
    Map<String,String> mapping=new HashMap<>();
    Matcher remap=match("(?m)^\\s*project\\s*\\(\\s*[\"'](:[a-zA-Z0-9_:-]+)[\"']\\s*\\)\\s*[.]projectDir\\s*=\\s*(?:file\\s*\\(|(?:new\\s+)?File\\s*\\(\\s*(?:rootDir|settingsDir)\\s*,)\\s*[\"'](?:[.]/)?([A-Za-z0-9_./-]+)[\"']\\s*\\)",settings);
    while(remap.find()){
      String folder=remap.group(2);
      require(folder.matches("[A-Za-z0-9_-][A-Za-z0-9_.-]*(/[A-Za-z0-9_-][A-Za-z0-9_.-]*)*"),"Invalid projectDir");
      require(mapping.put(folder,remap.group(1))==null,"Duplicate projectDir");
    }
    Map<String,String> locations=new HashMap<>();
    try(Stream<Path> stream=Files.walk(root)){
      for(Iterator<Path> it=stream.iterator();it.hasNext();){
        job.check();
        Path file=it.next();
        if(!Files.isRegularFile(file)) continue;
        Path relative=root.relativize(file);
        String path=relative.toString().replace(File.separatorChar,'/');
        if(path.matches("(.*/)?([.]gradle|[.]git|[.]idea|[.]cxx)/.*") || path.matches("(?:[^/]+/)*build/.*") && !path.contains("/src/")
            || path.matches("(.*/)?(local[.]properties|gradlew([.]bat)?|gradle/wrapper/gradle-wrapper[.]jar)")
            || path.toLowerCase(Locale.ROOT).matches(".*[.](jks|keystore|p12|pfx|apk|aab)"))continue;
        if(path.equals("gradle.properties")){
          Properties props=new Properties();
          try(InputStream in=Files.newInputStream(file)){props.load(in);}
          for(String k:new ArrayList<>(props.stringPropertyNames())){
            if(k.startsWith("org.gradle.")||k.startsWith("systemProp.")||k.equals("android.aapt2FromMavenOverride")
                ||k.equals("android.builder.sdkDownload")||k.equals("kotlin.compiler.execution.strategy"))props.remove(k);
          }
          ByteArrayOutputStream writer=new ByteArrayOutputStream();
          props.store(writer,null);
          p.extra=writer.toString("ISO-8859-1");
          continue;
        }
        if(path.matches("(?:[A-Za-z][A-Za-z0-9_-]{0,60}/){0,12}build[.]gradle([.]kts)?")
            && !path.matches("(buildSrc|build-logic)/.*") && (relative.getNameCount()>1||new File(root.toFile(),"src/main").isDirectory())){
          String id=":"+path.substring(0,Math.max(0,path.lastIndexOf('/'))).replace('/',':');
          String dir=relative.getParent()==null?"":relative.getParent().toString().replace(File.separatorChar,'/');
          id=mapping.getOrDefault(dir,id);
          require(locations.put(id,dir.isEmpty()?"":dir+"/")==null,"Duplicate Gradle module "+id);
          p.modules.add(id);
          if (Files.size(file)<=128*1024) {
            String body=Fileset.read(file.toFile());
            boolean applies=body.contains(APP);
            Matcher alias=match("alias\\s*\\(\\s*libs\\.plugins\\.([\\w.]+)\\s*\\)",body);
            while (alias.find())
              applies |= p.aliases.plugins.getOrDefault(alias.group(1),"").startsWith(APP+":");
            if (applies) apps.add(id);
          }
        }
        File dest=work.toPath().resolve(relative).toFile();
        Fileset.mkdir(dest.getParentFile());
        Files.copy(file,dest.toPath());
      }
    }
    if(apps.size()==1)p.app=apps.get(0);
    else if(apps.isEmpty() && p.modules.contains(":app"))p.app=":app";
    else if(p.modules.size()==1 && apps.isEmpty())p.app=p.modules.get(0);
    require(p.app!=null,"未识别唯一应用模块 / Ambiguous app module");
    p.physicalApp=locations.get(p.app);
    job.log("原始 Gradle · 未执行脚本，未检查依赖 / No script evaluation or dependency checks · "+p.app);
    return p;
  }

  static Plan inspect(Job job, File unpacked, File work) throws Exception {
    job.phase("识别工程与构建脚本");
    Plan p = new Plan(job, work);
    p.prepare(unpacked);
    Toolchain.scan(p,p.local.root);
    job.detail =
        p.name
            + " · "
            + p.lang
            + " · "
            + p.modules.size()
            + " 个模块\n"
            + p.app
            + " · "+job.target;
    job.log(job.detail);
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
          props.getProperty("distributionUrl", "").matches(".*/gradle-[0-9.]+-(bin|all)\\.zip"),
          "无法识别 Gradle Wrapper 版本");
    } else job.log("未指定 Wrapper，按 AGP 选择 / Select Gradle by AGP");
    File properties = new File(base, "gradle.properties");
    if (properties.exists()) {
      for (String s : Fileset.read(properties).split("\n")) {
        s = s.trim();
        if (s.isEmpty() || s.startsWith("#")) continue;
        if (s.startsWith("org.gradle.jvmargs=")
            || s.startsWith("org.gradle.workers.max=")
            || s.startsWith("org.gradle.daemon=")
            || s.matches("org[.]gradle[.](parallel|caching|configuration-cache|configureondemand|warning[.]mode)=.*")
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
    aliases = VersionCatalog.read(base);
    accept(script(base,"settings"),work,"settings");
    if (new File(base,"build.gradle").exists() || new File(base,"build.gradle.kts").exists())
      accept(script(base,"build"),work,"root");
    require(!modules.isEmpty() && modules.size() <= 24, "需要 1 到 24 个模块");
    boolean java = false, kotlin = false;
    Set<String> declared = new HashSet<>(modules);
    List<String> pending = new ArrayList<>();
    for (int index=0; index<modules.size(); index++) {
      String m = modules.get(index);
      if (local.generated.contains(m)) { java=true; continue; }
      String rel = m.substring(1).replace(':','/');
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
          require(new File(base,link.substring(1).replace(':','/')).isDirectory(), "缺少库目录 · " + link);
          local.include(link);
        }
      }
      require(
          plugins.contains(APP) ^ plugins.contains(LIB),
          "模块须应用 Android application 或 library 插件 · " + m);
      require(
          versions.containsAll(plugins), "缺少明确的插件版本 / Missing plugin version · " + m + "");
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
          String path = input.toPath().relativize(f).toString().replace(File.separatorChar, '/');
          if (path.endsWith(".java")) java = true;
          if (path.endsWith(".kt")) {
            kotlin = true;
            require(plugins.contains(KT) || (Toolchain.stable(agp) && Toolchain.compare(agp,"9.0")>=0), "发现 .kt 但模块未声明 Kotlin Android 插件");
          }
          require(
              !path.endsWith(".aidl")
                  && !path.endsWith(".rs")
                  && (!path.endsWith(".so") || nativePath(path))
                  && !path.endsWith(".jks")
                  && !path.endsWith(".keystore"),
              "仅在 src/<variant>/jniLibs/<ABI>/ 接收预编译 .so；不支持 AIDL、RenderScript 或密钥 · "+path);
          File to = new File(dst, "src/" + path);
          Fileset.mkdir(to.getParentFile());
          Files.copy(f, to.toPath());
        }
      }
    }
    for (String id : pending) {
      require(links.contains(id), "缺少模块构建脚本 · " + id);
      local.javaOnly(id,new File(base,id.substring(1).replace(':','/')),new File(work,id.substring(1).replace(':','/')));
      java=true;
    }
    require(app != null, "只有库模块，无法生成 APK");
    require(modules.containsAll(links), "模块依赖指向未包含的工程");
    lang = kotlin ? (java ? "Java + Kotlin" : "Kotlin") : (java ? "Java" : "资源工程");
    job.log("工作副本仅使用通过检查的 Gradle 声明、模块 src 和显式本地库，忽略原有产物、local.properties 和 Wrapper 二进制");
  }

  private static final String ABI = "(?:arm64-v8a|armeabi-v7a|x86|x86_64|riscv64)";
  static boolean nativePath(String path) {
    return path.replace(File.separatorChar,'/').matches(
        "[A-Za-z][A-Za-z0-9_]*/jniLibs/"+ABI+"/lib[A-Za-z0-9_.+-]+\\.so");
  }

  // Match quoted literals only. Do not interpret list entries as expressions.
  static boolean literals(String s,String key,String pattern) {
    String value = "(?:\"" + pattern + "\"|'" + pattern + "')";
    String values = value + "(?:\\s*,\\s*" + value + "){0,31}";
    return s.matches("(?:"+key+")\\s*(?:"
        +"\\s+"+values+"|\\(\\s*"+values+"\\s*\\)|"
        +"(?:\\+=|=)\\s*(?:\\[\\s*"+values+"\\s*\\]|(?:listOf|setOf|mutableSetOf)\\(\\s*"
        +values+"\\s*\\)|"+value+")|\\.(?:add|addAll)\\(\\s*(?:"+value
        +"|(?:listOf|setOf)\\(\\s*"+values+"\\s*\\))\\s*\\))");
  }

  static Matcher match(String regex, String s) {
    return Pattern.compile(regex).matcher(s);
  }

  // Strip comments only outside strings. Keep line breaks for the original error location.
  static String withoutComments(String body) throws IOException {
    StringBuilder out = new StringBuilder();
    boolean block=false, line=false;
    char quote=0;
    for(int i=0;i<body.length();i++){
      char c=body.charAt(i), next=i+1<body.length()?body.charAt(i+1):0;
      if(c=='\n'){
        require(quote==0,"Gradle 字符串未闭合");
        line=false;out.append(c);continue;
      }
      if(line) continue;
      if(block){
        if(c=='*' && next=='/'){block=false;i++;}
        continue;
      }
      if(quote!=0){
        if(c==quote)quote=0;
      }else if(c=='\'' || c=='"')quote=c;
      else if(c=='/' && next=='/'){line=true;i++;continue;}
      else if(c=='/' && next=='*'){block=true;i++;out.append(' ');continue;}
      out.append(c);
    }
    require(!block && quote==0,"Gradle 注释或字符串未闭合");
    return out.toString();
  }

  Set<String> accept(File source, File dest, String role) throws Exception {
    String body = withoutComments(Fileset.read(source));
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
      String row = raw.replaceFirst("^\uFEFF", "").trim();
      require(
          row.length() < 4096 && !row.contains("\\") && !row.contains("$"),
          "不允许转义或插值 · " + role + " 第 " + line + " 行");
      for (String item :
          row.replace("{", "{\n").replace("}", "\n}\n").replace(';', '\n').split("\n")) {
        String s = aliases.expand(item.trim());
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
                            "defaultConfig|kotlinOptions|compileOptions|composeOptions|buildFeatures|buildTypes|packaging|packagingOptions|androidResources|aaptOptions")
                    || at.equals("defaultConfig") && next.equals("ndk")
                    || at.matches("packaging|packagingOptions") && next.matches("jniLibs|resources")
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
                  "id\\s*\\(?\\s*[\"'](com\\.android\\.(?:application|library)|org\\.jetbrains\\.kotlin\\.(?:android|plugin\\.compose))[\"']\\s*\\)?(?:\\s+version\\s+[\"']([0-9.]+)[\"'])?(\\s+apply\\s+false)?",
                  s);
          if (p.matches()) {
            String id = p.group(1), ver = p.group(2);
            if (ver != null) {
              require(Toolchain.stable(ver), "插件需固定版本 / Expected stable plugin version · " + id);
              pluginVersion(id,ver);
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
          if (s.matches("(implementation|api|compileOnly|runtimeOnly)\\s*\\(\\s*platform\\(\\s*[\"'][a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+[\"']\\s*\\)\\s*\\)")) {
            deps.add(s);
            safe.append(s).append('\n');
            continue;
          }
          Matcher d =
              match(
                  "(implementation|api|compileOnly|runtimeOnly|testImplementation|androidTestImplementation|debugImplementation|releaseImplementation|testRuntimeOnly)\\s*\\(?\\s*(project\\(\\s*"
                      + QMOD
                      + "\\s*\\)|[\"'][a-zA-Z0-9_.-]+:[a-zA-Z0-9_.-]+(?::[a-zA-Z0-9_.-]+)?[\"'])\\s*\\)?",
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
                  || s.matches("buildToolsVersion\\s*=?\\s*[\"'][1-9][0-9]{1,2}\\.[0-9]{1,3}\\.[0-9]{1,3}[\"']");
          if (s.startsWith("compileSdk")) {
            require(s.matches("compileSdk(Version)?\\s*=?\\s*[1-9][0-9]{1,2}"), "compileSdk 需为明确的 API 级别 / Expected numeric API");
            sdk = true;
            ok = true;
          }
        } else if (at.equals("defaultConfig")) {
          ok =
              s.matches("(minSdk(Version)?|targetSdk(Version)?|versionCode)\\s*=?\\s*[0-9]{1,9}")
                  || s.matches(
                      "(applicationId|versionName|testInstrumentationRunner)\\s*=?\\s*[\"'][A-Za-z0-9_."
                          + " -]+[\"']");
          ok |= s.matches("multiDexEnabled\\s*=?\\s*(true|false)")
              || literals(s,"resConfigs|resourceConfigurations","[a-zA-Z0-9_+-]{1,60}");
        } else if (at.equals("ndk")) {
          ok = literals(s,"abiFilters",ABI);
        } else if (at.matches("androidResources|aaptOptions")) {
          ok = literals(s,"noCompress","[A-Za-z0-9_.+-]{1,80}");
        } else if (at.matches("jniLibs|resources|packaging|packagingOptions")) {
          ok = at.equals("jniLibs") && s.matches("useLegacyPackaging\\s*=?\\s*(true|false)")
              || !s.contains("..") && literals(s,"keepDebugSymbols|pickFirsts?|excludes?|merges?|doNotStrip",
                  "[a-zA-Z0-9_.*?+/~-]{1,180}");
        } else if (at.equals("compileOptions")) {
          ok =
              s.matches(
                  "(sourceCompatibility|targetCompatibility)\\s*=?\\s*JavaVersion\\.VERSION_(1_8|11|17|21)");
        } else if (at.equals("kotlinOptions"))
          ok = s.matches("jvmTarget\\s*=?\\s*[\"'](1\\.8|11|17|21)[\"']");
        else if (at.equals("composeOptions"))
          ok = s.matches("kotlinCompilerExtensionVersion\\s*=?\\s*[\"'][0-9]+(?:[.][0-9]+){1,2}[\"']");
        else if (at.equals("buildFeatures"))
          ok = s.matches("(compose|viewBinding|buildConfig|dataBinding|resValues|aidl|shaders)\\s*=?\\s*(true|false)");
        else if (at.matches("debug|release"))
          ok =
              s.matches(
                  "(minifyEnabled|isMinifyEnabled|shrinkResources|isShrinkResources|debuggable|isDebuggable|jniDebuggable|isJniDebuggable)\\s*=?\\s*(true|false)");
        require(
            ok, "未知 Gradle 声明 · " + role + " / " + source.getName() + " 第 " + line + " 行 · "+at+" / "+s.split("[^a-zA-Z0-9_.]",2)[0]+" · 可对可信工程启用原始脚本模式");
        safe.append(s).append('\n');
      }
    }
    require(scope.size() == 1, "Gradle 块未闭合");
    require(!module || sdk, "模块需要明确声明 compileSdk");
    Fileset.write(new File(dest, source.getName()), safe.toString());
    return plugins;
  }
}
