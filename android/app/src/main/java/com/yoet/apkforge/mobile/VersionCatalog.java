package com.yoet.apkforge.mobile;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Read literal TOML aliases only. Expanded lines still pass the managed DSL parser. */
final class VersionCatalog {
  final Map<String,String> values = new LinkedHashMap<>();
  final Map<String,String> plugins = new LinkedHashMap<>();
  final Map<String,String> libraries = new LinkedHashMap<>();
  static final String KEY = "[a-zA-Z][\\w.-]{0,100}";
  private static final Pattern ENTRY = Pattern.compile("(" + KEY + ")\\s*=\\s*(.+)");
  private static final Pattern FIELD = Pattern.compile(
      "(id|module|group|name|version(?:\\.ref)?)\\s*=\\s*([\"'])([\\w.:+-]{1,180})\\2");
  static String key(String name) { return name.replace('-', '.').replace('_', '.'); }

  static VersionCatalog read(File root) throws IOException {
    VersionCatalog result = new VersionCatalog();
    File file = new File(root, "gradle/libs.versions.toml");
    if (!file.isFile()) return result;
    String section = "";
    Map<String,String> raw = new LinkedHashMap<>();
    for (String line : Fileset.read(file).split("\n")) {
      String s = line.replaceFirst("#.*$", "").trim();
      if (s.startsWith("[")) {
        section = s;
        continue;
      }
      Matcher m = ENTRY.matcher(s);
      if (!m.matches()) continue;
      String alias = key(m.group(1));
      String item = m.group(2);
      if (section.equals("[versions]")) {
        if (item.matches("[\"'][\\w.+-]{1,80}[\"']"))
          result.put(result.values, alias, item.substring(1,item.length()-1));
      } else if (section.equals("[plugins]") || section.equals("[libraries]")) {
        result.put(raw, section + alias, item);
      }
    }
    for (Map.Entry<String,String> entry : raw.entrySet()) {
      String item = entry.getValue();
      boolean plugin = entry.getKey().startsWith("[plugins]");
      String alias = entry.getKey().substring(entry.getKey().indexOf(']') + 1);
      if (!plugin && item.matches("[\"'][\\w.-]+:[\\w.-]+:[\\w.-]+[\"']")) {
        result.put(result.libraries, alias, item.substring(1,item.length()-1));
        continue;
      }
      if (!item.startsWith("{") || !item.endsWith("}")) continue;
      Map<String,String> fields = new HashMap<>();
      for (String field : item.substring(1, item.length()-1).split(",")) {
        Matcher m = FIELD.matcher(field.trim());
        if (!m.matches() || fields.put(m.group(1), m.group(3)) != null) {
          fields.clear();
          break;
        }
      }
      String version = fields.getOrDefault("version", "");
      if (fields.containsKey("version.ref")) {
        version = result.values.get(key(fields.get("version.ref")));
        if (version == null) continue;
      }
      if (plugin) {
        String id = fields.getOrDefault("id", "");
        if (id.matches("[\\w.-]+") && Toolchain.stable(version))
          result.put(result.plugins, alias, id + ":" + version);
      } else {
        String module = fields.get("module");
        if (module == null && fields.containsKey("group") && fields.containsKey("name"))
          module = fields.get("group") + ":" + fields.get("name");
        if (module != null && module.matches("[\\w.-]+:[\\w.-]+") && version.matches("[\\w.-]*"))
          result.put(result.libraries, alias, module + (version.isEmpty() ? "" : ":" + version));
      }
    }
    return result;
  }

  private void put(Map<String,String> map,String key,String value) throws IOException {
    Plan.require(map.put(key,value) == null, "重复版本别名 / Duplicate catalog alias: " + key);
  }

  String expand(String line) {
    if (!line.contains("libs.")) return line;
    Matcher plugin = Plan.match("alias\\s*\\(\\s*libs\\.plugins\\.("+KEY+")\\s*\\)(\\s+apply\\s+false)?",line);
    if (plugin.matches() && plugins.containsKey(plugin.group(1))) {
      String[] spec = plugins.get(plugin.group(1)).split(":");
      return "id(\""+spec[0]+"\") version \""+spec[1]+"\""+(plugin.group(2)==null?"":" apply false");
    }
    Matcher version = Plan.match("(compileSdk|minSdk|targetSdk|versionCode|versionName|buildToolsVersion)\\s*=?\\s*libs\\.versions\\.("+KEY+")\\.get\\(\\)(?:\\.toInt(?:eger)?\\(\\))?",line);
    if (version.matches() && values.containsKey(version.group(2))) {
      String name = version.group(1), v = values.get(version.group(2));
      if (name.equals("versionName") || name.equals("buildToolsVersion")) return name+" = \""+v+"\"";
      if (v.matches("[0-9]{1,9}")) return name+" = "+v;
    }
    Matcher dep = Plan.match("([a-zA-Z]+)\\s*\\(\\s*(platform\\s*\\(\\s*)?libs\\.("+KEY+")\\s*\\)(\\s*\\))?",line);
    if (dep.matches() && (dep.group(2)==null)==(dep.group(4)==null) && libraries.containsKey(dep.group(3))) {
      String coordinate = "\""+libraries.get(dep.group(3))+"\"";
      return dep.group(1)+"("+(dep.group(2)==null?coordinate:"platform("+coordinate+")")+")";
    }
    return line;
  }
}
