package com.yoet.apkforge.mobile;

import android.app.Dialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** An offline first-run flow. No build, network request or file picker runs here. */
final class Welcome {
  private final MainActivity a;
  private final boolean risk;
  private final Dialog reader;

  Welcome(MainActivity activity,boolean risks,Dialog existing){
    a=activity;risk=risks;reader=existing;
  }

  private String tr(String zh,String en){return a.tr(zh,en);}
  private int dp(float v){return a.dp(v);}

  private LinearLayout column(){
    LinearLayout v=new LinearLayout(a);
    v.setOrientation(LinearLayout.VERTICAL);
    return v;
  }

  private void banner(LinearLayout parent){
    LinearLayout hero=a.row(parent);
    hero.setPadding(dp(20),dp(8),0,dp(8));
    hero.setBackground(a.round(Color.BLACK,dp(32)));
    hero.setClipToOutline(true);
    LinearLayout copy=column();
    hero.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
    TextView stamp=a.label(tr("YOET 出品","By YOET"),12,0xffd1d1d6);
    stamp.setLetterSpacing(.08f);
    copy.addView(stamp);
    TextView title=a.label(risk?"APK Forge":tr("更新公告","What's new"),24,Color.WHITE);
    title.setTypeface(null,Typeface.BOLD);
    copy.addView(title);
    copy.addView(a.label(risk?tr("在手机上构建 APK","Build APKs on your phone"):tr("本次更新 · 0.9.2","Release 0.9.2"),12,0xffd1d1d6));
    FrameLayout illustration=new FrameLayout(a);
    illustration.setBackgroundResource(R.drawable.parcel_scene);
    int size=dp(a.getResources().getConfiguration().screenWidthDp<360?104:132);
    hero.addView(illustration,new LinearLayout.LayoutParams(size,size));
    ImageView box=new ImageView(a);
    box.setImageResource(R.drawable.ic_launcher);
    int side=Math.round(size*.60f);
    illustration.addView(box,new FrameLayout.LayoutParams(side,side,Gravity.CENTER));
    Motion.enter(box);
  }

  private void feature(LinearLayout parent,int icon,String title,String detail){
    LinearLayout line=a.row(parent);
    line.setGravity(Gravity.TOP);
    line.setPadding(0,dp(7),0,dp(7));
    ImageView mark=new ImageView(a);
    mark.setImageResource(icon);
    mark.setColorFilter(a.FG);
    mark.setBackground(a.round(a.SURFACE_2,dp(20)));
    mark.setPadding(dp(9),dp(9),dp(9),dp(9));
    line.addView(mark,new LinearLayout.LayoutParams(dp(39),dp(39)));
    LinearLayout desc=column();
    desc.setPadding(dp(12),0,0,0);
    TextView heading=a.label(title,15,a.FG);
    heading.setTypeface(null,Typeface.BOLD);
    desc.addView(heading);
    desc.addView(a.label(detail,13,a.MUTED));
    line.addView(desc,new LinearLayout.LayoutParams(0,-2,1));
  }

