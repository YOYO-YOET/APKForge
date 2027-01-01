package com.yoet.apkforge.mobile;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class MainActivity extends Activity {
  static final java.util.concurrent.ExecutorService fileQueue =
      java.util.concurrent.Executors.newSingleThreadExecutor();
  int BG, SURFACE, SURFACE_2, FG, MUTED, ACCENT, BLUE, LINE, DANGER;
  boolean en, dark;
  private Button report, retest;
  private ForgePager pager;
  private final ScrollView[] pages = new ScrollView[4];
  private LinearLayout[] panels = new LinearLayout[4];
  private LiquidRail dock;
  private final Runnable refreshDisplay = this::recreate;
  private TextView selection;
  private Job lastRendered, renderedJob;
  private boolean lastFinished, launchPending;

  String tr(String zh, String eng) {
    return en ? eng : zh;
  }

  private String t(String s) {
    return Words.text(en, s);
  }

  private void palette() {
    android.content.res.Configuration config = getResources().getConfiguration();
    dark =
        DisplayPolicy.dark(
            getPreferences(0).getString("appearance", "system"),
            (config.uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES);
    en =
        DisplayPolicy.english(
            getPreferences(0).getString("language", "system"),
            config.getLocales().get(0).getLanguage());
    BG = dark ? 0xff0e181c : 0xffeff5f4;
    SURFACE = dark ? 0xff19262b : 0xffffffff;
    SURFACE_2 = dark ? 0xff203b3d : 0xffe2f5f0;
    FG = dark ? 0xfff3fbfa : 0xff132526;
    MUTED = dark ? 0xffb0c4c8 : 0xff506467;
    ACCENT = dark ? 0xff89ead5 : 0xff007563;
    BLUE = ACCENT;
    LINE = dark ? 0xff304249 : 0xffdbe7e6;
    DANGER = dark ? 0xffffb6b9 : 0xffa32931;
  }

  private Button copyDiagnosis;
  private TextView stage, detail, logs, sdkText, progress, summary, clock;
  private ScrollView console;
  private Button saveApk, saveLog, cancel, again;
  private final List<View> idle = new ArrayList<>();
  private final Handler ui = new Handler(Looper.getMainLooper());
  private CheckBox offline;
  private Switch ai, rules;
  private Button fix, options;
  private LinearLayout repairPanel;
  private void setExpanded(boolean expanded){
    repairPanel.setVisibility(expanded?View.VISIBLE:View.GONE);
    options.setText(expanded?tr("收起构建设置","Hide build settings"):
        tr("构建设置与资源补齐","Build settings and repair"));
    options.setCompoundDrawablesWithIntrinsicBounds(0,0,expanded?0:R.drawable.ic_next,0);
  }

  private void safeRepair(){
    if(strategyId()==2)strategy.setSelection(0);
    ai.setChecked(false);
    rules.setChecked(true);
    clearProposal();
    testSource();
  }
  private Spinner strategy;
  private EditText flavor;
  private int strategyId(){return Math.max(0,strategy.getSelectedItemPosition());}
  private Button signOutput;
  private File signingInput;
  private String signingDigest;
  void pickSigningKey(){
    Job done=ForgeService.latest;
    if(done==null || !done.finished || !done.unsigned || done.bundle())return;
    signingInput=done.apk;
    signingDigest=done.unsignedDigest;
    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),109);
  }

  void signRelease(Uri uri){
    File apk=signingInput;
    String digest=signingDigest;
    signingInput=null; signingDigest=null;
    if(apk==null||!new HistoryStore(ForgeService.history(this)).allowed(apk))return;
    LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);
    fields.setPadding(dp(22),dp(8),dp(22),0);
    EditText alias=new EditText(this),pw=new EditText(this);
    alias.setHint(tr("别名（单个密钥可留空）","Alias (optional for one key)"));
    pw.setHint(tr("密钥库和密钥共用的密码","Store and key password"));
    pw.setInputType(129);
    pw.setSaveEnabled(false);pw.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
    fields.addView(alias);fields.addView(pw);
    new AlertDialog.Builder(this).setTitle(tr("签署 Release APK","Sign Release APK"))
      .setMessage(apk.getName()+tr("\n只签署已审查的产物。PKCS12 和密码不写入工程。","\nSign only reviewed outputs. Credentials stay outside the project."))
      .setView(fields).setNegativeButton(t("取消"),null).setPositiveButton(tr("签名并验签","Sign and verify"),(d,w)->{
        char[] secret=new char[pw.length()];pw.getText().getChars(0,pw.length(),secret,0);pw.setText("");
        String name=alias.getText().toString().trim();
        fileQueue.execute(()->{
          File temp=null, snapshot=null;
          try(InputStream stream=getContentResolver().openInputStream(uri)){
            if(stream==null)throw new IOException();
            temp=File.createTempFile("sign", ".tmp",apk.getParentFile());
            snapshot=File.createTempFile("reviewed", ".apk",getCacheDir());
            Files.copy(apk.toPath(),snapshot.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            if(!Fileset.hash(snapshot).equals(digest)){
              ui.post(()->toast(tr("产物已变化，请重新构建","Output changed. Rebuild before signing.")));
              return;
            }
            String cert=ReleaseKey.sign(stream,secret,name,snapshot,temp);
            String hash=Fileset.hash(temp);
            File result=new File(apk.getParentFile(),"signed-"+hash.substring(0,12)+".apk");
            Fileset.move(temp,result);
            ui.post(()->new AlertDialog.Builder(this).setTitle(tr("签名通过","Signature verified"))
              .setMessage("SHA-256\n"+hash+"\n\nCertificate SHA-256\n"+cert)
              .setPositiveButton(tr("导出","Export"),(x,y)->save(result)).setNegativeButton(tr("关闭","Close"),null).show());
          }catch(Exception ex){
            ui.post(()->toast(tr("签名失败，请检查密钥、别名和密码","Signing failed. Check key, alias and password.")));
          }finally{Arrays.fill(secret,(char)0);if(temp!=null)temp.delete();if(snapshot!=null)snapshot.delete();}
        });
      }).show();
  }
  private Spinner outputMode;
  private static final String[] TASKS={"assembleDebug","bundleDebug","assembleRelease","bundleRelease"};
  String target(){return TASKS[Math.max(0,outputMode.getSelectedItemPosition())];}
  private Button review;

  int modelIndex() {
    return getPreferences(0).getInt("model", 0);
  }

  void clearProposal() {
    ForgeService.resetRepair();
    lastFinished = false;
    render();
  }

  void modelAction(String action, int idx) {
    Intent intent = new Intent(this, ForgeService.class).setAction(action).putExtra("model", idx);
    launch(intent);
  }

  void models() {
    ModelStore store = new ModelStore(ForgeService.root(this));
    String[] items = new String[4];
    for (int i = 0; i < 3; i++)
      items[i] =
          (modelIndex() == i ? "✓  " : "")
              + ModelStore.names[i]
              + (i < 2 ? "  Q4_K_M" : "")
              + "\n"
              + (store.model(i).exists()
                  ? tr("已保存 ", "Stored ") + store.model(i).length() + " B"
                  : i < 2
                      ? store.part(i).length() + " / " + ModelStore.size[i] + " B"
                      : tr("导入可信 GGUF v3", "Import trusted GGUF v3"));
    items[3] = tr("清除依赖缓存与工具下载残片", "Clear dependency cache and partial tools");
    new AlertDialog.Builder(this)
        .setTitle(tr("本地模型", "Local models"))
        .setItems(
            items,
            (d, k) -> {
              if (k == 3) {
                new AlertDialog.Builder(this)
                    .setMessage(
                        tr(
                            "下次联网构建可能需要重新下载依赖。",
                            "The next online build may need to download dependencies again."))
                    .setPositiveButton(tr("清理", "Clear"), (u, w) -> modelAction("ai-clean", 0))
                    .setNegativeButton(t("取消"), null)
                    .show();
                return;
              }
              new AlertDialog.Builder(this)
                  .setTitle(ModelStore.names[k])
                  .setMessage(
                      k == 2
                          ? tr(
                              "仅导入可信 ChatML 模型，最大 2 GiB。自行核对来源和许可证。",
                              "Trusted ChatML GGUF only, up to 2 GiB. Check provenance and"
                                  + " license.")
                          : "Qwen · Apache 2.0 · huggingface.co\n"
                              + ModelStore.size[k]
                              + " B\nSHA-256\n"
                              + ModelStore.hash[k])
                  .setPositiveButton(
                      k == 2
                          ? tr("导入", "Import")
                          : store.model(k).exists()
                              ? tr("选用", "Select")
                              : tr("下载 / 续传", "Download / resume"),
                      (u, w) -> {
                        getPreferences(0).edit().putInt("model", k).apply();
                        clearProposal();
                        if (k == 2)
                          startActivityForResult(
                              new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                  .setType("*/*")
                                  .addCategory(Intent.CATEGORY_OPENABLE),
                              107);
                        else if (!store.model(k).exists()) modelAction("ai-fetch", k);
                      })
                  .setNeutralButton(
                      tr("删除", "Delete"),
                      (u, w) ->
                          new AlertDialog.Builder(this)
                              .setMessage(tr("删除模型和未完成的下载？", "Delete model and partial download?"))
                              .setPositiveButton(
                                  tr("删除", "Delete"),
                                  (z, v) -> {
                                    clearProposal();
                                    modelAction("ai-delete", k);
                                  })
                              .setNegativeButton(t("取消"), null)
                              .show())
                  .setNegativeButton(
                      k == 2 && store.model(k).exists() ? tr("选用", "Select") : t("取消"),
                      (u, w) -> {
                        if (k == 2 && store.model(k).exists()) {
                          getPreferences(0).edit().putInt("model", k).apply();
                          clearProposal();
                        }
                      })
                  .show();
            })
        .setNegativeButton(t("取消"), null)
        .show();
  }

  void review() {
    Repair r = ForgeService.proposal;
    if (r == null) return;
    new AlertDialog.Builder(this)
        .setTitle(tr("修复差异", "Repair diff"))
        .setMessage(r.preview())
        .setNeutralButton(
            tr("回滚并重检", "Discard and retest"),
            (u, w) -> {
              ai.setChecked(false);
              rules.setChecked(false);
              clearProposal();
              testSource();
            })
        .setPositiveButton(tr("关闭", "Close"), null)
        .show();
  }

  private String shown = "", pendingExport;
  private Uri source;
  private int sample = -1;
  private boolean launching;
  private final Runnable poll =
      new Runnable() {
        public void run() {
          render();
          ui.postDelayed(this, 550);
        }
      };

  int dp(float v) {
    return Math.round(getResources().getDisplayMetrics().density * v);
  }

  @Override
  public void onCreate(Bundle b) {
    palette();
    setTheme(
        dark
            ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
    super.onCreate(b);
    getWindow().setStatusBarColor(BG);
    getWindow().setNavigationBarColor(BG);
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            dark
                ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    SharedPreferences startup = getPreferences(0);
    EntryPolicy.Screen entry =
        EntryPolicy.next(startup.getInt("legalRevision", 0), startup.getInt("releaseSeen", 0));
    if (entry != EntryPolicy.Screen.HOME) {
      setContentView(new Welcome(this, entry == EntryPolicy.Screen.RISKS, null).build());
      return;
    }
    pager = new ForgePager(this);
    LinearLayout brand = new LinearLayout(this);
    brand.setGravity(Gravity.CENTER_VERTICAL);
    ImageView mark = new ImageView(this);
    mark.setImageResource(com.yoet.apkforge.mobile.R.drawable.ic_launcher);
    mark.setContentDescription("APK Forge");
    brand.addView(mark, new LinearLayout.LayoutParams(dp(52), dp(52)));
    LinearLayout brandCopy = new LinearLayout(this);
    brandCopy.setOrientation(LinearLayout.VERTICAL);
    brandCopy.setPadding(dp(11), 0, 0, 0);
    TextView brandName =
        label("APK Forge", getResources().getConfiguration().screenWidthDp < 360 ? 17 : 21, FG);
    brandName.setTypeface(null, Typeface.BOLD);
    brandCopy.addView(brandName);
    brandCopy.addView(label("YOET   /   0.9.4", 11, MUTED));
    brand.addView(brandCopy, new LinearLayout.LayoutParams(0, -2, 1));
    brand.addView(iconButton(R.drawable.ic_bell, tr("查看公告", "Announcements"), this::news));
    ImageButton recent =
        iconButton(R.drawable.ic_history, tr("历史产物与日志", "History and logs"), this::history);
    idle.add(recent);
    brand.addView(recent);
    brand.setPadding(dp(18), dp(10), dp(18), dp(4));
    for (int n = 0; n < panels.length; n++) {
      panels[n] = new LinearLayout(this);
      panels[n].setOrientation(LinearLayout.VERTICAL);
      panels[n].setPadding(dp(18), 0, dp(18), dp(14));
      ScrollView page = pages[n] = new ScrollView(this);
      page.setFillViewport(true);
      page.setVerticalScrollBarEnabled(false);
      page.setFocusableInTouchMode(true);
      page.addView(panels[n]);
      pager.addView(page, new FrameLayout.LayoutParams(-1, -1));
    }
    section(
        panels[0],
        tr("导入项目", "Import project"),
        tr("先检查源码和工具，再由你确认构建。", "Check the project and tools before authorizing a build."));
    if (b != null) {
      pendingExport = b.getString("export");
      sample = b.getInt("sample", -1);
      if (b.getString("source") != null) source = Uri.parse(b.getString("source"));
    }
    LinearLayout hero = card(panels[0], dp(32), SURFACE);
    ImageView upload = new ImageView(this);
    upload.setImageResource(R.drawable.ic_import);
    upload.setColorFilter(ACCENT);
    upload.setPadding(dp(16), dp(16), dp(16), dp(16));
    upload.setBackground(round(SURFACE_2, dp(40)));
    LinearLayout.LayoutParams iconSize = new LinearLayout.LayoutParams(dp(68), dp(68));
    iconSize.gravity = Gravity.CENTER_HORIZONTAL;
    iconSize.topMargin = dp(10);
    hero.addView(upload, iconSize);
    selection = label("", 15, FG);
    selection.setGravity(Gravity.CENTER);
    selection.setTypeface(null, Typeface.BOLD);
    selection.setPadding(0, dp(14), 0, dp(4));
    selection.setText(
        source != null
            ? name(source)
            : sample >= 0
                ? ForgeService.EXAMPLES[sample] + ".zip"
                : tr("选择 Android 源码包", "Choose Android source"));
    hero.addView(selection);
    TextView limit =
        label(
            tr("ZIP 最大 192 MiB · 解压后 384 MiB", "ZIP up to 192 MiB · 384 MiB extracted"), 12, MUTED);
    limit.setGravity(Gravity.CENTER);
    hero.addView(limit);
    addGap(hero, 18);
    hero.addView(idleButton("选择源码 ZIP 并测试", true, () -> pick(102)));
    addGap(hero, 8);
    hero.addView(idleButton("内置测试工程", false, this::examples));
    rule(hero);
    LinearLayout specs = hero;
    addGap(specs, 12);
    LinearLayout facts = row(specs);
    half(facts, metric("本地引擎", "Gradle"));
    half(facts, metric("工具链", "JDK 17 / 21"));
    half(facts, metric("输出类型", "APK / AAB"));
    addGap(specs, 10);
    specs.addView(
        label(
            tr(
                "支持原生 Gradle 工程，也可识别带 Android 清单的 Java 或 Kotlin 源码目录。",
                "Native Gradle projects and Java or Kotlin sources with an Android manifest."),
            13,
            MUTED));
    specs.addView(
        actionButton(
            tr("查看兼容性矩阵", "View compatibility matrix"), false, () -> document("USER-GUIDE")));
    section(
        panels[1],
        tr("任务与报告", "Task & report"),
        tr("预检不会执行源码中的脚本。", "Preflight runs no project scripts."));
    LinearLayout results = card(panels[1], dp(28), SURFACE);
    LinearLayout line = row(results);
    stage = label("", 15, ACCENT);
    stage.setTypeface(null, Typeface.BOLD);
    line.addView(stage, new LinearLayout.LayoutParams(0, -2, 1));
    clock = label("", 12, MUTED);
    line.addView(clock);
    detail = label("", 13, FG);
    results.addView(detail);
    progress = label("", 12, BLUE);
    results.addView(progress);
    repairPanel = new LinearLayout(this);
    repairPanel.setOrientation(LinearLayout.VERTICAL);
    repairPanel.setPadding(dp(16), dp(6), dp(16), dp(8));
    repairPanel.setBackground(round(SURFACE_2, dp(20)));
    addGap(results, 10);
    again = idleButton("准备并构建", true, this::build);
    results.addView(again);
    retest = idleButton("重新测试", false, this::testSource);
    results.addView(retest);
    fix = idleButton(tr("安全修复并预览", "Preview safe fixes"), false, this::safeRepair);
    results.addView(fix);
    review = idleButton(tr("查看修复差异或回滚", "Review or discard changes"), false, this::review);
    results.addView(review);
    options=actionButton("",false,()->setExpanded(repairPanel.getVisibility()!=View.VISIBLE));
    results.addView(options);
    results.addView(repairPanel);
    setExpanded(b!=null && b.getBoolean("expanded"));
    addGap(results, 6);
    rules=new Switch(this);
    rules.setText(tr("规则补齐 · 仅在副本中添加", "Safe repair in a copy"));
    rules.setTextColor(FG);
    rules.setMinHeight(dp(48));
    rules.setChecked(b!=null && b.getBoolean("rules"));
    idle.add(rules);
    repairPanel.addView(rules);
    ai = new Switch(this);
    ai.setText(tr("使用本地 AI 辅助", "Assist with local AI"));
    ai.setTextColor(FG);
    ai.setMinHeight(dp(48));
    ai.setChecked(b!=null && b.getBoolean("modelEnabled"));
    rules.setOnCheckedChangeListener((v,on)->{
      if(on && strategyId()==2)strategy.setSelection(0);
      if(!on)ai.setChecked(false);
      clearProposal();
    });
    idle.add(ai);
    repairPanel.addView(ai);
    ai.setOnCheckedChangeListener(
        (v, on) -> {
          if(on && strategyId()==2)strategy.setSelection(0);
          if(on)rules.setChecked(true);
          clearProposal();
        });
    repairPanel.addView(
        label(
            tr(
                "开启后重新测试。模型按需下载，未安装时仅用规则。",
                "Retest after enabling. Rules only until you download a model."),
            12,
            MUTED));
    repairPanel.addView(idleButton(tr("管理模型与缓存", "Models and cache"), false, this::models));
    repairPanel.addView(label(tr("构建模式","Build mode"),13,FG));
    strategy=new Spinner(this);
    strategy.setSaveEnabled(false);
    strategy.setMinimumHeight(dp(48));
    strategy.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
        new String[]{tr("智能 · 自动选择","Smart · automatic"),tr("快速 · 仅声明式","Quick · managed only"),tr("完整 · 可信 Gradle","Full · trusted Gradle")}));
    strategy.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
      public void onNothingSelected(AdapterView<?> v){}
      public void onItemSelected(AdapterView<?> v,View row,int pos,long id){
        if(pos==2){ai.setChecked(false);rules.setChecked(false);}
        if(sdkText!=null){lastFinished=false;render();}
      }
    });
    idle.add(strategy);
    repairPanel.addView(strategy);
    repairPanel.addView(label(tr("快速模式和修复模式不回退到原始脚本。运行原始脚本需授权，它能访问应用文件和网络。",
        "Quick mode and repair never fall back. Original scripts require approval and can access app files and network."),12,MUTED));
    flavor=new EditText(this);
    flavor.setHint(tr("可选渠道名，如 freeChina","Optional flavor, e.g. freeChina"));
    flavor.setTextColor(FG);
    flavor.setHintTextColor(MUTED);
    flavor.setTextSize(14);
    flavor.setSingleLine();
    flavor.setSaveEnabled(false);
    flavor.setMinimumHeight(dp(48));
    flavor.addTextChangedListener(new android.text.TextWatcher(){
      public void afterTextChanged(android.text.Editable e){if(sdkText!=null){lastFinished=false;render();}}
      public void beforeTextChanged(CharSequence s,int i,int n,int a){}
      public void onTextChanged(CharSequence s,int i,int n,int a){}
    });
    idle.add(flavor);
    repairPanel.addView(flavor);
    repairPanel.addView(label(tr("构建产物","Build output"),13,FG));
    outputMode=new Spinner(this);
    outputMode.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,
        new String[]{"APK  ·  Debug","AAB  ·  Debug","APK  ·  Release","AAB  ·  Release"}));
    outputMode.setMinimumHeight(dp(48));
    outputMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
      public void onNothingSelected(AdapterView<?> v){}
      public void onItemSelected(AdapterView<?> v,View row,int pos,long id){
        if(sdkText!=null){lastFinished=false; render();}
      }
    });
    idle.add(outputMode);
    repairPanel.addView(outputMode);
    repairPanel.addView(label(tr("更改产物后重新测试。Release 不会自动使用调试密钥。","Retest after changes. Release does not inject a debug key."),12,MUTED));
    if(b!=null){
      strategy.setSelection(b.getInt("mode",0));
      outputMode.setSelection(b.getInt("outputMode",0));
      flavor.setText(b.getString("flavor",""));
    }
    summary = label("", 13, FG);
    summary.setTextIsSelectable(true);
    results.addView(summary);
    copyDiagnosis = idleButton(tr("复制脱敏诊断", "Copy safe summary"), false, () -> {
      Job job = ForgeService.latest;
      if (job == null || job.cancelled || job.shareZh.isEmpty()) return;
      try {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("APK Forge", en ? job.shareEn : job.shareZh));
        toast(tr("已复制，不含源码、文件名或原始日志", "Copied without source, file names or raw logs"));
      } catch (RuntimeException ex) {
        toast(tr("系统不允许访问剪贴板", "Clipboard access blocked"));
      }
    });
    copyDiagnosis.setVisibility(View.GONE);
    results.addView(copyDiagnosis);
    addGap(results, 8);
    report =
        actionButton(
            "导出测试报告", false, () -> save(new File(ForgeService.latest.dir, "preflight.txt")));
    results.addView(report);
    addGap(results, 10);
    saveApk = actionButton("保存 APK 到…", true, () -> save(ForgeService.latest.apk));
    results.addView(saveApk);
    signOutput=actionButton(tr("使用 PKCS12 签名","Sign with PKCS12"),false,this::pickSigningKey);
    results.addView(signOutput);
    cancel =
        actionButton(
            "取消当前任务",
            false,
            () -> {
              Job j = ForgeService.latest;
              if (j != null) j.cancel();
            });
    results.addView(cancel);
    rule(results);
    LinearLayout logCard = results;
    TextView logTitle = label("构建日志  /  最近输出", 12, MUTED);
    logCard.addView(logTitle);
    console =
        new ScrollView(this) {
          private float startY, startX;

          @Override
          public boolean dispatchTouchEvent(MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
              startY = event.getY();
              startX = event.getX();
              getParent().requestDisallowInterceptTouchEvent(true);
            } else if (action == MotionEvent.ACTION_MOVE) {
              float dy = event.getY() - startY;
              if (Math.abs(event.getX() - startX) > Math.abs(dy)
                  || !canScrollVertically(dy < 0 ? 1 : -1))
                getParent().requestDisallowInterceptTouchEvent(false);
            }
            return super.dispatchTouchEvent(event);
          }
        };
    logs = label("", 11, FG);
    logs.setTypeface(Typeface.MONOSPACE);
    logs.setTextIsSelectable(true);
    console.addView(logs);
    logCard.addView(console, new LinearLayout.LayoutParams(-1, dp(174)));
    addGap(logCard, 10);
    LinearLayout files = row(logCard);
    saveLog = actionButton("导出完整日志", false, () -> save(ForgeService.latest.transcript));
    half(files, saveLog);

    section(panels[2], "构建环境", "首次使用建议保留 3 GiB 以上可用空间");
    LinearLayout env = card(panels[2], dp(28), SURFACE);
    sdkText = label("", 13, FG);
    env.addView(sdkText);
    offline = new CheckBox(this);
    offline.setText(t("仅使用离线缓存"));
    offline.setTextColor(FG);
    offline.setChecked(getPreferences(0).getBoolean("offline", false));
    offline.setOnCheckedChangeListener(
        (v, checked) -> getPreferences(0).edit().putBoolean("offline", checked).apply());
    idle.add(offline);
    offline.setMinHeight(dp(48));
    env.addView(offline);
    env.addView(
        label("首次联网需从官方源获取 Gradle 和 SDK。Gradle 插件及项目依赖另计，显示下载条目和实际传输量。离线模式需已有依赖缓存。", 12, MUTED));
    addGap(env, 10);
    LinearLayout install = env;
    install.addView(
        idleButton(
            "准备并自检",
            false,
            () -> terms(() -> launch(new Intent(this, ForgeService.class).setAction("setup")))));
    install.addView(idleButton("导入工具包", false, () -> terms(this::importTools)));
    install.addView(idleButton(tr("构建环境管理中心","Build environments"),false,this::toolchains));
    addGap(env, 8);
    section(panels[3], tr("偏好设置", "Preferences"), tr("开发者 · YOET 出品", "Developer · YOET"));
    LinearLayout prefs = card(panels[3], dp(28), SURFACE);
    prefs.addView(label(tr("外观", "Appearance"), 14, MUTED));
    prefs.addView(
        preference(
            "appearance",
            new String[] {"system", "light", "dark"},
            new String[] {tr("跟随系统", "System"), tr("白色", "Light"), tr("黑色", "Dark")}));
    addGap(prefs, 16);
    prefs.addView(label(tr("语言", "Language"), 14, MUTED));
    prefs.addView(
        preference(
            "language",
            new String[] {"system", "zh", "en"},
            new String[] {tr("跟随系统", "System"), "简体中文", "English"}));
    addGap(prefs, 16);
    rule(prefs);
    LinearLayout help = prefs;
    help.addView(actionButton(tr("更新公告", "Announcements"), false, this::news));
    help.addView(
        actionButton(tr("使用说明与兼容性", "Guide & compatibility"), false, () -> document("USER-GUIDE")));
    addGap(help, 8);
    help.addView(
        actionButton(
            tr("法律、隐私与免责声明", "Legal, privacy & disclaimer"), false, () -> document("LEGAL")));
    addGap(help, 8);
    Button clear = idleButton(tr("管理历史产物、报告和日志", "Manage local history"), false, this::history);
    clear.setTextColor(DANGER);
    help.addView(clear);

    LinearLayout shell = new LinearLayout(this);
    shell.setOrientation(LinearLayout.VERTICAL);
    shell.setBackgroundColor(BG);
    shell.addView(brand);
    shell.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1));
    String[] nav = {tr("项目", "Project"), tr("任务", "Task"), tr("环境", "Tools"), tr("设置", "Settings")};
    int[] icons = {
      R.drawable.ic_project, R.drawable.ic_task, R.drawable.ic_tools, R.drawable.ic_settings
    };
    int current = b != null ? b.getInt("tab", 0) : ForgeService.latest != null ? 1 : 0;
    if ("com.yoet.apkforge.SHOW_TASK".equals(getIntent().getAction()) && b == null) current = 1;
    dock = new LiquidRail(this, nav, icons, dark, current, pager::show);
    LinearLayout.LayoutParams bounds = new LinearLayout.LayoutParams(-1, -2);
    bounds.gravity=Gravity.CENTER_HORIZONTAL;
    if(getResources().getConfiguration().screenWidthDp>=544)bounds.width=dp(504);
    bounds.setMargins(dp(18), dp(7), dp(18), dp(12));
    shell.addView(dock, bounds);
    setContentView(shell);
    render();
    pager.attach(dock, current);
    if (b != null) {
      int[] scroll = b.getIntArray("pageY");
      if (scroll != null && scroll.length == pages.length)
        pager.post(
            () -> {
              for (int i = 0; i < pages.length; i++) pages[i].scrollTo(0, scroll[i]);
            });
    }
  }

  private LiquidRail preference(String key, String[] values, String[] labels) {
    int index =
        Math.max(0, Arrays.asList(values).indexOf(getPreferences(0).getString(key, "system")));
    return new LiquidRail(
        this,
        labels,
        null,
        dark,
        index,
        n -> {
          getPreferences(0).edit().putString(key, values[n]).apply();
          ui.removeCallbacks(refreshDisplay);
          ui.postDelayed(
              refreshDisplay, android.animation.ValueAnimator.areAnimatorsEnabled() ? 230 : 0);
        });
  }

  @Override
  protected void onDestroy() {
    ui.removeCallbacksAndMessages(null);
    super.onDestroy();
  }

  void rule(LinearLayout parent) {
    View v = new View(this);
    v.setBackgroundColor(LINE);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 1);
    lp.setMargins(dp(3), dp(8), dp(3), dp(6));
    parent.addView(v, lp);
  }

  GradientDrawable round(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(radius);
    return d;
  }

  LinearLayout card(LinearLayout parent, int radius, int color) {
    LinearLayout c = new LinearLayout(this);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setPadding(dp(20), dp(18), dp(20), dp(12));
    GradientDrawable surface=round(color, radius);
    surface.setStroke(1, dark?0x24ffffff:0xb3ffffff);
    c.setBackground(surface);
    c.setElevation(dp(1));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = dp(12);
    parent.addView(c, lp);
    return c;
  }

  private void section(LinearLayout parent, String title, String subtitle) {
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(12), 0, dp(10));
    LinearLayout copy = new LinearLayout(this);
    copy.setOrientation(LinearLayout.VERTICAL);
    TextView t = label(title, 24, FG);
    t.setTypeface(null, Typeface.BOLD);
    t.setPadding(0, 0, 0, dp(1));
    copy.addView(t);
    copy.addView(label(subtitle, 13, MUTED));
    row.addView(copy);
    parent.addView(row);
  }

  private LinearLayout metric(String k, String v) {
    LinearLayout x = new LinearLayout(this);
    x.setOrientation(LinearLayout.VERTICAL);
    x.addView(label(k, 10, MUTED));
    TextView value = label(v, 12, FG);
    value.setTypeface(null, Typeface.BOLD);
    x.addView(value);
    return x;
  }

  void addGap(LinearLayout p, int h) {
    View v = new View(this);
    p.addView(v, new LinearLayout.LayoutParams(1, dp(h)));
  }

  TextView label(String t, int size, int color) {
    TextView v = new TextView(this);
    v.setText(this.t(t));
    v.setTextSize(size);
    v.setTextColor(color);
    v.setPadding(0, dp(3), 0, dp(3));
    return v;
  }

  Button actionButton(String text, boolean primary, Runnable action) {
    Button b = new Button(this);
    b.setText(t(text));
    b.setTextSize(13);
    b.setAllCaps(false);
    b.setTypeface(null, Typeface.BOLD);
    b.setTextColor(primary ? (dark ? 0xff19262b : 0xffffffff) : FG);
    b.setPadding(dp(12), dp(7), dp(12), dp(7));
    b.setMinHeight(dp(48));
    b.setMinWidth(0);
    b.setStateListAnimator(null);
    Motion.press(b);
    if (!primary) {
      b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      b.setTextSize(14);
      b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
      b.setTextColor(FG);
      b.setPadding(dp(2), dp(9), dp(4), dp(9));
      b.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_next, 0);
      b.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(MUTED));
      b.setCompoundDrawablePadding(dp(6));
    }
    b.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(dark ? 0x32ffffff : 0x20000000),
            primary ? round(ACCENT, dp(18)) : null,
            round(Color.WHITE, dp(30))));
    b.setOnClickListener(v -> action.run());
    return b;
  }

  private void pick(int req) {
    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    i.setType("*/*");
    i.addCategory(Intent.CATEGORY_OPENABLE);
    startActivityForResult(i, req);
  }

  private String name(Uri u) {
    try (android.database.Cursor c =
        getContentResolver()
            .query(u, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      if (c != null && c.moveToFirst()) return c.getString(0);
    } catch (Exception ignored) {
    }
    return "已选择文件";
  }

  LinearLayout row(LinearLayout p) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    p.addView(r);
    return r;
  }

  void half(LinearLayout p, View v) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
    if (p.getChildCount() != 0) lp.leftMargin = dp(8);
    p.addView(v, lp);
  }

  Button idleButton(String s, boolean primary, Runnable action) {
    Button b = actionButton(s, primary, action);
    idle.add(b);
    return b;
  }

  void toast(String text) {
    Toast.makeText(this, t(text), Toast.LENGTH_LONG).show();
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    if (pager == null) return;
    b.putInt("tab", pager.index());
    b.putInt("mode",strategyId());
    b.putInt("outputMode",outputMode.getSelectedItemPosition());
    b.putString("flavor",flavor.getText().toString());
    b.putBoolean("expanded",repairPanel.getVisibility()==View.VISIBLE);
    b.putBoolean("rules",rules.isChecked());
    b.putBoolean("modelEnabled",ai.isChecked());
    int[] scroll = new int[pages.length];
    for (int i = 0; i < pages.length; i++) scroll[i] = pages[i].getScrollY();
    b.putIntArray("pageY", scroll);
    b.putString("export", pendingExport);
    b.putInt("sample", sample);
    if (source != null) b.putString("source", source.toString());
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    if (pager != null && "com.yoet.apkforge.SHOW_TASK".equals(intent.getAction())) pager.show(1);
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (pager != null) {
      lastFinished = false;
      ui.post(poll);
    }
  }

  @Override
  protected void onPause() {
    ui.removeCallbacks(poll);
    super.onPause();
  }

  private void refreshTools() {
    long missing = Setup.missing(ForgeService.root(this));
    File base = ForgeService.root(this);
    StringBuilder tools =
        new StringBuilder(missing == 0 ? t("平台文件已安装") : t("还需 ") + Fileset.mb(missing));
    for (Setup.Part part : Setup.PARTS)
      tools
          .append("\n\n")
          .append(part.label)
          .append("   ·   ")
          .append(Setup.ready(base, part) ? tr("已安装", "Installed") : Fileset.mb(part.bytes));
    tools.append("\n\n").append(tr("内置 ARM64 JDK 与 AAPT2", "Bundled ARM64 JDK & AAPT2"));
    sdkText.setText(tools);
  }

  void render() {
    Job j = ForgeService.latest;
    boolean busy = launching || j != null && !j.finished;
    if (!busy && lastRendered == j && lastFinished && !launchPending) return;
    launchPending = launching;
    lastRendered = j;
    lastFinished = !busy;
    if (busy) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    for (View v : idle) {
      v.setEnabled(!busy);
      v.setAlpha(busy ? .5f : 1f);
    }
    boolean selected = source != null || sample >= 0;
    review.setVisibility(!busy && ForgeService.proposal != null && selected ? View.VISIBLE : View.GONE);
    boolean failed=j!=null && j.finished && !j.cancelled && !j.failure.isEmpty();
    fix.setVisibility(!busy && selected && failed && strategyId()!=2 && !rules.isChecked()?View.VISIBLE:View.GONE);
    again.setText(failed?tr("重试构建","Retry build"):t("准备并构建"));
    again.setEnabled(
        !busy
            && selected
            && ForgeService.tested
            && ForgeService.key(sourceIntent("test")).equals(ForgeService.testedSource));
    retest.setEnabled(!busy && selected);
    report.setVisibility(
        !busy && j != null && new File(j.dir, "preflight.txt").isFile() ? View.VISIBLE : View.GONE);
    again.setVisibility(
        again.isEnabled() && (j == null || j.apk == null) ? View.VISIBLE : View.GONE);
    if (j != null && j.apk != null && j.finished && j.success) {
      retest.setText(tr("重新测试源码", "Retest before rebuilding"));
    } else retest.setText(failed?tr("重新预检","Retry preflight"):t("重新测试"));
    retest.setVisibility(!busy && selected ? View.VISIBLE : View.GONE);
    if (!busy || sdkText.length()==0) refreshTools();
    stage.setText(t(j == null ? "等待导入" : j.stage));
    stage.setTextColor(j != null && !j.failure.isEmpty() ? DANGER : ACCENT);
    clock.setText(t(j == null ? "" : j.seconds() + " 秒"));
    detail.setText(t(j == null ? "可以先运行内置 Java 工程。" : j.detail));
    progress.setText(t(j == null ? "" : j.progress));
    String s = j == null ? "" : (!j.failure.isEmpty() ? j.failure : j.summary);
    String value =
        j != null && j.summary.startsWith("APK Forge") && j.failure.isEmpty()
            ? Preflight.display(s, en)
            : t(s);
    if (busy && j != null && j.summary.startsWith("APK Forge")) value = "";
    boolean explain = !busy && j != null && !j.cancelled && !j.failure.isEmpty() && !j.whyZh.isEmpty();
    copyDiagnosis.setVisibility(explain ? View.VISIBLE : View.GONE);
    if (explain) value = (en ? j.whyEn : j.whyZh) + "\n\n" + tr("原始错误", "Original error") + "\n" + value;
    if (value.isEmpty()) s = "";
    if (!value.contentEquals(summary.getText())) summary.setText(value);
    summary.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
    cancel.setVisibility(j != null && !j.finished ? View.VISIBLE : View.GONE);
    signOutput.setVisibility(!busy&&j!=null&&j.success&&j.apk!=null&&j.unsigned&&!j.bundle()?View.VISIBLE:View.GONE);
    saveApk.setText(j!=null&&j.bundle()?tr("保存 AAB 到…","Save AAB…"):t("保存 APK 到…"));
    saveApk.setVisibility(
        !busy && j != null && j.success && j.apk != null && j.apk.isFile()
            ? View.VISIBLE
            : View.GONE);
    saveLog.setEnabled(!busy && j != null && j.transcript.isFile());
    saveLog.setAlpha(saveLog.isEnabled() ? 1f : .45f);
    String t =
        j == null
            ? this.t("等待任务…")
            : j.finished && !j.transcript.isFile() ? tr("日志已删除", "Log deleted") : j.recent();
    if (!t.equals(shown)) {
      boolean follow = shown.isEmpty() || !console.canScrollVertically(1) || renderedJob != j;
      renderedJob = j;
      shown = t;
      logs.setText(t);
      if (follow) console.post(() -> console.scrollTo(0, logs.getHeight()));
    }
  }

  Intent sourceIntent(String action) {
    Intent i = new Intent(this, ForgeService.class).setAction(action).putExtra("example", sample);
    i.putExtra("flavor",flavor.getText().toString().trim()).putExtra("quick",strategyId()==1).putExtra("original",strategyId()==2).putExtra("target",target());
    i.putExtra("rules",rules.isChecked()).putExtra("ai",ai.isChecked()).putExtra("model",modelIndex());
    if (source != null) i.setData(source).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    return i;
  }

  void testSource() {
    if (source == null && sample < 0) return;
    selection.setText(sample >= 0 ? ForgeService.EXAMPLES[sample] + ".zip" : name(source));
    launch(sourceIntent("test"));
  }

  void document(String file) {
    ScrollView sc = new ScrollView(this);
    TextView tv = label("", 14, FG);
    tv.setPadding(dp(20), dp(8), dp(20), dp(18));
    tv.setTextIsSelectable(true);
    try (InputStream in = getAssets().open("docs/" + file + (en ? ".en.html" : ".zh.html"))) {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      byte[] buf = new byte[4096];
      for (int n; (n = in.read(buf)) != -1; ) b.write(buf, 0, n);
      tv.setText(
          android.text.Html.fromHtml(
              new String(b.toByteArray(), java.nio.charset.StandardCharsets.UTF_8),
              android.text.Html.FROM_HTML_MODE_COMPACT));
    } catch (IOException e) {
      tv.setText(e.toString());
    }
    sc.addView(tv);
    android.app.Dialog reader =
        new android.app.Dialog(
            this,
            dark
                ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
    LinearLayout body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setBackgroundColor(BG);
    LinearLayout bar = row(body);
    bar.setPadding(dp(16), dp(8), dp(12), dp(8));
    bar.addView(
        label(
            file.equals("LEGAL")
                ? tr("法律与隐私", "Legal & privacy")
                : tr("使用与兼容性", "Usage & compatibility"),
            18,
            FG),
        new LinearLayout.LayoutParams(0, -2, 1));
    bar.addView(actionButton(tr("关闭", "Close"), false, reader::dismiss));
    body.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
    reader.setContentView(body);
    reader.show();
    reader.getWindow().setLayout(-1, -1);
  }

  void terms(Runnable proceed) {
    if (getPreferences(0).getBoolean("sdk-terms", false)) {
      proceed.run();
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle(t("Android SDK 许可协议"))
        .setMessage(tr("首次使用需要接受 Google Android SDK 许可协议。按项目下载缺少的工具，插件和依赖另计。", "Accept the Android SDK license before use. Downloads depend on the project and cached tools."))
        .setNeutralButton(
            t("阅读协议"),
            (d, w) -> {
              try {
                startActivity(
                    new Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://developer.android.com/studio/terms")));
              } catch (Exception e) {
                toast("https://developer.android.com/studio/terms");
              }
            })
        .setNegativeButton(t("取消"), null)
        .setPositiveButton(
            t("我已阅读并接受"),
            (d, w) -> {
              getPreferences(0).edit().putBoolean("sdk-terms", true).apply();
              proceed.run();
            })
        .show();
  }

  void examples() {
    String[] names = {
      "Java · 单模块",
      "Kotlin · Kotlin DSL",
      "Java · 应用与库模块",
      "缺失依赖 · 预期失败",
      "普通源码 · 预期拒绝",
      tr("Java · 仅清单和 src", "Java · manifest and src"),
      tr("Kotlin · 无 Gradle 配置", "Kotlin · no Gradle files"),
      tr("多模块 · 缺 settings", "Multi-module · no settings"),
      tr("缺 JAR · 从 Java 源码编译", "Missing JAR · compile Java sources"),
      tr("缺 include · 接入库模块", "Missing include · link library"),
      tr("缺 JAR 和源码 · 预期拦截", "Missing JAR and sources · expected block"),
      tr("AI · 缺清单、构建脚本和字符串", "AI · Missing manifest, build script and string")
    };
    for (int n = 0; n < names.length; n++) names[n] = t(names[n]);
    new AlertDialog.Builder(this)
        .setTitle(t("选择真实测试工程"))
        .setItems(
            names,
            (d, w) -> {
              if(strategyId()==2)strategy.setSelection(0);
              source = null;
              flavor.setText("");
              sample = w;
              testSource();
            })
        .show();
  }

  void build() {
    if (source == null && sample < 0) return;
    if (!ForgeService.tested
        || !ForgeService.key(sourceIntent("test")).equals(ForgeService.testedSource)) {
      testSource();
      return;
    }
    String title = sample >= 0 ? t("内置 ") + ForgeService.EXAMPLES[sample] : name(source);
    new AlertDialog.Builder(this)
        .setTitle(t("构建 ") + title)
        .setMessage(
            ForgeService.needsTrust ? tr(
                "即将运行此 ZIP 的原始脚本和插件。它们能读取、修改或上传源码、应用私有文件和签名密钥。离线模式不能阻止脚本联网。仅在你已审查并信任该工程时继续。",
                "Original scripts and plugins can read, change or upload sources, private files and signing keys, even in offline mode. Proceed only after reviewing this project.")
            : t("Gradle 和插件拥有本应用权限。仅运行你信任的工程。应用拒绝未知脚本，但没有独立系统沙箱。联网解析依赖时仓库可见依赖坐标。导出的日志可能包含源码错误片段。\n\n")
                + (ForgeService.proposal == null
                    ? ""
                    : ForgeService.proposal.preview()
                        + "\n"
                        + tr(
                            "补齐结果可能改变行为。请核对后构建。\n",
                            "Proposed additions may change behavior. Review before building.\n"))
                + t(offline.isChecked() ? "本次启用离线模式。" : "将自动准备缺少的工具和依赖。"))
        .setNegativeButton(t("取消"), null)
        .setPositiveButton(
            t("信任并构建"),
            (d, w) ->
                terms(
                    () -> {
                      Intent i =
                          new Intent(this, ForgeService.class)
                              .setAction("build").putExtra("trustedScripts", ForgeService.needsTrust)
                              .putExtra("example", sample);
                      if (source != null)
                        i.setData(source).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                      launch(i);
                    }))
        .show();
  }

  void launch(Intent i) {
    try {
      pages[1].scrollTo(0, 0);
      pager.show(1);
      launching = true;
      render();
      i.putExtra("offline", offline.isChecked());
      if ("test".equals(i.getAction()) || "build".equals(i.getAction()))
        i.putExtra("flavor",flavor.getText().toString().trim()).putExtra("quick",strategyId()==1).putExtra("target",target()).putExtra("original", strategyId()==2).putExtra("rules",rules.isChecked()).putExtra("ai", ai.isChecked()).putExtra("model", modelIndex());
      startForegroundService(i);
      ui.postDelayed(
          () -> {
            launching = false;
            render();
          },
          900);
    } catch (Exception e) {
      launching = false;
      toast("启动失败 · " + e.getMessage());
    }
  }

  private void chooseVersion() {
    if (offline.isChecked()) {
      toast(tr("按版本下载需要联网", "Turn off offline mode to download a version"));
      return;
    }
    String[] prefixes={"gradle-", "sdk/platforms/android-", "sdk/build-tools/"};
    String[] examples={"8.9", "35", "34.0.0"};
    String[] names={"Gradle", "SDK Platform", "Build Tools"};
    new AlertDialog.Builder(this)
        .setTitle(tr("按版本获取工具","Get a specific version"))
        .setItems(names,(dialog,index)->{
          EditText input=new EditText(this);
          input.setHint(examples[index]);
          input.setSingleLine();
          input.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
          input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(14)});
          AlertDialog version=new AlertDialog.Builder(this)
              .setTitle(names[index])
              .setMessage(tr("输入稳定版本号。从官方目录下载并核对摘要。","Enter a stable release. Downloads are checked against official metadata."))
              .setView(input)
              .setNegativeButton(t("取消"),null)
              .setPositiveButton(tr("下载","Download"),null)
              .create();
          version.setOnShowListener(ignored->version.getButton(AlertDialog.BUTTON_POSITIVE)
              .setOnClickListener(view->{
                Setup.Part part;
                try {
                  part=DistributionIndex.describe(prefixes[index]+input.getText().toString().trim());
                } catch (IllegalArgumentException invalid) {
                  input.setError(tr("版本格式示例 ","Example: ")+examples[index]);
                  return;
                }
                version.dismiss();
                if (Setup.ready(ForgeService.root(this),part)) {
                  toast(tr("此版本已安装","Already installed"));
                  return;
                }
                terms(()->launch(new Intent(this,ForgeService.class).setAction("get-tool")
                    .putExtra("tool",part.target)));
              }));
          version.show();
        }).show();
  }

  void toolchains(){
    File root=ForgeService.root(this);
    List<String> rows=new ArrayList<>();
    List<Setup.Part> catalog=Setup.installedCatalog(root);
    rows.add(tr("＋  按版本下载…","＋  Get a specific version…"));
    for(Setup.Part p:catalog)rows.add(p.label+(p.bytes>0?" · "+Fileset.mb(p.bytes):"")
        +(Setup.ready(root,p)?tr(" · 已安装"," · Installed"):tr(" · 按需下载"," · On demand")));
    new AlertDialog.Builder(this).setTitle(tr("构建环境 · JDK 17 / 21","Build environments · JDK 17 / 21"))
      .setItems(rows.toArray(new String[0]),(d,k)->{
        if(k==0){chooseVersion();return;}
        Setup.Part p=catalog.get(k-1);
        if(!Setup.ready(root,p)){
          if(offline.isChecked()){toast(tr("请关闭离线模式或导入官方 ZIP","Disable offline mode or import the official ZIP"));return;}
          new AlertDialog.Builder(this).setTitle(p.label)
            .setMessage(p.url+"\n"+(p.bytes>0?p.bytes+" B\n":"")+(p.digest.length()==40?"SHA-1 ":"SHA-256 ")+p.digest)
            .setNegativeButton(t("取消"),null).setPositiveButton(tr("下载","Download"),(x,y)->
              terms(()->launch(new Intent(this,ForgeService.class).setAction("get-tool").putExtra("tool",p.target)))).show();
          return;
        }
        new AlertDialog.Builder(this).setTitle(p.label)
          .setMessage(tr("删除后，下次用到时需重新下载。","The next build that needs this tool will download it again."))
          .setNegativeButton(t("取消"),null).setPositiveButton(tr("删除","Delete"),(x,y)->
            launch(new Intent(this,ForgeService.class).setAction("drop-tool").putExtra("tool",p.target))).show();
      }).show();
  }

  void importTools() {
    Intent i =
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("*/*")
            .addCategory(Intent.CATEGORY_OPENABLE);
    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
    startActivityForResult(i, 101);
  }

  Dialog fullDialog() {
    return new Dialog(
        this,
        dark
            ? android.R.style.Theme_Material_NoActionBar
            : android.R.style.Theme_Material_Light_NoActionBar);
  }

  ImageButton iconButton(int icon, String description, Runnable callback) {
    ImageButton b = new ImageButton(this);
    b.setImageResource(icon);
    b.setContentDescription(description);
    b.setColorFilter(FG);
    b.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(dark ? 0x32ffffff : 0x20000000),
            round(SURFACE, dp(28)),
            round(Color.WHITE, dp(28))));
    b.setPadding(dp(12), dp(12), dp(12), dp(12));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(48));
    lp.setMarginStart(dp(6));
    b.setLayoutParams(lp);
    b.setOnClickListener(v -> callback.run());
    Motion.press(b);
    return b;
  }

  void news() {
    Dialog d = fullDialog();
    d.setContentView(new Welcome(this, false, d).build());
    d.show();
    d.getWindow().setLayout(-1, -1);
  }

  void history() {
    Job job = ForgeService.latest;
    if (!launching && (job == null || job.finished)) new HistoryDialog(this);
  }

  void refreshHistory() {
    lastFinished = false;
    if (pager != null) render();
  }

  void save(File file) {
    if (!new HistoryStore(ForgeService.history(this)).allowed(file)) {
      toast(tr("文件已移除，请刷新历史记录", "File unavailable. Refresh History."));
      refreshHistory();
      return;
    }
    pendingExport = file.getAbsolutePath();
    Intent i =
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(
                file.getName().endsWith(".apk")
                    ? "application/vnd.android.package-archive"
                    : file.getName().endsWith(".aab")?"application/octet-stream":"text/plain")
            .putExtra(Intent.EXTRA_TITLE, file.getName());
    startActivityForResult(i, 103);
  }

  @Override
  public void onActivityResult(int code, int result, Intent data) {
    super.onActivityResult(code, result, data);
    if (pager == null) return;
    if (data == null || result != RESULT_OK) {
      if (code == 103) pendingExport = null;
      return;
    }
    Uri uri = data.getData();
    if(code==109 && uri!=null){signRelease(uri);return;}
    if (code == 107 && uri != null)
      launch(
          new Intent(this, ForgeService.class)
              .setAction("ai-import")
              .putExtra("model", 2)
              .setData(uri)
              .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    if (code == 102 && uri != null) {
      if(strategyId()==2)strategy.setSelection(0);
      flavor.setText("");
      source = uri;
      sample = -1;
      try {
        getContentResolver()
            .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
      } catch (Exception ignored) {
      }
      testSource();
    }
    if (code == 101) {
      ArrayList<Uri> list = new ArrayList<>();
      if (data.getClipData() != null) {
        ClipData clip = data.getClipData();
        for (int n = 0; n < clip.getItemCount(); n++) list.add(clip.getItemAt(n).getUri());
      } else if (uri != null) list.add(uri);
      if (!list.isEmpty())
        launch(
            new Intent(this, ForgeService.class)
                .setAction("import")
                .putParcelableArrayListExtra("archives", list));
    }
    if (code == 103 && uri != null && pendingExport != null) {
      File file = new File(pendingExport);
      pendingExport = null;
      fileQueue.execute(
          () -> {
            if (!new HistoryStore(ForgeService.history(this)).allowed(file)) {
              runOnUiThread(() -> toast(tr("文件已移除", "File unavailable")));
              return;
            }
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
              if (out == null || Files.copy(file.toPath(), out) != file.length())
                throw new IOException("写入不完整");
              out.flush();
            } catch (Exception e) {
              runOnUiThread(() -> toast("导出失败 · " + e.getMessage()));
              return;
            }
            runOnUiThread(() -> toast("已保存 " + file.getName()));
          });
    }
  }
}
