"use strict";
const $ = (id) => document.getElementById(id),
  main = $("main");
const token = location.hash.slice(1) || sessionStorage.getItem("forge");
if (token) sessionStorage.setItem("forge", token);
history.replaceState(null, "", location.pathname);
let active = null,
  homeData = null,
  timer,
  toastTimer,
  view = "home",
  busy = false;
const esc = (v) =>
  String(v ?? "").replace(
    /[&<>"']/g,
    (s) =>
      ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[
        s
      ],
  );
const fmt = (n) =>
  n >= 1048576
    ? (n / 1048576).toFixed(1) + " MiB"
    : (n / 1024).toFixed(1) + " KiB";
const time = (n) =>
  n >= 60
    ? Math.floor(n / 60) + tr(" 分 ", "m ") + Math.floor(n % 60) + tr(" 秒","s")
    : Number(n || 0).toFixed(1) + tr(" 秒","s");
const shapes = {
  upload: "M12 16V3m-5 5 5-5 5 5M4 14v5a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-5",
  folder:
    "M3 6a2 2 0 0 1 2-2h5l2 3h7a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z",
  lock: "M5 10h14v11H5ZM8 10V7a4 4 0 1 1 8 0v3m-4 5v2",
  refresh:
    "M20 4v6h-6M4 20v-6h6M4 9a8 8 0 0 1 14-3l2 4M4 14l2 4a8 8 0 0 0 14-3",
  next: "m9 5 7 7-7 7",
  back: "M20 12H4m7-7-7 7 7 7",
  box: "m12 2 9 5v10l-9 5-9-5V7zM3 7l9 5 9-5M12 12v10M7.5 4.5l9 5",
  download: "M12 3v13m-5-5 5 5 5-5M4 16v5h16v-5",
  clock: "M3 12a9 9 0 1 0 3-6L3 9m0-6v6h6m3-2v6l4 2",
  play: "M6 4v16l14-8z",
  stop: "M5 5h14v14H5z",
};
const icon = (n, k = 17) =>
  `<svg class="ic" aria-hidden="true" width="${k}" height="${k}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="${shapes[n]}"/></svg>`;
const btn = (action, label, style = "", image = "", attrs = "") =>
  `<button class="${style}" data-action="${action}" ${attrs}>${image ? icon(image) : ""}${label}</button>`;
const badge = (label, cls = "") =>
  `<span class="chip ${cls}">${esc(label)}</span>`;
const states = {
  ready: ["分析完成","good"],
  success: ["已完成", "good"],
  unsigned: ["未签名", "warn"],
  failed: ["失败", "bad"],
  running: ["进行中", "blue"],
  cancelled: ["已取消", ""],
  interrupted: ["已中断", "warn"],
};
const state = (r) => badge(...(states[r.state] || [r.stage, ""]));
const facts = (pairs) =>
  `<div class="facts">${pairs.map(([k, v]) => `<div><small>${esc(k)}</small><b>${esc(v || "未确定")}</b></div>`).join("")}</div>`;
const art = '<span class="hero-icon" aria-hidden="true"><span class="sheet back-sheet">'+icon("folder",33)+'</span><span class="sheet top-sheet">'+icon("box",42)+'</span><span class="upload-dot">'+icon("upload",19)+'</span></span>';
Object.assign(shapes,{home:"M3 10 12 3 21 10V21H3ZM9 21v-8h6v8",help:"M4 4h16v16H4ZM8 8h8M8 12h8M8 16h5",settings:"M4 7h16M4 17h16M8 4v6m8 4v6",shield:"M12 3 21 7v5c0 5-4 8-9 10-5-2-9-5-9-10V7z"});
function dock(){
 const pages=[["home",tr("工作台","Workspace"),"home"],["history",tr("历史","History"),"clock"],["guide",tr("指南","Guide"),"help"],["settings",tr("设置","Settings"),"settings"]];
 $("dock").setAttribute("aria-label",tr("主导航","Main navigation"));
 $("dock").innerHTML=pages.map(([a,l,i])=>btn(a,l,"nav-btn",i,'aria-label="'+l+'"')).join("");
}
function refreshPreferences(){
 document.documentElement.dataset.theme=localStorage.getItem("forge.theme")||"light";
 document.documentElement.dataset.glass=localStorage.getItem("forge.glass")||"glass";
 document.documentElement.lang=lang()==="en"?"en":"zh-CN";
 if(homeData)$("path").textContent=tr("输出目录 · ","Output folder · ")+homeData.output;
 document.title=tr("APK Forge · 本地构建","APK Forge · Local build");
 dock();
 document.querySelector(".quit").title=tr("退出本地服务","Exit local service");document.querySelector(".quit").setAttribute("aria-label",document.querySelector(".quit").title);
 document.querySelector(".local").innerHTML='<i></i>'+tr("本机运行","Local session");
}
function translated(){localize(main);}

function toast(msg) {
  $("toast").textContent = translate(msg);
  $("toast").hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => ($("toast").hidden = true), 5200);
}
async function api(name, body) {
  const res = await fetch("/api/" + name, {
    method: body ? "POST" : "GET",
    headers: { "X-Forge": token || "", "Content-Type": "application/json" },
    body: body ? JSON.stringify(body) : undefined,
  });
  if (!res.ok) throw Error((await res.json()).error || "请求失败");
  return name === "file" ? res.blob() : res.json();
}

