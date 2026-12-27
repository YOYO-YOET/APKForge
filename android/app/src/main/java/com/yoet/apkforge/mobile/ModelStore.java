package com.yoet.apkforge.mobile;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

final class ModelStore {
  static final String[] names = {"Qwen2.5-Coder 0.5B", "Qwen2.5-Coder 1.5B", "GGUF · ChatML"};
  static final long[] size = {491400064L, 1117320768L};
  static final String[] revision = {
    "ebb2015119c907b064c512bf053e945850b5875f", "f86cb2c1fa58255f8052cc32aeede1b7482d4361"
  };
  static final String[] hash = {
    "1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32",
    "cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046"
  };
  final File dir;

  ModelStore(File base) {
    dir = new File(base, "ai");
  }

  File model(int i) {
    return new File(dir, "model" + i + ".gguf");
  }

  File part(int i) {
    return new File(dir, "model" + i + ".part");
  }

  File customHash() {
    return new File(dir, "custom.sha256");
  }

  void remove(int i) throws IOException {
    Fileset.erase(model(i));
    Fileset.erase(part(i));
    if (i == 2) Fileset.erase(customHash());
  }

  static boolean allowed(URL u) {
    String h = u.getHost().toLowerCase(Locale.ROOT);
    return "https".equals(u.getProtocol())
        && u.getUserInfo() == null
        && (u.getPort() == -1 || u.getPort() == 443)
        && (h.equals("huggingface.co")
            || h.endsWith(".hf.co")
            || h.equals("downloads.gradle.org")
            || h.equals("dl.google.com")
            || h.equals("repo.maven.apache.org")
            || h.equals("github.com")
            || h.equals("release-assets.githubusercontent.com"));
  }

  static long offset(int code, String range, long start, long len, long total) throws IOException {
    if (code == 200 && (len == -1 || len == total)) return 0;
    if (code == 206
        && ("bytes " + start + "-" + (total - 1) + "/" + total).equals(range)
        && (len == -1 || len == total - start)) return start;
    throw new IOException("HTTP / Content-Range " + code);
  }

  static void fetch(Job job, String url, File dest, long bytes, String digest) throws Exception {
    Fileset.mkdir(dest.getParentFile());
    if (dest.length() > bytes) Fileset.erase(dest);
    long start = dest.length();
    if (dest.getParentFile().getUsableSpace() < bytes - start + 32 * Fileset.M)
      throw new IOException("Storage / 空间不足");
    URL next = new URL(url);
    for (int n = 0; start < bytes && n < 7; n++) {
      job.check();
      if (!allowed(next)) throw new IOException("拒绝下载来源 / Blocked origin");
      HttpsURLConnection c = (HttpsURLConnection) next.openConnection();
      c.setInstanceFollowRedirects(false);
      c.setConnectTimeout(15000);
      c.setReadTimeout(30000);
      c.setRequestProperty("Accept-Encoding", "identity");
      if (start > 0) c.setRequestProperty("Range", "bytes=" + start + "-");
      try {
        int code = c.getResponseCode();
        if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
          next = new URL(next, c.getHeaderField("Location"));
          continue;
        }
        long used =
            offset(code, c.getHeaderField("Content-Range"), start, c.getContentLengthLong(), bytes);
        try (InputStream in = c.getInputStream();
            OutputStream out = new BufferedOutputStream(new FileOutputStream(dest, used > 0))) {
          job.stream = in;
          byte[] buf = new byte[65536];
          for (int k; (k = in.read(buf)) != -1; ) {
            job.check();
            used += k;
            if (used > bytes) throw new IOException("Size exceeded");
            out.write(buf, 0, k);
            job.progress = used + " / " + bytes + " B · " + used * 100 / bytes + "%";
          }
        } finally {
          job.stream = null;
        }
        break;
      } finally {
        c.disconnect();
      }
    }
    job.check();
    if (dest.length() != bytes) throw new IOException("Incomplete / 未下载完整");
    job.phase("SHA-256");
    if (!Fileset.hash(dest).equals(digest)) {
      Fileset.erase(dest);
      throw new IOException("SHA-256 mismatch / 文件校验失败");
    }
    job.check();
  }

  void download(Job j, int i) throws Exception {
    String s = i == 0 ? "0.5" : "1.5";
    j.phase(names[i] + " · " + size[i] + " B");
    fetch(
        j,
        "https://huggingface.co/Qwen/Qwen2.5-Coder-"
            + s
            + "B-Instruct-GGUF/resolve/"
            + revision[i]
            + "/qwen2.5-coder-"
            + s
            + "b-instruct-q4_k_m.gguf",
        part(i),
        size[i],
        hash[i]);
    Fileset.move(part(i), model(i));
  }

  void load(Job j, InputStream input) throws Exception {
    Fileset.mkdir(dir);
    File tmp = part(2);
    try {
      Fileset.receive(j, input, tmp, 2048 * Fileset.M, -1);
      try (DataInputStream d = new DataInputStream(new FileInputStream(tmp))) {
        if (tmp.length() < 1024
            || d.readInt() != 0x47475546
            || Integer.reverseBytes(d.readInt()) != 3) throw new IOException("Expected GGUF v3");
      }
      String sha = Fileset.hash(tmp);
      j.check();
      Fileset.move(tmp, model(2));
      Fileset.write(customHash(), sha);
      j.log("SHA-256 " + sha);
    } finally {
      Fileset.erase(tmp);
    }
  }

  File checked(int i) throws Exception {
    File f = model(i);
    if (!f.isFile() || !Fileset.hash(f).equals(i == 2 ? Fileset.read(customHash()) : hash[i]))
      throw new IOException("请下载或重新导入模型 / Model missing or invalid");
    return f;
  }
}
