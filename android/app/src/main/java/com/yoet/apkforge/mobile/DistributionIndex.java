package com.yoet.apkforge.mobile;

import java.io.*;
import java.net.URL;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Resolve only version identifiers. No repository, URL or digest is trusted from an import. */
final class DistributionIndex {
  static final String GOOGLE = "https://dl.google.com/android/repository/";
  static final String GRADLE = "https://downloads.gradle.org/distributions/";
  private final Job job;
  private final File base;
  private Document sdk;

  DistributionIndex(File base, Job job) { this.base=base; this.job=job; }

  static Setup.Part describe(String target) {
    for (Setup.Part part : Setup.catalog()) if (part.target.equals(target)) return part;
    if (target.startsWith("gradle-") && Toolchain.stable(target.substring(7))) {
      String version = target.substring(7);
      return new Setup.Part("Gradle "+version, GRADLE+target+"-bin.zip", -1, "", target, target,
          "lib/gradle-launcher-"+version+".jar");
    }
    if (target.matches("sdk/platforms/android-[1-9][0-9]{1,2}"))
      return new Setup.Part("SDK Platform "+target.substring(22), "", -1, "", "", target, "android.jar");
    if (target.matches("sdk/build-tools/[1-9][0-9]{1,2}(?:[.][0-9]{1,3}){2}"))
      return new Setup.Part("Build Tools "+target.substring(16), "", -1, "", "", target, "core-lambda-stubs.jar");
    throw new IllegalArgumentException("Invalid tool identifier / 无效工具名称");
  }

  String publisherGradle(String agp, boolean offline) throws Exception {
    Plan.require(Toolchain.stable(agp),"Invalid AGP");
    File saved = new File(base,"index/agp-"+agp);
    if (saved.isFile()) {
      String cached = Fileset.read(saved).trim();
      if (Toolchain.stable(cached)) return cached;
    }
    Plan.require(!offline,"离线缓存缺少 AGP "+agp+" 元数据 / Supply a Gradle Wrapper");
    String module = read("https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/"
        +agp+"/gradle-"+agp+".module",512*1024);
    String version = Plan.findVersion("\"createdBy\"\\s*:\\s*\\{\\s*\"gradle\"\\s*:\\s*\\{\\s*\"version\"\\s*:\\s*\"([0-9.]+)\"",module);
    Plan.require(Toolchain.stable(version),"AGP "+agp+" · 请声明 Gradle Wrapper / specify Gradle Wrapper");
    Fileset.write(saved,version);
    return version;
  }

  Setup.Part resolve(Setup.Part part) throws Exception {
    if (!part.digest.isEmpty()) return part;
    job.phase("版本校验 / Resolve "+part.label);
    if (part.target.startsWith("gradle-")) {
      String hash=read(part.url+".sha256",1024).trim().toLowerCase(Locale.ROOT);
      Plan.require(hash.matches("[0-9a-f]{64}"),"Gradle SHA-256 invalid");
      return new Setup.Part(part.label,part.url,-1,hash,part.folder,part.target,part.probe);
    }
    if (sdk==null) sdk=parse(read(GOOGLE+"repository2-3.xml",6*1024*1024));
    return android(sdk,part);
  }

  static Document parse(String xml) throws Exception {
    Plan.require(!xml.contains("<!DOCTYPE") && !xml.contains("<!ENTITY"),"Invalid SDK metadata");
    DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setExpandEntityReferences(false);
    return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  private static String child(Element node,String name) {
    Node n=node.getElementsByTagName(name).item(0);
    return n==null?"":n.getTextContent().trim();
  }

  static Setup.Part android(Document doc, Setup.Part part) throws IOException {
    String path = part.target.substring(4).replace('/',';');
    NodeList packages=doc.getElementsByTagName("remotePackage");
    for(int i=0;i<packages.getLength();i++){
      Element pkg=(Element)packages.item(i);
      if (!path.equals(pkg.getAttribute("path")) || pkg.hasAttribute("obsolete")) continue;
      Element channel=(Element)pkg.getElementsByTagName("channelRef").item(0);
      Element license=(Element)pkg.getElementsByTagName("uses-license").item(0);
      if (channel==null || !"channel-0".equals(channel.getAttribute("ref")) ||
          license==null || !"android-sdk-license".equals(license.getAttribute("ref"))) continue;
      NodeList list=pkg.getElementsByTagName("archive");
      for(int j=0;j<list.getLength();j++) {
        Element entry=(Element)list.item(j);
        String host=child(entry,"host-os");
        if (!host.isEmpty() && !host.equals("linux")) continue;
        Element full=(Element)entry.getElementsByTagName("complete").item(0);
        if(full==null) continue;
        String name=child(full,"url"),hash=child(full,"checksum").toLowerCase(Locale.ROOT);
        String size=child(full,"size");
        if (!name.matches("[a-zA-Z0-9_-][a-zA-Z0-9_.-]{0,160}[.]zip") ||
            !hash.matches("[0-9a-f]{40}|[0-9a-f]{64}") || !size.matches("[1-9][0-9]{0,8}")) continue;
        long bytes=Long.parseLong(size);
        Plan.require(bytes<=512*Fileset.M,"SDK too large / 工具包过大");
        return new Setup.Part(part.label,GOOGLE+name,bytes,hash,"",part.target,part.probe);
      }
    }
    throw new IOException("SDK 目录无对应稳定版本 / SDK package unavailable · "+path);
  }

  private String read(String address,int maxBytes) throws Exception {
    URL next=new URL(address);
    for (int hop=0;hop<6;hop++){
      job.check();
      Plan.require(ModelStore.allowed(next),"Metadata origin rejected");
      HttpsURLConnection c=(HttpsURLConnection)next.openConnection();
      c.setConnectTimeout(15000);
      c.setReadTimeout(25000);
      c.setInstanceFollowRedirects(false);
      try {
        int code=c.getResponseCode();
        if(code>=300 && code<400 && c.getHeaderField("Location")!=null){
          next=new URL(next,c.getHeaderField("Location"));
          continue;
        }
        Plan.require(code==200,"Metadata HTTP "+code+" · "+next.getHost());
        try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()){
          job.stream=in;
          byte[] buf=new byte[16384];
          for(int n;(n=in.read(buf))!=-1;){
            job.check();
            Plan.require(out.size()+n<=maxBytes,"Metadata exceeds limit");
            out.write(buf,0,n);
          }
          return out.toString("UTF-8");
        } finally { job.stream=null; }
      } finally { c.disconnect(); }
    }
    throw new IOException("Too many metadata redirects");
  }
}