function nav(page) {
  if(view!==page)$("workspace").scrollTop=0;
  view = page;
  clearTimeout(timer);
  document
    .querySelectorAll("nav button")
    .forEach((b) =>
      b.classList.toggle(
        "sel",
        b.dataset.action === (["history","guide","settings"].includes(page) ? page : "home"),
      ),
    );
  document.querySelectorAll("#dock button").forEach(b=>b.setAttribute("aria-current",b.classList.contains("sel")?"page":"false"));
}
function envCard(env, project = false) {
  const rows = [
    ["Java JDK", env.java ? "JDK " + env.java : "缺少 JDK", !!env.java],
    [
      "Android SDK",
      env.platforms.length ? "API " + env.platforms.join(" / ") : "未安装",
      env.platforms.length &&
        !env.missing.some((x) => x.startsWith("platforms;")),
    ],
    [
      "Build Tools",
      env.tools.join(" / ") || "未安装",
      env.tools.length &&
        !env.missing.some((x) => x.startsWith("build-tools;") || x.startsWith("ndk;") || x.startsWith("cmake;")),
    ],
    [
      "Gradle",
      env.gradle || (project ? "缺少匹配版本" : "按项目匹配"),
      env.gradle ? true : project ? false : null,
    ],
    ["可用空间", (env.free / 1024).toFixed(1) + " GiB", env.free > 512],
  ];
  return `<section class="card env"><div class="row title"><h2>构建环境</h2>${btn(project ? "reopen" : "home", "重新检测", "flat", "refresh")}</div>
 ${rows.map(([a, b, c]) => `<div class="row item"><span>${a}</span>${badge(b, c === null ? "" : c ? "good" : "warn")}</div>`).join("")}
 <div class="hint">${btn("probe", "检测依赖仓库连接", "flat")}<div id="network"></div></div>
 <details><summary>查看本机路径</summary><small>JDK · ${esc(env.jdk || "未找到")}<br>SDK · ${esc(env.sdk)}<br>Gradle · ${esc(env.launcher || "未匹配")}</small></details></section>`;
}
function historyRows(rows) {
  return rows.length
    ? `<div class="rows">${rows.map((r) => `<button class="history" data-action="report" data-id="${esc(r.id)}"><span class="row start"><span class="tile">${icon(r.mode?"box":"help", 22)}</span><strong data-raw>${esc(r.name)}</strong></span><span class="type">${esc(r.mode||tr("源码预检","Preflight"))}</span><span class="when">${esc(r.started.slice(0, 16).replace("T", " "))}</span><span class="duration">${time(r.elapsed)}</span>${state(r)}${icon("next")}</button>`).join("")}</div>`
    : `<div class="empty"><span class="tile">${icon("clock", 23)}</span><div><strong>还没有构建记录</strong><p>完成首次构建后，可在这里查看结果、下载 APK 或重新构建。</p></div></div>`;
}
async function home(page = "home") {
  nav(page);
  document.querySelectorAll("#dock button").forEach(b=>b.setAttribute("aria-current",b.classList.contains("sel")?"page":"false"));
  const data = (homeData = await api("home"));
  if(view!==page)return;
  $("version").textContent = "APK Forge  v" + data.version + "  ·  YOET";
  $("path").textContent = tr("输出目录 · ","Output folder · ") + data.output;
  const last = await api("status");
  if (view!==page) return;
  let resume = "";
  if (last && ["running", "ready"].includes(last.state))
    resume = `<div class="card row head"><strong>${esc(last.name)} · ${esc(last.stage)}</strong>${btn("resume", "返回任务", "primary")}</div>`;
  if (page === "history") {
    main.innerHTML = `<div class="head row"><h1>构建历史</h1>${btn("home", "导入新项目", "primary", "upload")}</div>${resume}<div class="card"><div class="row"><h2>${tr("最近 100 次任务","Last 100 tasks")}</h2>${btn("purge", "清理全部源码副本", "flat")}</div>${historyRows(data.history)}</div>`;
    translated();return;
  }
  main.innerHTML = `<div class="head"><h1>构建 Android 应用</h1><p>导入项目源码，自动识别工程结构并检查本机构建环境。</p></div>${resume}
 <div class="grid"><section class="card dropCard"><div class="drop" id="drop">${art}<h2>将源码包拖到这里</h2><p>ZIP、TAR.GZ、TAR · 最大 512 MiB</p>
 <div class="actions">${btn("archive", "选择源码包", "primary", "upload")}${btn("folder", "选择文件夹", "", "folder")}</div>
 <small>${icon("lock", 14)}源码仅导入本机，分析时不执行脚本</small></div>
 <div class="repairBar"><div class="row"><label for="repairMode">${tr("补齐缺失文件","Repair missing files")}</label>
 <select id="repairMode"><option value="off">${tr("关闭","Off")}</option><option value="rules">${tr("仅规则","Rules only")}</option><option value="05">Qwen 0.5B · 491 MB</option><option value="15">Qwen 1.5B · 1.12 GB</option></select></div>
 <p>${tr("仅改工作副本。选择模型后按需下载，本机推理。","Copy only. Selected models download on demand and run locally.")}</p>
 <button class="flat" data-action="remove-models">${tr("清除模型与下载残片","Clear models and partial downloads")}</button></div></section>${envCard(data.env)}</div>
 <section class="card"><div class="row"><h2>${tr("最近任务","Recent tasks")}</h2>${btn("history", "全部历史", "flat", "next")}</div>${historyRows(data.history.slice(0, 4))}</section>`;
  translated();
  const drop = $("drop");
  drop.ondragover = (e) => {
    e.preventDefault();
    drop.classList.add("over");
  };
  drop.ondragleave = () => drop.classList.remove("over");
  drop.ondrop = (e) => {
    e.preventDefault();
    drop.classList.remove("over");
    if (e.dataTransfer.files.length !== 1 || !e.dataTransfer.files[0].size)
      return toast("请拖入一个源码包，文件夹请通过按钮选择");
    upload(e.dataTransfer.files, false);
  };
}

