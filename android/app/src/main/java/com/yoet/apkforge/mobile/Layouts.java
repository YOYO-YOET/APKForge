package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/** Maps source-only or settings-less archives into the same restricted Gradle planner.
 * Only fixed templates are generated. All supplied Gradle scripts still pass Plan.accept.
 */
final class Layouts {
  static final String NS="http://schemas.android.com/apk/res/android";
  static void check(boolean ok,String error) throws IOException {
    if(!ok) throw new IOException(error);
  }
  static void copy(Job job,File src,File dest) throws Exception {
    if(!src.isDirectory())return;
    try(Stream<Path> stream=Files.walk(src.toPath())){
      for(Iterator<Path> it=stream.iterator();it.hasNext();){
        job.check();
        Path f=it.next();
        if(!Files.isRegularFile(f))continue;
        String rel=src.toPath().relativize(f).toString();
        check(!rel.toLowerCase(Locale.ROOT).matches(".*\\.(jks|keystore|p12|pfx|pem|key|so|aidl|rs|jar|aar|dex|class|apk)"),"不支持的二进制或密钥文件");
        File out=new File(dest,rel);
        Fileset.mkdir(out.getParentFile());
        Files.copy(f,out.toPath());
      }
    }
  }
  static boolean has(File root,String ext)throws IOException{
    if(!root.isDirectory())return false;
    try(Stream<Path> files=Files.walk(root.toPath())){
      return files.anyMatch(p->Files.isRegularFile(p)&&p.toString().endsWith(ext));
    }
  }
  static String attr(Element e,String name,String fallback,String syntax)throws IOException{
    String val=e.hasAttributeNS(NS,name)?e.getAttributeNS(NS,name):fallback;
    check(val.matches(syntax),"清单字段无效或需要明确值 · "+name);
    return val;
  }
  static File website(Plan p,File input,File stage)throws Exception{
    List<Path> entries=new ArrayList<>();
    try(Stream<Path> files=Files.walk(input.toPath())){
      for(Iterator<Path> it=files.iterator();it.hasNext();){
        p.job.check();
        Path f=it.next();
        String n=f.getFileName().toString();
        check(!n.matches("pubspec[.]yaml|project[.]godot|config[.]xml|capacitor[.]config[.].*|node_modules|.*[.](java|kt|dart|tsx|jsx|gradle)"),
          "请先导出独立静态站点 / Export a standalone static site first");
        if(n.equals("index.html")&&Files.isRegularFile(f))entries.add(f);
      }
    }
    check(entries.size()==1,"需唯一 index.html / Select one static site");
    Path root=entries.get(0).getParent();
    String pkg="local.forge.site"+Fileset.hash(entries.get(0).toFile()).substring(0,16);
    File main=new File(stage,"app/src/main");
    int count=0,skipped=0;
    try(Stream<Path> files=Files.walk(root)){
      for(Iterator<Path> it=files.iterator();it.hasNext();){
        p.job.check();
        Path f=it.next();
        if(!Files.isRegularFile(f))continue;
        String rel=root.relativize(f).toString().replace(File.separatorChar,'/');
        if(rel.startsWith(".")||rel.contains("/.")||rel.matches("(?i)(.*/)?(package(-lock)?[.]json|google-services[.]json|credentials[.]json)")
            ||!rel.matches("(?i).+[.](html?|css|js|mjs|wasm|json|png|jpg|jpeg|gif|webp|svg|ico|avif|mp3|mp4|ogg|wav|webm|woff2?|ttf|otf|webmanifest|glb|gltf)")){
          skipped++;
          continue;
        }
        File out=new File(main,"assets/site/"+rel);
        Fileset.mkdir(out.getParentFile());
        Files.copy(f,out.toPath());
        count++;
      }
    }
    Fileset.write(new File(stage,"settings.gradle"),Plan.REPOS+"include ':app'\n");
    Fileset.write(new File(stage,"app/build.gradle"),"plugins {\nid 'com.android.application' version '8.5.2'\n}\nandroid {\nnamespace '"+pkg+"'\ncompileSdk 34\ndefaultConfig {\napplicationId '"+pkg+"'\nminSdk 23\ntargetSdk 34\nversionCode 1\nversionName '1.0'\n}\n}\n");
    Fileset.write(new File(main,"AndroidManifest.xml"),"<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\"><application android:label=\"Offline Site\" android:allowBackup=\"false\" android:theme=\"@android:style/Theme.Material.Light.NoActionBar\"><activity android:name=\".Site\" android:exported=\"true\"><intent-filter><action android:name=\"android.intent.action.MAIN\"/><category android:name=\"android.intent.category.LAUNCHER\"/></intent-filter></activity></application></manifest>");
    Fileset.write(new File(main,"java/Site.java"),"package "+pkg+";\n"+
        "import android.app.Activity;\n"+
        "import android.os.Bundle;\n"+
        "import android.webkit.*;\n"+
        "import java.io.*;\n"+
        "import java.util.Locale;\n"+
        "public final class Site extends Activity {\n"+
        "  private WebView view;\n"+
        "  private static final String HOST=\"appassets.androidplatform.net\";\n"+
        "  @Override public void onCreate(Bundle state){\n"+
        "    super.onCreate(state);\n"+
        "    view=new WebView(this);\n"+
        "    WebSettings settings=view.getSettings();\n"+
        "    settings.setAllowFileAccess(false);\n"+
        "    settings.setAllowContentAccess(false);\n"+
        "    settings.setBlockNetworkLoads(true);\n"+
        "    settings.setJavaScriptEnabled(true);\n"+
        "    settings.setDomStorageEnabled(true);\n"+
        "    view.setWebViewClient(new WebViewClient(){\n"+
        "      boolean local(android.net.Uri u){\n"+
        "        return \"https\".equals(u.getScheme()) && HOST.equals(u.getAuthority());\n"+
        "      }\n"+
        "      public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){\n"+
        "        return !local(req.getUrl());\n"+
        "      }\n"+
        "      public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){\n"+
        "        android.net.Uri u=req.getUrl();\n"+
        "        String path=u.getPath();\n"+
        "        if(local(u) && path!=null && path.startsWith(\"/\") && !path.contains(\"..\")\n"+
        "            && path.indexOf('\\\\')<0 && path.indexOf(0)<0 && \"GET\".equals(req.getMethod())){\n"+
        "          if(path.endsWith(\"/\"))path+=\"index.html\";\n"+
        "          String ext=path.substring(path.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);\n"+
        "          String type=MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);\n"+
        "          if(ext.equals(\"js\")||ext.equals(\"mjs\"))type=\"application/javascript\";\n"+
        "          if(ext.equals(\"wasm\"))type=\"application/wasm\";\n"+
        "          if(ext.equals(\"css\"))type=\"text/css\";\n"+
        "          if(ext.equals(\"html\"))type=\"text/html\";\n"+
        "          try{return new WebResourceResponse(type==null?\"application/octet-stream\":type,null,getAssets().open(\"site\"+path));}\n"+
        "          catch(IOException missing){}\n"+
        "        }\n"+
        "        return new WebResourceResponse(\"text/plain\",\"UTF-8\",404,\"Not Found\",null,new ByteArrayInputStream(new byte[0]));\n"+
        "      }\n"+
        "    });\n"+
        "    setContentView(view);\n"+
        "    view.loadUrl(\"https://\"+HOST+\"/index.html\");\n"+
        "  }\n"+
        "  @Override public void onBackPressed(){\n"+
        "    if(view.canGoBack())view.goBack();else super.onBackPressed();\n"+
        "  }\n"+
        "  @Override protected void onDestroy(){view.destroy();super.onDestroy();}\n"+
        "}\n");
    p.name=pkg;
    p.layout="WebView · offline / 离线 · "+count+" assets · "+skipped+" skipped / 已跳过";
    p.job.log(p.layout);
    return stage;
  }
  static File adapt(Plan p,File input,List<File> builds,List<File> manifests,boolean web)throws Exception{
    File stage=new File(p.work.getParentFile(),"layout");
    Fileset.mkdir(stage);
    if(!builds.isEmpty())return modules(p,input,stage,builds);
    if(manifests.isEmpty()&&web)return website(p,input,stage);
    check(manifests.size()==1,manifests.size()>1?"存在多个 AndroidManifest.xml，请单独导入一个应用":
        web?"仅发现网页资源，缺少 AndroidManifest.xml 和 Android 入口类":"缺少 Android 清单和 Gradle 工程，请检查是否选中了正确的 ZIP");
    File manifest=manifests.get(0),root=manifest.getParentFile();
    String xml=Fileset.read(manifest).replaceFirst("^\uFEFF","");
    check(!xml.contains("<!DOCTYPE")&&!xml.contains("<!ENTITY")&&xml.indexOf(0)<0,"清单禁止外部实体与 DTD");
    DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    factory.setExpandEntityReferences(false);
    javax.xml.parsers.DocumentBuilder reader=factory.newDocumentBuilder();
    reader.setEntityResolver((a,b)->{throw new org.xml.sax.SAXException("External XML denied");});
    Element m=reader.parse(new InputSource(new StringReader(xml))).getDocumentElement();
    String pkg=m.getAttribute("package");
    check(m.getTagName().equals("manifest")&&pkg.length()<=200&&pkg.matches("[a-zA-Z][A-Za-z0-9_]*(\\.[a-zA-Z][A-Za-z0-9_]*)+")
        &&m.getElementsByTagName("application").getLength()==1,"清单需声明有效的包名和 application");
    NodeList sdk=m.getElementsByTagName("uses-sdk");
    check(sdk.getLength()==1,"清单需要明确的 uses-sdk");
    Element u=(Element)sdk.item(0);
    String min=attr(u,"minSdkVersion","","[1-9][0-9]?"),target=attr(u,"targetSdkVersion",min,"[1-9][0-9]?");
    check(Integer.parseInt(target)>=Integer.parseInt(min)&&Integer.parseInt(min)<=34,"清单 SDK 范围不受支持");
    String code=attr(m,"versionCode","1","[1-9][0-9]{0,8}"),version=attr(m,"versionName","1.0","[A-Za-z0-9_. -]{1,80}");
    File main=new File(stage,"app/src/main");
    Fileset.mkdir(main);
    Fileset.write(new File(main,"AndroidManifest.xml"),xml);
    File properties=new File(root,"project.properties");
    if(properties.isFile()){
      Properties config=new Properties();
      try(InputStream in=new FileInputStream(properties)){config.load(in);}
      check(!"true".equalsIgnoreCase(config.getProperty("android.library")) &&
          config.stringPropertyNames().stream().noneMatch(k->k.startsWith("android.library.reference.")),
          "ADT 库工程请先导出 Gradle / Export ADT library modules first");
    }
    StringBuilder libraries=new StringBuilder();
    for(String name:new String[]{"libs","jniLibs"}){
      File folder=new File(root,name);
      if(!folder.exists())continue;
      check(folder.isDirectory(),"Invalid "+name);
      try(Stream<Path> walk=Files.walk(folder.toPath())){
        for(Iterator<Path> it=walk.sorted().iterator();it.hasNext();){
          p.job.check();
          Path f=it.next();
          if(!Files.isRegularFile(f))continue;
          String rel=folder.toPath().relativize(f).toString().replace(File.separatorChar,'/');
          File out;
          if(name.equals("libs") && rel.matches("[A-Za-z0-9_][A-Za-z0-9_+.-]{0,100}[.](jar|aar)")&&!rel.contains("..")){
            out=new File(stage,"app/libs/"+rel);
            libraries.append("implementation(files(\"libs/").append(rel).append("\"))\n");
          }else{
            check(Plan.nativePath("main/jniLibs/"+rel),"不支持的二进制或密钥文件 / Invalid legacy library");
            out=new File(main,"jniLibs/"+rel);
          }
          Fileset.mkdir(out.getParentFile());
          Files.copy(f,out.toPath());
        }
      }
    }
    File javaDir=new File(root,"java"),ktDir=new File(root,"kotlin"),src=new File(root,"src");
    if(src.isDirectory()){
      check(!javaDir.exists()&&!ktDir.exists(),"源码目录冲突，请只保留一种项目布局");
      copy(p.job,src,new File(main,"java"));
    }else{
      copy(p.job,javaDir,new File(main,"java"));
      copy(p.job,ktDir,new File(main,"kotlin"));
    }
    boolean kt=has(main,".kt");
    check(kt||has(main,".java"),"缺少 java、kotlin 或 src 目录中的 Android 源文件");
    for(String folder:new String[]{"assets","res"})copy(p.job,new File(root,folder),new File(main,folder));
    String plugins="id 'com.android.application' version '8.5.2'"+(kt?"\nid 'org.jetbrains.kotlin.android' version '1.9.24'":"");
    String script="plugins {\n"+plugins+"\n}\nandroid {\nnamespace '"+pkg+"'\ncompileSdk 34\n"
        +(kt?"kotlinOptions { jvmTarget = '1.8' }\n":"")
        +"defaultConfig {\napplicationId '"+pkg+"'\nminSdk "+min+"\ntargetSdk "+target+"\nversionCode "+code+"\nversionName '"+version+"'\n}\n}\n";
    Fileset.write(new File(stage,"settings.gradle"),Plan.REPOS+"include ':app'\n");
    if(libraries.length()>0)script+="dependencies {\n"+libraries+"}\n";
    Fileset.write(new File(stage,"app/build.gradle"),script);
    p.name=pkg;
    p.layout="Manifest → Gradle · "+pkg+" · "+version+" ("+code+") · minSdk "+min+" · targetSdk "+target+" · compileSdk 34";
    p.job.log(p.layout+"\nGenerated in private workspace · settings.gradle, app/build.gradle · scripts ignored");
    return stage;
  }
  static File modules(Plan p,File input,File stage,List<File> builds)throws Exception{
    List<File> dirs=new ArrayList<>();
    for(File dir:builds)if(new File(dir,"src/main/AndroidManifest.xml").isFile())dirs.add(dir);
    check(!dirs.isEmpty()&&dirs.size()<=24,"缺少模块的 src/main/AndroidManifest.xml 或模块过多");
    File base=dirs.get(0).getParentFile();
    boolean standalone=dirs.size()==1 && !builds.contains(base);
    if(standalone)base=dirs.get(0);
    Set<File> allowed=new HashSet<>(dirs);allowed.add(base);
    check(allowed.containsAll(builds),"检测到多个根工程，请一次导入一个项目");
    StringBuilder settings=new StringBuilder(Plan.REPOS);
    Set<String> missing=new TreeSet<>();
    for(File dir:dirs){
      check(standalone||dir.getParentFile().equals(base),"检测到多个根工程，请一次导入一个项目");
      String id=standalone?"app":dir.getName();
      check((":"+id).matches(Plan.MOD),"模块目录名称不受支持");
      p.local.original.put(":"+id,dir);
      File out=new File(stage,id);
      Fileset.mkdir(out);
      File build=Plan.script(dir,"build");
      Files.copy(build.toPath(),new File(out,build.getName()).toPath());
      copy(p.job,new File(dir,"src"),new File(out,"src"));
      settings.append("include ':").append(id).append("'\n");
      if(standalone){
        String text=Fileset.read(build);
        for(String plugin:new String[]{Plan.APP,Plan.KT})
          if(text.contains(plugin)&&!text.matches("(?s).*"+java.util.regex.Pattern.quote(plugin)+"['\"]\\s*\\)?\\s+version\\s+.*"))
            missing.add(plugin);
      }
    }
    if(!standalone&&builds.contains(base)){
      File build=Plan.script(base,"build");
      Files.copy(build.toPath(),new File(stage,build.getName()).toPath());
    }else if(!missing.isEmpty()){
      StringBuilder script=new StringBuilder("plugins {\n");
      for(String plugin:missing)script.append("id '").append(plugin).append("' version '").append(plugin.equals(Plan.KT)?"1.9.24":"8.5.2").append("' apply false\n");
      Fileset.write(new File(stage,"build.gradle"),script+"}\n");
    }

    for(String rel:new String[]{"gradle.properties","gradle/wrapper/gradle-wrapper.properties"}){
      File f=new File(base,rel);
      if(standalone&&!base.equals(input)&&!f.exists())f=new File(base.getParentFile(),rel);
      if(f.isFile())Fileset.write(new File(stage,rel),Fileset.read(f));
    }
    Fileset.write(new File(stage,"settings.gradle"),settings.toString());
    p.layout="Gradle · generated settings.gradle · "+dirs.size()+" module(s)"+(missing.isEmpty()?"":" · "+missing+" (AGP 8.5.2 / Kotlin 1.9.24)");
    p.job.log(p.layout);
    return stage;
  }
}