  View build(){
    ScrollView sc=new ScrollView(a);
    sc.setFillViewport(true);sc.setBackgroundColor(a.BG);
    LinearLayout body=column();
    body.setPadding(dp(18),dp(20),dp(18),dp(20));
    sc.addView(body);
    banner(body);
    a.addGap(body,18);
    TextView heading=a.label(risk?tr("开始前，请确认","Before you start"):tr("这次有哪些变化","Release highlights"),20,a.FG);
    heading.setTypeface(null,Typeface.BOLD);
    body.addView(heading);
    a.addGap(body,8);
    LinearLayout panel=a.card(body,dp(28),a.SURFACE);
    if(risk){
      feature(panel,R.drawable.ic_shield,tr("核对下载来源","Check the source"),
        tr("本项目完全开源。请认准 YOET 发布的安装包，警惕冒名、篡改和虚假收费。符合开源许可的转载不代表官方发布。",
           "This project is open source. Check the YOET release and watch for impersonation, tampering and deceptive charges. Licensed redistribution does not imply endorsement."));
      feature(panel,R.drawable.ic_file,tr("只构建有权使用的源码","Use authorized projects"),
        tr("请核对源码、素材和依赖的许可。构建成功不代表拥有再发布权。","Check the licences for code, assets and dependencies. A successful build does not grant redistribution rights."));
      feature(panel,R.drawable.ic_lock,tr("保护源码与密钥","Protect your data"),
        tr("Gradle 和插件可执行代码，与应用共享权限。仅运行可信项目，不要导入私钥。源码在本机处理，下载依赖会向仓库发送请求，分享日志前请脱敏。",
           "Gradle and plugins run with app permissions. Use trusted projects only. Keep private keys out. Builds are local. Downloads contact repositories. Redact logs before sharing."));
      a.rule(panel);
      panel.addView(a.actionButton(tr("阅读完整法律与隐私说明","Read legal and privacy notice"),false,()->a.document("LEGAL")));
      CheckBox consent=new CheckBox(a);
      consent.setText(tr("我已阅读并理解上述风险","I have read and understand the risks"));
      consent.setTextColor(a.FG);consent.setMinHeight(dp(48));
      body.addView(consent);
      Button go=a.actionButton(tr("同意并继续","Agree and continue"),true,()->{
        if(!consent.isChecked())return;
        a.getPreferences(0).edit().putInt("legalRevision",EntryPolicy.NOTICE).apply();
        a.recreate();
      });
      go.setEnabled(false);go.setAlpha(.45f);
      consent.setOnCheckedChangeListener((v,checked)->{go.setEnabled(checked);go.setAlpha(checked?1:.45f);});
      body.addView(go);
      Button quit=a.actionButton(tr("不同意，退出","Decline and exit"),false,a::finish);
      quit.setCompoundDrawables(null,null,null,null);quit.setGravity(Gravity.CENTER);
      body.addView(quit);
    }else{
      feature(panel,R.drawable.ic_file,tr("看懂构建错误","Understand build errors"),
        tr("新增脚本、版本目录和测试失败等诊断。已修正部分警告误判。可复制脱敏摘要。","New checks for scripts, version catalogs and tests. Fewer false alarms from warnings."));
      feature(panel,R.drawable.ic_file,tr("三种模式与渠道选择","Build modes and flavors"),
        tr("智能、快速、完整模式。可指定渠道，在环境管理中心单独下载 Gradle、SDK。","Smart, Quick or Full. Select a flavor and install Gradle or SDK packages individually."));
      feature(panel,R.drawable.ic_file,tr("支持预编译原生库","Prebuilt native libraries"),
        tr("可识别 ABI、打包和压缩设置。复杂工程可手动启用原始脚本。","ABI filters, packaging and compression settings are supported. Trusted projects can opt into original scripts."));
      feature(panel,R.drawable.ic_file,tr("AI 补齐资源文件","AI resource repair"),
        tr("默认关闭。先扫描，再选择本地模型。构建前请核对新增文件。","Off by default. Scan first, then review additions before building."));
      feature(panel,R.drawable.ic_slide,tr("左右翻页","Swipe between pages"),
        tr("左右滑动，或轻点底部胶囊。切换页面时构建仍会继续。","Swipe or use the bottom bar. Builds continue across pages."));
      feature(panel,R.drawable.ic_history,tr("按需管理历史","Manage local history"),
        tr("点右上角的历史图标，导出或删除 APK、构建日志和报告。","Open History at the top right to export or delete APKs, build logs and reports."));
      feature(panel,R.drawable.ic_release,tr("随时查看公告","Revisit this notice"),
        tr("轻点首页铃铛可再次查看。公告随安装包提供，无需联网。","Tap the bell to read this again. Announcements are bundled for offline use."));
      a.addGap(body,4);
      body.addView(a.actionButton(reader==null?tr("进入工作台","Open workspace"):tr("关闭公告","Close"),true,()->{
        if(reader!=null){reader.dismiss();return;}
        a.getPreferences(0).edit().putInt("releaseSeen",EntryPolicy.RELEASE).apply();
        a.recreate();
      }));
    }
    return sc;
  }
}