async function upload(files, folder) {
  if (!files.length || busy) return;
  busy = true;
  try {
    const items = Array.from(files);
    let data = items[0],
      name = data.name;
    if (folder) {
      const entries = items.map((f) => [f.webkitRelativePath, f.size]);
      name = entries[0][0].split("/")[0];
      const manifest = new TextEncoder().encode(JSON.stringify(entries));
      const size = new DataView(new ArrayBuffer(4));
      size.setUint32(0, manifest.length);
      data = new Blob([size.buffer, manifest, ...items]);
    }
    if (data.size > 512 * 1024 ** 2) throw Error("源码大小超过 512 MiB");
    const repair=$("repairMode")?.value||"off";
    nav("upload");
    main.innerHTML = `<section class="card"><h2>导入到本机 · ${esc(name)}</h2><progress id="bytes" max="${data.size}" value="0"></progress><p id="nbytes"></p></section>`;
    translated();
    const result = await new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      xhr.open(
        "POST",
        "/api/import?kind=" +
          (folder ? "folder" : "archive") +
          "&name=" +
          encodeURIComponent(name)+"&repair="+repair,
      );
      xhr.setRequestHeader("X-Forge", token);
      xhr.responseType = "json";
      xhr.upload.onprogress = (e) => {
        if ($("bytes")) {
          $("bytes").value = e.loaded;
          $("nbytes").textContent = fmt(e.loaded) + " / " + fmt(data.size);
        }
      };
      xhr.onload = () =>
        xhr.status === 200
          ? resolve(xhr.response)
          : reject(Error(xhr.response?.error || "导入失败"));
      xhr.onerror = () => reject(Error("无法连接本地服务"));
      xhr.send(data);
    });
    show(result);
  } catch (e) {
    toast(e.message);
    await home();
  } finally {
    busy = false;
  }
}
function analysis(r) {
  const p = r.project,
    e = r.env,
    d = p.dependencies,
    apps = p.modules.filter((m) => m.application);
  const notes = (arr, style) =>
    arr.map((m) => `<div class="note ${style}">${esc(m)}</div>`).join("");
  const sdk = e.install.some(
    (x) => x.startsWith("platforms;") || x.startsWith("build-tools;") || x.startsWith("ndk;") || x.startsWith("cmake;"),
  );
  const install = e.install.length
    ? `<label><input type="checkbox" id="install">下载缺少的工具到私有目录 · ${esc(e.install.join("、"))}</label>${sdk ? '<label><input type="checkbox" id="license"> <span>我已阅读并同意 <a href="https://developer.android.com/studio/terms" target="_blank" rel="noopener noreferrer">Android SDK 许可协议</a></span></label>' : ""}`
    : "";
  const selector =
    apps.length > 1
      ? `<label>应用模块<select id="module"><option value="">全部应用</option>${apps.map((m) => `<option>${esc(m.module)}</option>`).join("")}</select></label>`
      : "";
  main.innerHTML = `<div class="head"><div class="heading"><h1 data-raw>${esc(p.name)}</h1>${badge(p.kind, "blue")}</div><p>项目分析 · ${esc(p.root || "未找到工程根目录")}</p></div>
 ${diagnosisCard(r.diagnosis)}
 ${r.repair?`<section class="card"><details open><summary>${tr("修复差异 · 构建前核对","Repair diff · Review before building")}</summary><pre data-raw class="patch">${esc(r.repair)}</pre></details>${btn("clean",tr("丢弃工作副本","Discard working copy"),"flat")}</section>`:""}
 <div class="grid"><section class="card"><h2>工程信息</h2>${notes(p.issues, "bad")}
 ${
   d
     ? facts([
         ["开发语言", p.languages.join(" / ")],
         ["Gradle", p.gradle],
         ["NDK", p.ndkVersion], ["CMake", p.cmakeVersion], ["Java toolchain", p.javaTarget],
         ["AGP", p.agp],
         ["最低 JDK", e.required],
         ["Kotlin 插件", p.kotlin || "未检测到"],
         ["模块数量", String(p.modules.length)],
         ["Wrapper 配置", p.wrapper ? "已找到" : "未找到"],
         ["原生工具", p.native.join(" / ") || "未发现要求"],
       ])
     : ""
 }
 ${p.modules.map((m) => `<div class="rule"><div class="row"><b>${esc(m.module)} · ${esc(m.dsl)}</b>${m.application ? badge("应用模块", "good") : badge("非应用")}</div><p>compileSdk ${esc(m.compile || "?")}　minSdk ${esc(m.min || "?")}　targetSdk ${esc(m.target || "?")}</p></div>`).join("")}
 ${d ? `<details class="rule"><summary>依赖声明 · ${d.declarations.length} 条 / 版本目录 ${d.catalog} ${tr("项","entries")}</summary><p>${esc(d.repositories.join("、") || "未识别仓库")}。实际依赖图在构建时解析。</p>${d.declarations.map((v) => `<div><code>${esc(v)}</code></div>`).join("")}</details>` : ""}
 ${notes(p.warnings, "warn")}${p.localProperties ? '<div class="note blue">原件保留。工作副本会移除 local.properties 的 sdk.dir 行，使用本机选定的 SDK。</div>' : ""}</section>${envCard(e, true)}</div>
 ${preflightCard(r)}
 <section class="card">${
   p.issues.length
     ? `<div class="actions">${btn("home", "导入其他项目", "primary")}${btn("clean", "清理源码副本")}</div>`
     : `<h2>构建选项</h2>
 <div class="choices"><label>${tr("构建产物","Output")}<select id="format"><option>APK</option><option>AAB</option></select></label><label>构建类型<select id="mode"><option>Debug</option><option>Release</option></select></label>${selector}<label>${tr("渠道名（可选）","Flavor (optional)")}<input id="flavor" placeholder="freeChina" maxlength="64"></label><label><input id="offline" type="checkbox">Gradle 离线模式</label></div>
 <p id="release"></p>${notes(e.errors, "warn")}${notes(e.warnings, "warn")}${install}
 <div class="note warn">Gradle 脚本拥有当前用户的文件和网络权限。工作副本不提供系统沙箱。陌生源码请在隔离虚拟机中处理，离线选项也无法阻止脚本自行联网。</div>
 <label><input type="checkbox" id="trusted">我信任这份源码，允许在本机执行构建脚本</label>
 <div class="actions buildbar">${btn("build", "开始构建", "primary", "play", "disabled")}${btn("clean", "清理源码副本", "flat")}</div>`
 }</section>`;
  if ($("trusted")) {
    const update = () => {
      const install = $("install"),
        offline = $("offline").checked;
      if (install) {
        install.disabled = offline;
        if (offline) install.checked = false;
      }
      if ($("license")) $("license").disabled = !install.checked;
      $("release").textContent =
        $("mode").value === "Release"
          ? "使用项目已有签名配置。未签名产物不能直接安装，签名通过也不代表已取得上架资格。"
          : "";
      const ready =
        $("trusted").checked &&
        (!e.errors.length ||
          (install?.checked && (!sdk || $("license").checked)));
      const action = main.querySelector('[data-action="build"]');
      action.disabled = !ready;
      action.innerHTML = icon("play") + tr(install?.checked ? "准备环境并构建" : "开始构建",install?.checked?"Prepare and build":"Build");
      localize(main);
    };
    main.querySelectorAll("input,select").forEach((n) => (n.onchange = update));
    update();
  }
  translated();
}
function progress(r) {
  if (!$("stage") || $("stage").dataset.id !== r.id) {
    main.innerHTML = `<div class="head row"><h1 data-raw>${esc(r.name)}</h1>${btn("cancel", "取消任务", "danger", "stop")}</div><div class="card">
 <div class="row"><h2 id="stage" data-id="${esc(r.id)}"></h2><strong id="elapsed"></strong></div><div id="steps" class="steps"></div><div id="current"></div><div id="download"></div><h3 class="gap">实时日志</h3><pre id="log" class="log"></pre></div>`;
  }
  $("stage").textContent = translate(r.stage);
  $("elapsed").textContent = time(r.elapsed);
  $("steps").innerHTML = r.steps
    .map((s, i) =>
      badge(
        lang()==="en"?translate(s.name):s.name.replace(/^正在/, ""),
        i === r.steps.length - 1 ? "blue" : "good",
      ),
    )
    .join("");
  $("current").textContent = r.total
    ? `已观察到 ${r.tasks} / ${r.total} 个 Gradle 任务　${r.current}`
    : r.current||"";
  const d = r.download;
  $("download").innerHTML = d?.part
    ? `<p>${esc(d.part)} · ${fmt(d.done)}${d.total ? " / " + fmt(d.total) : ""}</p>${d.total ? `<progress value="${d.done}" max="${d.total}"></progress>` : ""}`
    : "";
  const log = $("log"),
    bottom = log.scrollHeight - log.scrollTop - log.clientHeight < 32;
  log.textContent = r.lines.join("\n");
  if (bottom) log.scrollTop = log.scrollHeight;
  translated();
  timer = setTimeout(async () => {
    try {
      const next = await api("status");
      if (view === "job") show(next);
    } catch (e) {
      toast(e.message);
    }
  }, 650);
}
const saveBtn = (file, label, style = "") =>
  btn("file", label, style, "download", 'data-file="' + esc(file) + '"');
