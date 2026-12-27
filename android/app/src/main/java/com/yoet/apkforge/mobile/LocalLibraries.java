package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Stream;
import java.util.zip.*;

/** Local dependencies must be explicitly named. Never search by class or fetch a guessed artifact. */
final class LocalLibraries {
  private static final Pattern FILE = Pattern.compile(
      "(implementation|api|compileOnly|runtimeOnly)\\s*(\\()?\\s*files\\(\\s*([\"'])(libs/[A-Za-z0-9_][A-Za-z0-9_+.-]{0,100}\\.(jar|aar))\\3\\s*\\)\\s*(\\))?");
  private static final String JAVA_BUILD =
      "plugins { id 'java-library' }\n"
      + "java { sourceCompatibility = JavaVersion.VERSION_1_8\n"
      + "targetCompatibility = JavaVersion.VERSION_1_8 }\n"
      + "tasks.withType(JavaCompile).configureEach { options.compilerArgs.add('-proc:none') }\n";
  final List<String> actions = new ArrayList<>();
  final Map<String,File> original = new HashMap<>();
  final Set<String> generated = new HashSet<>();
  private final Map<String,String> replacements = new HashMap<>();
  private final Plan plan;
  private long remaining = 128 * Fileset.M;
  private int entries = 20000;
  File root;

  LocalLibraries(Plan plan) { this.plan = plan; }

  private void action(String detail) {
    actions.add(detail);
    plan.job.log("工作副本 · " + detail);
  }

  void include(String id) throws Exception {
    Plan.require(plan.modules.size() < 24 && id.matches(Plan.MOD), "需要 1 到 24 个顶层模块");
    File settings = Plan.script(plan.work, "settings");
    String line = "include(\"" + id + "\")";
    Files.write(settings.toPath(), Arrays.asList(line), StandardOpenOption.APPEND);
    plan.modules.add(id);
    action(line);
  }

  // A missing script may only be synthesized for an unambiguous, self-contained source tree.
  void javaOnly(String id, File source, File dest) throws Exception {
    Plan.require(source.isDirectory(), "缺少库目录 · " + id);
    int count = 0;
    try (Stream<Path> walk = Files.walk(source.toPath())) {
      for (Iterator<Path> it = walk.iterator(); it.hasNext();) {
        plan.job.check();
        Path path = it.next();
        if (Files.isDirectory(path)) continue;
        String rel = source.toPath().relativize(path).toString().replace(File.separatorChar,'/');
        Plan.require(rel.startsWith("src/main/java/") && rel.endsWith(".java")
            && !path.getFileName().toString().equals("module-info.java"),
            "仅允许独立 Java 源码库 · " + id + " · src/main/java/**/*.java");
        File to = new File(dest,rel);
        Fileset.mkdir(to.getParentFile());
        Files.copy(path,to.toPath());
        count++;
      }
    }
    Plan.require(count > 0, "缺少 Java 源文件 · " + id + "/src/main/java");
    Fileset.write(new File(dest,"build.gradle"), JAVA_BUILD);
    action(id + " → java-library · Java 8 · " + count + " × .java");
  }

  String resolve(String statement, String role, File module, File dest) throws Exception {
    Matcher match = FILE.matcher(statement);
    if (!match.matches() || (match.group(2)==null)!=(match.group(6)==null)) return null;
    String path = match.group(4), key = role + "/" + path;
    boolean aar = match.group(5).equals("aar");
    Plan.require(!path.contains(".."), "本地库路径无效");
    String replacement = replacements.get(key);
    if (replacement == null) {
      Plan.require(replacements.size()<64, "本地库数量超过限制");
      File input = new File(original.getOrDefault(role,module), path);
      if (input.isFile()) {
        scan(input,aar,key);
        File copy = new File(dest,path);
        Fileset.mkdir(copy.getParentFile());
        Files.copy(input.toPath(),copy.toPath());
        action(key + " · SHA-256 " + Fileset.hash(copy));
        replacement = "files(\"" + path + "\")";
      } else {
        File tree = new File(input.getParentFile(),input.getName().replaceFirst("\\.jar$",""));
        Plan.require(!aar && !input.exists() && tree.isDirectory(),
            "缺少本地库 · " + key + (aar ? "" : " · " + key.substring(0,key.length()-4) + "/src/main/java/"));
        String id = ":forgeAuto" + (generated.size()+1);
        Plan.require(!plan.modules.contains(id) && !new File(root,id.substring(1)).exists(),
            "自动模块命名冲突 · " + id);
        include(id);
        generated.add(id);
        javaOnly(id,tree,new File(plan.work,id.substring(1)));
        replacement = "project(\"" + id + "\")";
        action(key + " → " + replacement);
      }
      replacements.put(key,replacement);
    }
    plan.deps.add(key);
    return match.group(1) + "(" + replacement + ")";
  }

