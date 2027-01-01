package com.yoet.apkforge.mobile;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Streaming failure explanation. Never include project-controlled strings in share(). */
final class Diagnosis {
  private static final Pattern ANSI = Pattern.compile("\033\\[[0-9;]*[mK]");
  private static final Pattern NOISE = Pattern.compile(
      "(?i)^(?:w: |warning[: ]|note: |\\[warn\\]|.{1,350}\\.(?:java|kt|xml):[0-9: ]+warning:)");
  private static final Pattern LOCATION = Pattern.compile(
      "(?i)([\\p{L}0-9_.-]{1,100}\\.(?:gradle(?:\\.kts)?|java|kt|xml|cpp|cc|cxx|c|h|hpp|cmake|toml)|CMakeLists\\.txt)['\"]?\\s*(?::|line:?|第|\\()\\s*([0-9]{1,9})");
  private static final Pattern TOPIC = Pattern.compile(
      "(?i)(?:resource |method |reference[: ]+|no cached version of |could not (?:find|resolve) )([a-z0-9_.-]+(?:[/:][a-z0-9_.-]+){0,2})");
  private static final class Rule {
    final String[] fields;
    final int score;
    final Pattern pattern;
    Rule(String row) {
      fields = row.split("\t");
      score = Integer.parseInt(fields[1]);
      pattern = Pattern.compile(fields[3], Pattern.CASE_INSENSITIVE);
    }
  }
  private final List<Rule> rules = new ArrayList<>();
  private Rule best;
  private String key = "", nearby = "", topic = "";
  String location = "";
  int line, count, nearLine;
  String code() { return best.fields[0]; }

  private void reset() {
    best = rules.get(rules.size() - 1);
    key = nearby = location = topic = "";
    line = count = nearLine = 0;
  }

  static Diagnosis analyze(InputStream table, File transcript, String message) throws IOException {
    Diagnosis d = new Diagnosis();
    try (BufferedReader in = new BufferedReader(new InputStreamReader(table, StandardCharsets.UTF_8))) {
      for (String row; (row = in.readLine()) != null;) d.rules.add(new Rule(row));
    }
    d.reset();
    if (transcript.isFile()) {
      try (Reader reader = new InputStreamReader(new FileInputStream(transcript), StandardCharsets.UTF_8)) {
        char[] buf = new char[8192];
        StringBuilder row = new StringBuilder();
        int pos = 1;
        for (int n; (n = reader.read(buf)) != -1;) {
          for (int i = 0; i < n; i++) {
            if (buf[i] == '\n') {
              d.accept(row.toString(), pos++);
              row.setLength(0);
            } else if (row.length() < 1600) row.append(buf[i]);
          }
        }
        if (row.length() > 0) d.accept(row.toString(), pos);
      }
    }
    if (d.best.score >= 3) return d;
    for (String s : message.split("\n")) d.accept(s.substring(0, Math.min(1600, s.length())), 0);
    return d;
  }

  private void accept(String raw, int pos) {
    String s = ANSI.matcher(raw).replaceAll("").trim();
    if (s.isEmpty() || s.startsWith("at ") || s.startsWith("> Task ") || NOISE.matcher(s).find()) return;
    if (s.equals("网络异常，重试一次 / One retry after transient network failure")) {
      reset();
      return;
    }
    if (s.equals(key)) {
      if (pos > 0) count++;
      return;
    }
    String here = "";
    if (s.indexOf('.') >= 0 && (s.contains(":") || s.contains("第") || s.contains("("))) {
      Matcher m = LOCATION.matcher(s);
      if (m.find()) {
        here = m.group(1) + ":" + m.group(2);
        nearby = here;
        nearLine = pos;
      }
    }
    for (Rule r : rules) {
      if (r.score <= best.score || !r.pattern.matcher(s).find()) continue;
      best = r;
      key = s;
      line = pos;
      count = 1;
      location = here;
      if (here.isEmpty() && pos > 0 && pos - nearLine <= 8
          && (((code().equals("method") || code().equals("dsl")) && nearby.contains(".gradle"))
          || (code().equals("exported") && nearby.startsWith("AndroidManifest.xml:"))))
        location = nearby;
      Matcher m = TOPIC.matcher(s);
      topic = m.find() ? m.group(1).substring(0, Math.min(m.group(1).length(), 100)) : "";
    }
  }

  String share(boolean en) {
    return "APK Forge · " + code() + "\n" + best.fields[en ? 6 : 4] + "\n"
        + (en ? "Try this · " : "建议先做 · ") + best.fields[en ? 7 : 5]
        + (line == 0 ? "" : "\n" + (en ? "build.log line " + line : "构建日志第 " + line + " 行"))
        + (count <= 1 ? "" : (en ? " · " + count + " occurrences" : " · 同一条出现 " + count + " 次"));
  }

  String display(boolean en) {
    String text = share(en);
    return (en ? "What went wrong" : "哪里出了问题") + "\n"
        + text.substring(text.indexOf('\n') + 1)
        + (location.isEmpty() ? "" : "\n" + (en ? "Check " : "检查位置 · ") + location)
        + (topic.isEmpty() ? "" : "\n" + (en ? "Related name · " : "相关名称 · ") + topic);
  }
}