function diagnosisCard(err) {
  if (!err) return "";
  const section = document.createElement("section");
  section.className = "card";
  section.dataset.raw = "";
  const add = (tag, text) => {
    const item = document.createElement(tag);
    item.textContent = text;
    section.append(item);
  };
  if (!err.code) {
    add("h2", err.category + " · " + err.title);
    add("p", err.fix);
  } else {
    add("h2", tr("哪里出了问题", "What went wrong"));
    add("p", tr(err.title, err.titleEn));
    const refs = [];
    if (err.location) refs.push(err.location);
    if (err.logLine) refs.push(tr("构建日志第 " + err.logLine + " 行", "build.log line " + err.logLine));
    if (err.count > 1) refs.push(tr("同一条出现 " + err.count + " 次", err.count + " occurrences"));
    if (refs.length) add("code", refs.join(" · "));
    add("p", tr("建议先做 · " + err.fix, "Try this · " + err.fixEn));
    section.insertAdjacentHTML("beforeend", btn("copy-diagnosis", tr("复制脱敏诊断", "Copy safe summary")));
  }
  if (err.detail) add("pre", err.detail);
  return section.outerHTML;
}
function result(r) {
  const err = r.diagnosis;
  const tools = r.id
    ? `${saveBtn("build.log", "完整日志")}${saveBtn("report.json", "构建报告")}${btn("open", "输出目录", "", "folder")}`
    : "";
  main.innerHTML = `<div class="head"><div class="heading"><h1 data-raw>${esc(r.name)}</h1>${state(r)}</div><p>${esc(r.mode)} · ${esc(r.stage)} · 耗时 ${time(r.elapsed)}</p></div>
 ${diagnosisCard(err)}
 ${r.artifacts
   .map(
     (
       a,
     ) => `<section class="card result ${a.signed ? "" : "unsigned"}"><div class="row"><h2>${esc(a.file)}</h2>${saveBtn(a.file, a.file.endsWith(".aab") ? tr("保存 AAB","Save AAB") : "保存 APK", "primary")}</div>
 <p>${esc(a.package)} · ${esc(a.module)}</p>
 ${facts([
   ["文件大小", fmt(a.size)],
   ["Version Name", a.versionName],
   ["Version Code", a.versionCode],
   ["Min SDK", a.min],
   ["Target SDK", a.target],
   ["架构", a.abis.join(", ") || "无原生库"],
 ])}
 ${badge(a.signature, a.signed ? "good" : "warn")}<p>SHA-256　<code>${esc(a.sha256)}</code></p></section>`,
   )
   .join("")}
 ${r.preflight ? preflightCard(r) : ""}
 <section class="card"><div class="actions">${r.mode && r.retained !== false ? btn("reopen", "重新构建", "primary", "refresh") : btn("home", "导入新项目", "primary", "upload")}${tools}${r.mode && r.retained !== false ? btn("clean", "清理源码副本", "flat") : ""}</div>
 ${r.retained === false ? "<p>导入副本已清理，历史产物仍可下载。</p>" : ""}
 ${r.lines ? `<details class="gap"><summary>查看最近日志</summary><pre>${esc(r.lines.join("\n"))}</pre></details>` : ""}</section>`;
  translated();
}
function show(r) {
  if (!r) return home();
  if(r.state==="ready"&&r.retained===false){r={...r,state:"interrupted",stage:tr("源码副本已清理","Source copy removed")};}
  nav("job");
  if(active?.id!==r.id||active?.state!==r.state)$("workspace").scrollTop=0;
  active = r;
  if (r.state === "ready") analysis(r);
  else if (r.state === "running") progress(r);
  else result(r);
}
async function handle(b) {
  const action = b.dataset.action;
  switch (action) {
    case "copy-diagnosis": {
      const err = active?.diagnosis;
      if (!err?.shareZh) return;
      const text = tr(err.shareZh, err.shareEn);
      try {
        await navigator.clipboard.writeText(text);
        toast(tr("已复制，不含源码、文件名或原始日志", "Copied without source, file names or raw logs"));
      } catch {
        window.prompt(tr("请手动复制脱敏诊断", "Copy this safe summary"), text);
      }
      return;
    }
    case "home":
    case "history":
      return home(action);
    case "remove-models":
      if(confirm(tr("删除本机模型及未完成的模型下载？","Remove downloaded models and partial files?"))){await api("remove-models",{});toast(tr("模型缓存已清除","Model cache cleared"));}
      return;
    case "guide": return guidePage();
    case "settings": return settingsPage();
    case "legal": return guidePage("legal");
    case "archive":
    case "folder":
      $(action).click();
      break;
    case "resume":
      show(await api("status"));
      break;
    case "build":
    case "reopen": {
      const opts =
        action === "build"
          ? {
              mode: $("mode").value,
              format: $("format").value,
              flavor: $("flavor").value.trim(),
              offline: $("offline").checked,
              install: !!$("install")?.checked,
              acceptSDK: !!$("license")?.checked,
              module: $("module")?.value || "",
              trusted: $("trusted").checked,
              repairDigest: active.repairDigest,
            }
          : {};
      show(await api(action, { id: active.source, ...opts }));
      break;
    }
    case "cancel":
      await api("cancel", { id: active.id });
      toast("已请求停止任务");
      break;
    case "report": {
      const r = await api("report", { id: b.dataset.id });
      show(r.state === "running" ? await api("status") : r);
      break;
    }
    case "open":
      await api("open", { id: active.id });
      break;
    case "clean":
      if (
        confirm(translate("移除这份导入的本机副本？所有历史 APK 和报告都会保留，重新构建需要再次导入。"))
      ) {
        await api("clean", { id: active.source });
        await home();
      }
      break;
    case "file": {
      const file = b.dataset.file,
        blob = await api("file", { id: active.id, file });
      const a = document.createElement("a");
      a.href = URL.createObjectURL(blob);
      a.download = file;
      a.click();
      setTimeout(() => URL.revokeObjectURL(a.href), 30000);
      break;
    }
    case "probe": {
      const el = $("network");
      el.textContent = "正在检测官方仓库…";
      const res = await api("probe", {});
      el.innerHTML = Object.entries(res)
        .map(([k, v]) => `<p>${esc(k)} · ${esc(v)}</p>`)
        .join("");
      localize(el);
      break;
    }
    case "purge":
      if (
        confirm(translate("清理全部已导入的源码副本？可保留 APK、报告和日志。之后需要重新导入才能构建。"))
      ) {
        await api("purge", { confirm: true });
        await home("history");
        toast("已清理全部导入副本");
      }
      break;
    case "quit":
      if (confirm(translate("退出本地服务？下次使用请重新运行启动器。"))) {
        await api("exit", {});
        clearTimeout(timer);
        document.body.innerHTML =
          '<main class="wrap"><h1>本地服务已关闭</h1><p>可以关闭本页。</p></main>';
      }
      break;
  }
}
document.addEventListener("click", async (e) => {
  const b = e.target.closest("button[data-action]");
  if (!b || b.disabled) return;
  b.disabled = true;
  try {
    await handle(b);
  } catch (err) {
    toast(err.message);
  } finally {
    b.disabled = false;
  }
});
for (const id of ["archive", "folder"])
  $(id).onchange = (e) => {
    upload(e.target.files, id === "folder");
    e.target.value = "";
  };