  // Reject nested archives except for one checked classes.jar inside a basic AAR.
  // The entry and decompression budgets are shared by the whole project.
  private void scan(File archive, boolean aar, String key) throws Exception {
    String error = "本地库无效或超限 · " + key;
    Plan.require(archive.length()<=32*Fileset.M,error);
    Set<String> names = new HashSet<>();
    Set<String> checked = new HashSet<>();
    boolean found = false, manifest = false;
    File nested = null;
    byte[] buffer = new byte[32768];
    try (ZipFile zip = new ZipFile(archive)) {
      Enumeration<? extends ZipEntry> all = zip.entries();
      while (all.hasMoreElements()) {
        plan.job.check();
        ZipEntry entry = all.nextElement();
        String name = entry.getName(), lower = name.toLowerCase(Locale.ROOT);
        Plan.require(--entries>=0 && name.length()<=500 && name.matches("[a-zA-Z0-9_.$+@/-]+")
            && !name.startsWith("/") && !name.contains("//") && !name.contains("..")
            && !name.startsWith("./") && !name.contains("/./") && names.add(lower),error);
        boolean classes = aar && name.equals("classes.jar");
        long max = (classes ? 24 : 8)*Fileset.M;
        Plan.require(entry.getSize()>=0 && entry.getSize()<=max && entry.getSize()<=remaining,error);
        checked.add(name);
        if (entry.isDirectory()) {
          Plan.require(entry.getSize()==0,error);
          continue;
        }
        boolean xml = aar && name.equals("AndroidManifest.xml");
        if (aar) {
          Plan.require(classes || xml || name.equals("R.txt") || name.equals("public.txt")
              || name.equals("META-INF/com/android/build/gradle/aar-metadata.properties"),error);
        } else {
          Plan.require(!lower.contains("meta-inf/services/") && !lower.contains("meta-inf/gradle/")
              && !lower.matches(".*\\.(jar|aar|zip|dex|apk|so|dll|exe|jks|keystore|p12|key|pem)"),error);
          if (name.endsWith(".class") && entry.getSize()>0) found = true;
        }
        ByteArrayOutputStream text = xml ? new ByteArrayOutputStream() : null;
        if (classes) nested = File.createTempFile("forge-", ".jar",plan.work.getParentFile());
        CRC32 crc = new CRC32();
        long size = 0;
        try (InputStream in = zip.getInputStream(entry);
             OutputStream out = classes ? new BufferedOutputStream(new FileOutputStream(nested)) : text) {
          for (int n; (n=in.read(buffer))!=-1;) {
            plan.job.check();
            size += n;
            remaining -= n;
            Plan.require(size<=entry.getSize() && remaining>=0 && (!xml || size<=65536),error);
            crc.update(buffer,0,n);
            if (out!=null) out.write(buffer,0,n);
          }
        }
        Plan.require(size==entry.getSize() && crc.getValue()==entry.getCrc(),error);
        if (xml) {
          String value = text.toString("UTF-8");
          Plan.require(!value.contains("<!") && !value.contains("\0") && value.contains("<manifest"),error);
          manifest = true;
        }
        if (classes) {
          scan(nested,false,key+"/classes.jar");
          found = true;
        }
      }
      Plan.require(found && (!aar || manifest),error);
      // Some consumers iterate local headers instead of the ZIP directory.
      // Require the same bounded entries with matching sizes and CRCs in both views.
      try (ZipInputStream stream = new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))) {
        for (ZipEntry e; (e=stream.getNextEntry())!=null;) {
          plan.job.check();
          Plan.require(checked.remove(e.getName()),error);
          ZipEntry reference=zip.getEntry(e.getName());
          long size=0;
          for(int n;(n=stream.read(buffer))!=-1;) {
            plan.job.check();
            size+=n;
            Plan.require(size<=reference.getSize(),error);
          }
          Plan.require(size==reference.getSize() && e.getCrc()==reference.getCrc(),error);
        }
        Plan.require(checked.isEmpty(),error);
      }
    } catch (ZipException | IllegalArgumentException e) {
      throw new IOException(error,e);
    } finally {
      if (nested!=null) Files.deleteIfExists(nested.toPath());
    }
  }
}
