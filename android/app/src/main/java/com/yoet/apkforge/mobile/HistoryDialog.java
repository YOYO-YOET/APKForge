package com.yoet.apkforge.mobile;

import android.app.*;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** A snapshot is rechecked at delete time. Only files in the chosen category are removed. */
final class HistoryDialog {
  private final MainActivity a;
  private final HistoryStore store;
  private final Dialog dialog;
  private final TextView heading,empty;
  private final Button clear;
  private final List<File> files=new ArrayList<>();
  private final String[] types;
  private int filter,revision;
  private long totalBytes;
  private boolean deleting;
  private final BaseAdapter adapter=new BaseAdapter(){
    public int getCount(){return files.size();}
    public File getItem(int i){return files.get(i);}
    public long getItemId(int i){return i;}
    public View getView(int i,View old,ViewGroup parent){
      LinearLayout row;
      if(old==null){
        row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0,a.dp(6),0,a.dp(6));
        LinearLayout text=new LinearLayout(a);text.setOrientation(LinearLayout.VERTICAL);
        TextView title=a.label("",14,a.FG);title.setTypeface(null,Typeface.BOLD);
        text.addView(title);text.addView(a.label("",12,a.MUTED));
        text.setMinimumHeight(a.dp(56));text.setGravity(Gravity.CENTER_VERTICAL);
        text.setFocusable(true);
        row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(a.iconButton(R.drawable.ic_trash,"",()->{}));
      }else row=(LinearLayout)old;
      File f=getItem(i);
      LinearLayout text=(LinearLayout)row.getChildAt(0);
      String date=android.text.format.DateFormat.format("yyyy-MM-dd HH:mm:ss",Long.parseLong(f.getParentFile().getName())).toString();
      ((TextView)text.getChildAt(0)).setText(f.getName());
      String detail=date+" · "+size(f.length());
      ((TextView)text.getChildAt(1)).setText(detail);
      text.setContentDescription(tr("导出 ","Export ")+f.getName()+" "+date);
      text.setOnClickListener(v->{if(!deleting){dialog.dismiss();a.save(f);}});
      View remove=row.getChildAt(1);
      remove.setContentDescription(tr("删除 ","Delete ")+f.getName()+" "+date);
      remove.setOnClickListener(v->confirm(Collections.singletonList(f)));
      return row;
    }
  };
  private String tr(String zh,String en){return a.tr(zh,en);}
  private static String size(long n){return n<1024?n+" B":n<Fileset.M?((n+1023)/1024)+" KiB":Fileset.mb(n);}

  HistoryDialog(MainActivity activity){
    a=activity;store=new HistoryStore(ForgeService.history(a));
    types=new String[]{tr("全部","All"),"APK / AAB",tr("日志","Logs"),tr("报告","Reports")};
    dialog=a.fullDialog();
    LinearLayout body=new LinearLayout(a);
    body.setOrientation(LinearLayout.VERTICAL);body.setBackgroundColor(a.BG);
    body.setPadding(a.dp(16),a.dp(8),a.dp(16),a.dp(10));
    LinearLayout top=a.row(body);
    TextView title=a.label(tr("历史文件","History"),22,a.FG);title.setTypeface(null,Typeface.BOLD);
    top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
    top.addView(a.actionButton(tr("关闭","Close"),false,dialog::dismiss));
    body.addView(new LiquidRail(a,types,null,a.dark,0,n->{filter=n;refresh();}));
    heading=a.label("",12,a.MUTED);body.addView(heading);
    ListView list=new ListView(a);
    list.setDividerHeight(0);list.setAdapter(adapter);list.setItemsCanFocus(true);
    body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
    empty=a.label(tr("这里还没有文件","No files here"),15,a.MUTED);
    empty.setGravity(Gravity.CENTER);body.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
    list.setEmptyView(empty);
    clear=a.actionButton("",false,()->confirm(new ArrayList<>(files)));
    clear.setTextColor(a.DANGER);clear.setGravity(Gravity.CENTER);clear.setCompoundDrawables(null,null,null,null);
    body.addView(clear);
    dialog.setContentView(body);dialog.show();dialog.getWindow().setLayout(-1,-1);
    refresh();
  }
  private boolean open(){return dialog.isShowing()&&!a.isFinishing()&&!a.isDestroyed();}
  private void refresh(){
    int request=++revision,kind=filter;
    files.clear();adapter.notifyDataSetChanged();clear.setVisibility(View.GONE);heading.setText("");
    MainActivity.fileQueue.execute(()->{
      try{
        List<File> data=store.list(kind);
        long total=0;
        for(File f:data)total+=f.length();
        long bytes=total;
        String label=data.size()+tr(" 个文件"," files")+" · "+size(total)+tr("   轻点文件导出","   Tap to export");
        a.runOnUiThread(()->{
          if(!open()||request!=revision)return;
          totalBytes=bytes;files.addAll(data);adapter.notifyDataSetChanged();heading.setText(label);
          clear.setText(kind==0?tr("删除全部历史文件","Delete all history"):tr("删除此分类的全部文件","Delete all in category"));
          clear.setVisibility(files.isEmpty()?View.GONE:View.VISIBLE);
        });
      }catch(IOException e){a.runOnUiThread(()->{if(open())a.toast(tr("读取历史失败","Could not read history"));});}
    });
  }

  private void confirm(List<File> selection){
    if(deleting||selection.isEmpty())return;
    long bytes=selection.size()==1?selection.get(0).length():totalBytes;
    String what=selection.size()==1?selection.get(0).getName():types[filter]+" · "+selection.size()+tr(" 个文件"," files");
    new AlertDialog.Builder(a).setTitle(tr("确认删除？","Confirm deletion"))
        .setMessage(what+" · "+size(bytes)+"\n"+tr("无法撤销。已导出的文件、签名密钥和工具缓存将保留。",
              "This cannot be undone. Exports, signing keys and tool caches are kept."))
        .setNegativeButton(tr("取消","Cancel"),null)
        .setPositiveButton(tr("删除","Delete"),(d,w)->{
          deleteConfirmed(selection);
        }).show();
  }
  private void deleteConfirmed(List<File> selection){
    deleting=true;clear.setEnabled(false);
    MainActivity.fileQueue.execute(()->{
      Job j=ForgeService.latest;
      String message;
      try{
        int count=store.delete(selection,j!=null&&!j.finished?j.dir:null);
        message=tr("已删除 ","Deleted ")+count+tr(" 个文件"," files");
      }catch(IOException | SecurityException e){
        message=tr("未能全部删除，请重新查看历史文件。","Some files could not be deleted. Check History.");
      }
      String result=message;
      a.runOnUiThread(()->{
        if(j!=null&&j==ForgeService.latest&&j.finished){
          for(File f:selection)if(f.getParentFile().equals(j.dir)&&!f.exists()){
            if(f.equals(j.apk))j.apk=null;
            if(f.equals(j.transcript))j.clearLog();
            if(f.getName().equals("preflight.txt") && j.summary.startsWith("APK Forge"))j.summary="";
          }
          if(!j.dir.exists())ForgeService.latest=null;
        }
        if(open()){deleting=false;clear.setEnabled(true);refresh();}
        if(!a.isDestroyed()&&!a.isFinishing()){
          a.refreshHistory();a.toast(result);
        }
      });
    });
  }
}