for (const type of ["dragover", "drop"])
  document.addEventListener(type, (e) => e.preventDefault());
let saveDisplay = Promise.resolve();
async function startWorkspace() {
  const display=await api("display");
  for (const [key,value] of Object.entries(display)) localStorage.setItem("forge."+key,value);
  refreshPreferences();
  await home();
}
startWorkspace().catch(e=>toast(e.message));

function preflightDetail(s){
 const m={"Local tool launch failed":"本机工具启动失败","APK validation and signature":"检查产物与签名","APK signature verified":"APK 验签通过","Unsigned APK":"APK 未签名","Validated working copy":"归档检查后创建的工作副本","Static compatibility check":"静态版本检查","Resolved by the trusted Gradle task graph":"由可信 Gradle 任务图解析","Compiler and runtime execution require a real build":"需实际构建验证编译与执行","Actual Gradle build completed":"真实 Gradle 构建已完成","Trusted local tool executables launched":"已启动本机可信工具","Local tool launch not yet tested":"本机工具尚未启动测试"};
 return lang()==="zh"?(m[s]||s):translate(s);
}
function preflightCard(r) {
 const p=r.preflight;
 if(!p)return "";
 const labels={verification:tr("APK 验签","APK signature"),archive:tr("归档校验","Archive validation"),project:tr("工程解析","Project parsing"),jdk:"JDK",gradle:"Gradle",sdk:"SDK Platform",build_tools:"Build Tools",space:tr("存储空间","Storage"),compatibility:tr("版本兼容检查","Version compatibility"),dependencies:tr("依赖解析","Dependency resolution"),runtime:tr("工具启动","Tool launch"),execution:tr("实际编译","Compiler execution")};
 const status={failed:tr("失败","Failed"),unsigned:tr("未签名","Unsigned"),pass:tr("通过","Pass"),missing:tr("缺失 / 阻断","Missing / blocked"),pending:tr("待实测","Pending verification")};
 const issues=p.checks.filter(c=>c.state==="failed"||c.state==="missing"||c.state==="unsigned");
 const pending=p.checks.filter(c=>c.state==="pending");
 const ok=p.checks.filter(c=>c.state==="pass");
 const ordered=[...issues,...pending,...ok];
 const heading=r.mode?tr("构建验证报告","Build verification report"):tr("源码测试报告","Source preflight report");
 const hint=issues.length?tr("请先处理下列异常，再重新检测。","Resolve the flagged checks, then retest."):
   pending.length?tr("文件与版本检查已完成。待实测项需在可信构建中确认。","Files and versions checked. A trusted build is required for pending items."):
   tr("已完成本次构建检查。兼容性仅适用于当前样例和环境。","Checks complete for this sample and environment.");
 return `<section class="card preflight">
   <div class="row"><h2>${heading}</h2>${saveBtn("report.json",tr("导出 JSON","Export JSON"))}</div>
   <div class="counts">${badge(tr("通过 ","Passed ")+ok.length,"good")}${badge(tr("待实测 ","Pending ")+pending.length,"warn")}${badge(tr("异常 ","Issues ")+issues.length,issues.length?"bad":"")}</div>
   <p>${hint}</p>
   <div class="checkgrid">${ordered.map(c=>'<div class="row item"><span>'+esc(labels[c.key]||c.key)+'<small class="checkdetail">'+esc(preflightDetail(c.detail))+'</small></span>'+badge(status[c.state]||c.state,c.state==="pass"?"good":c.state==="pending"?"warn":"bad")+'</div>').join("")}</div>
   ${r.sourceSHA256?'<details class="digest"><summary>'+tr("源码包 SHA-256","Source SHA-256")+'</summary><code>'+esc(r.sourceSHA256)+'</code></details>':""}</section>`;

}
function guidePage(tab="guide"){
 nav("guide");
 main.innerHTML='<div class="head"><h1>'+tr("帮助与合规","Help & compliance")+'</h1></div><section class="card docs"><div class="actions">'+btn("guide",tr("使用与兼容","Usage & compatibility"))+btn("legal",tr("法律与隐私","Legal & privacy"))+'</div>'+guideContent(tab)+'</section>';
}
function settingsPage(){
 nav("settings");
 main.innerHTML='<div class="head"><h1>'+tr("设置","Settings")+'</h1><p>'+tr("布局和显示偏好保存在本机。","Display preferences are stored locally.")+'</p></div><section class="card settings"><div class="row"><div><h2>'+tr("主题","Theme")+'</h2><p>'+tr("立即应用于整个界面","Applies to the whole interface")+'</p></div><select id="theme"><option value="light">'+tr("白色","Light")+'</option><option value="dark">'+tr("黑色","Dark")+'</option><option value="system">'+tr("跟随系统","System")+'</option></select></div><div class="row rule"><div><h2>'+tr("语言","Language")+'</h2></div><select id="language"><option value="zh">简体中文</option><option value="en">English</option></select></div><div class="row rule"><div><h2>'+tr("底部导航","Bottom navigation")+'</h2><p>'+tr("静态磨砂模糊与高光。关闭模糊可降低 GPU 开销。","Static frosted blur and highlight. Disable blur to reduce GPU work.")+'</p></div><select id="glass"><option value="glass">'+tr("液态玻璃","Liquid glass")+'</option><option value="solid">'+tr("低功耗实色","Solid / low power")+'</option></select></div></section>';
 for(const [id,key,def] of [["theme","theme","light"],["language","lang","zh"],["glass","glass","glass"]]){
  $(id).setAttribute("aria-label",$(id).closest(".row").querySelector("h2").textContent);$(id).value=localStorage.getItem("forge."+key)||def;
  $(id).onchange=()=>{
    localStorage.setItem("forge."+key,$(id).value);
    refreshPreferences();
    settingsPage();
    $(id).focus({preventScroll:true});
    const payload={theme:$("theme").value,lang:$("language").value,glass:$("glass").value};
    saveDisplay=saveDisplay.then(()=>api("display",payload)).catch(e=>toast(e.message));
  };
 }
}
