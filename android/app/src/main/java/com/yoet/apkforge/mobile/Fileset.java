package com.yoet.apkforge.mobile;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

final class Fileset {
  static final long M = 1024 * 1024;

  static void mkdir(File d) throws IOException {
    if (!d.isDirectory() && !d.mkdirs()) throw new IOException("无法创建目录或空间不足 · " + d.getName());
  }

  /**
   * Validate a strict descendant of a trusted app-owned root. Android may expose
   * the same data directory through an OS alias in the root's ancestors
   * (e.g. /data/user/0 and /data/data). Compare relative paths beneath the
   * canonical root, not the global absolute and canonical path spellings.
   * Still reject traversal and every symbolic link at or below the root,
   * including dangling links and links that happen to stay inside the root.
   */
  static File checkedChild(File root, File child, String message) throws IOException {
    Path base = root.getAbsoluteFile().toPath();
    Path target = child.getAbsoluteFile().toPath();
    if (!base.equals(base.normalize()) || !target.equals(target.normalize())
        || !target.startsWith(base) || target.equals(base)
        || Files.isSymbolicLink(base)) throw new IOException(message);
    Path current = root.getCanonicalFile().toPath();
    for (Path component : base.relativize(target)) {
      current = current.resolve(component);
      if (Files.isSymbolicLink(current)) throw new IOException(message);
    }
    if (!child.getCanonicalFile().toPath().equals(current)) throw new IOException(message);
    return child;
  }

  static void erase(File file) throws IOException {
    if (!Files.isSymbolicLink(file.toPath()) && file.isDirectory()) {
      File[] children = file.listFiles();
      if (children == null) throw new IOException("无法读取目录");
      for (File f : children) erase(f);
    }
    Files.deleteIfExists(file.toPath());
  }

  static void move(File from, File to) throws IOException {
    mkdir(to.getParentFile());
    Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE);
  }

  static String read(File f) throws IOException {
    if (!f.isFile() || f.length() > 128 * 1024)
      throw new IOException("缺少配置文件或配置过大 · " + f.getName());
    return new String(Files.readAllBytes(f.toPath()), UTF_8);
  }

  static void write(File f, String value) throws IOException {
    mkdir(f.getParentFile());
    Files.write(f.toPath(), value.getBytes(UTF_8));
  }

  static String hex(byte[] b) {
    StringBuilder s = new StringBuilder();
    for (byte x : b) s.append(String.format(Locale.ROOT, "%02x", x & 255));
    return s.toString();
  }

  static String hash(File f) throws Exception {
    return hash(f,"SHA-256");
  }

  static String hash(File f,String algorithm) throws Exception {
    MessageDigest md = MessageDigest.getInstance(algorithm);
    try (InputStream in = new FileInputStream(f)) {
      byte[] b = new byte[65536];
      for (int n; (n = in.read(b)) != -1; ) md.update(b, 0, n);
    }
    return hex(md.digest());
  }

  static String mb(long bytes) {
    return String.format(Locale.ROOT, "%.2f MiB", bytes / (1024. * 1024));
  }

  static void receive(Job job, InputStream input, File to, long limit, long expected)
      throws Exception {
    job.stream = input;
    try (InputStream in = input;
        OutputStream out = new BufferedOutputStream(new FileOutputStream(to))) {
      byte[] buf = new byte[65536];
      long n = 0, shown = -1;
      for (int count; (count = in.read(buf)) != -1; ) {
        job.check();
        n += count;
        if (n > limit) throw new IOException("文件超出限制 · " + mb(limit));
        out.write(buf, 0, count);
        if (n / 131072 != shown) {
          shown = n / 131072;
          job.progress = mb(n) + (expected > 0 ? " / " + mb(expected) : "");
        }
      }
      if (expected > 0 && expected != n)
        throw new IOException("读取不完整 · " + n + " / " + expected + " 字节");
      job.log("已接收 " + n + " 字节");
      job.progress = mb(n);
    } finally {
      job.stream = null;
    }
  }

  // Stream local entries. Never restore links, executable modes or timestamps.
  static void unpack(Job job, File zip, File root, boolean source) throws Exception {
    if (root.exists()) throw new IOException("解压目标必须是新目录");
    mkdir(root);
    final long max = source ? 384 * M : 1100 * M, one = source ? 80 * M : 300 * M;
    final int maxCount = source ? 20000 : 60000;
    HashSet<String> seen = new HashSet<>();
    long total = 0;
    int count = 0;
    byte[] buf = new byte[65536];
    try (ZipInputStream in =
        new ZipInputStream(new BufferedInputStream(new FileInputStream(zip), 65536))) {
      for (ZipEntry e; (e = in.getNextEntry()) != null; ) {
        job.check();
        String key = e.getName();
        if (++count > maxCount) throw new IOException("ZIP 条目过多");
        if (key.endsWith("/")) key = key.substring(0, key.length() - 1);
        if (key.isEmpty()
            || key.length() > 600
            || key.contains("\\")
            || key.contains(":")
            || key.startsWith("/")
            || key.chars().anyMatch(x -> x < 32)
            || !seen.add(key.toLowerCase(Locale.ROOT))) throw new IOException("ZIP 路径非法或重复");
        String[] parts = key.split("/", -1);
        if (parts.length > 48) throw new IOException("ZIP 嵌套太深");
        for (String part : parts)
          if (part.isEmpty() || part.equals("..") || part.equals(".") || part.length() > 240)
            throw new IOException("ZIP 含越界路径");
        File dest = new File(root, key);
        if (!dest.getCanonicalPath().startsWith(root.getCanonicalPath() + File.separator))
          throw new IOException("ZIP 越界");
        if (e.getSize() > one) throw new IOException("ZIP 单文件过大");
        if (e.isDirectory()) {
          if (in.read() != -1) throw new IOException("ZIP 目录包含异常内容");
          mkdir(dest);
          continue;
        }
        mkdir(dest.getParentFile());
        long local = 0;
        try (OutputStream out =
            new BufferedOutputStream(
                Files.newOutputStream(dest.toPath(), StandardOpenOption.CREATE_NEW))) {
          for (int n; (n = in.read(buf)) != -1; ) {
            job.check();
            local += n;
            total += n;
            if (local > one || total > max || source && total > Math.max(8 * M, zip.length() * 180))
              throw new IOException("ZIP 解压大小或压缩比超限");
            out.write(buf, 0, n);
          }
        }
        if (source
            && local > 2 * M
            && e.getCompressedSize() >= 0
            && local > 180 * e.getCompressedSize()) throw new IOException("ZIP 条目压缩比超限");
        if (count % 16 == 0) job.progress = count + " 项 · " + mb(total);
      }
    }
    if (total == 0) throw new IOException("文件为空、损坏或不是 ZIP");
    job.log("实际解压 " + count + " 项 · " + mb(total));
  }
}
