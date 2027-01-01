package com.yoet.apkforge.mobile;

import java.io.File;

/** File presence is separate from a successful launch and a verified artifact. */
final class Preflight {
  static final String[] ENTRIES = {"jdkjava","jdkjavac","jdkjar","jdkjarsigner","jdkjavadoc",
      "jdkjavap","jdkjlink","jdkjmod","jdkkeytool","jdkjspawnhelper","aapt2","watch"};
  static String absent(File nativeDir) {
    StringBuilder missing = new StringBuilder();
    for (String entry : ENTRIES) {
      File f = new File(nativeDir, "lib"+entry+".so");
      if (!f.isFile() || !f.canExecute()) missing.append(f.getName()).append(' ');
    }
    return missing.toString().trim();
  }
  static String report(File base, File nativeDir, boolean planOk, boolean built, String sha) {
    return report(base,nativeDir,planOk,built,sha,null,built);
  }
  static String report(File base, File nativeDir, boolean planOk, boolean built,
                       String sha, Plan plan, boolean launched) {
    StringBuilder s = new StringBuilder("APK Forge 0.9.4\n");
    row(s,"Project structure","工程结构",planOk?"PASS":"BLOCKED");
    if (plan != null) {
      row(s,"Project","项目",plan.name+" · "+plan.lang);
      row(s,"Toolchain","工具链",plan.versionsText());
      if(plan.gradle.isEmpty())row(s,"Gradle version","Gradle 版本","AGP metadata · PENDING");
      row(s,"Compatibility","兼容性",plan.blockers.isEmpty()?"PASS":"BLOCKED");
      for(String issue:plan.blockers)row(s,"Check","请检查",issue);
      Job job=plan.job;
      if(job.pageBytes>0)row(s,"Device pages","设备页大小",job.pageBytes/1024+" KiB");
      if(!job.sourceAlignment.isEmpty())row(s,"Native libraries","原生库",job.sourceAlignment);
      if(!job.outputAlignment.isEmpty())row(s,"Output libraries","产物原生库",job.outputAlignment);
      row(s,"Memory budget","内存预算",job.heap+" MiB · "+job.workers+" workers"+(job.lowMemory?" · Low RAM":""));
      if(plan.nativeBuild)row(s,"Native toolchain","原生工具链","NDK "+plan.ndkVersion+" · CMake "+plan.cmakeVersion);
      row(s,"Scripts","脚本",plan.original?"ORIGINAL · trust required":"Managed");
      row(s,"Layout","工程布局",plan.layout);
      row(s,"Modules","模块",String.join(", ",plan.modules));
      for (String action : plan.local.actions) row(s,"Working copy","工作副本",action);
      row(s,"Task","任务",plan.task());
      row(s,"Declared dependencies","依赖声明",plan.deps.size()+(plan.original?" · static":""));
      for (String dep : plan.deps) row(s,"Dependency","依赖项",Job.clean(dep));
    }
    String absent=absent(nativeDir);
    row(s,"ARM64 launchers","ARM64 启动文件",absent.isEmpty()?"PRESENT":"MISSING "+absent);
    for (Setup.Part p: Setup.requested(plan))
      row(s,p.label,p.label,Setup.ready(base,p)?"PRESENT":p.bytes>0?"MISSING "+Fileset.mb(p.bytes):"MISSING · official index");
    long required=Setup.required(base,plan);
    row(s,"Free space","可用空间",(base.getUsableSpace()<required?"LOW ":"")+Fileset.mb(base.getUsableSpace()));
    int java=plan==null?17:plan.jdkVersion;
    row(s,"JDK "+java+" + AAPT2 launch","JDK "+java+" 与 AAPT2 启动",launched?"PASS":"PENDING");
    row(s,"Dependency resolution","依赖解析",built?"PASS":"PENDING");
    row(s,"Compilation and signature","编译及验签",built?(plan!=null&&plan.job.unsigned?"UNSIGNED":"PASS"):"PENDING");
    row(s,"Source SHA-256","源码 SHA-256",sha);
    return s.toString();
  }
  static void row(StringBuilder b,String en,String zh,String value) {
    b.append(en).append(" / ").append(zh).append(": ").append(value).append('\n');
  }
  static String display(String report,boolean en) {
    StringBuilder result=new StringBuilder();
    for(String line:report.split("\n")){
      int sep=line.indexOf(" / "), colon=line.indexOf(": ");
      if(sep>=0 && colon>sep){
        String value=line.substring(colon+2);
        if(!en) value=value.replaceFirst("^PRESENT$","文件已就绪").replaceFirst("^PASS$","通过")
          .replaceFirst("^BLOCKED$","已阻止").replaceFirst("^PENDING$","待实测")
          .replaceFirst("^MISSING ","缺少 ").replaceFirst("^LOW ","不足 ");
        if(!en)value=value.replace("generated settings.gradle","自动生成 settings.gradle").replace(" module(s)"," 个模块").replace("Manifest → Gradle","清单转 Gradle");
        result.append(en?line.substring(0,sep):line.substring(sep+3,colon)).append(en?": ":"　").append(value);
      } else result.append(line);
      result.append('\n');
    }
    return result.toString().trim();
  }
}
