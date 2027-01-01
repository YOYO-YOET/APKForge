package com.yoet.apkforge.mobile;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import java.util.function.IntConsumer;

/** One glass track with a single draggable lens. Text children are separate accessibility targets. */
final class LiquidRail extends LinearLayout {
  private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG), edge=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF lens=new RectF();
  private final int inset,ink,sub,slop;
  private final boolean dark,isNav;
  private final IntConsumer callback;
  interface Scrub { void at(float position); }
  Scrub scrub;
  private int highlighted=-1;
  private float position,stretch=1f,downX,downY;
  private int selected;
  private boolean dragging;
  private ValueAnimator animation;

  LiquidRail(Context context,String[] labels,int[] icons,boolean night,int initial,IntConsumer callback) {
    super(context);
    this.callback=callback;isNav=icons!=null;
    dark=night;
    inset=dp(5);
    ink=dark?0xffdcfff8:0xff005f52;
    sub=dark?0xffc0d1d5:0xff465657;
    slop=ViewConfiguration.get(context).getScaledTouchSlop();
    setPadding(inset,inset,inset,inset);
    setOrientation(HORIZONTAL);
    setLayoutDirection(LAYOUT_DIRECTION_LTR);
    setWillNotDraw(false);
    setBaselineAligned(false);
    GradientDrawable track=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
      dark?new int[]{0xf12a393c,0xf01c272d}:new int[]{0xfaffffff,0xf4ebf3f1});
    track.setCornerRadius(dp(80));track.setStroke(1,dark?0x50ffffff:0xffffffff);
    setBackground(track);
    setElevation(dp(icons==null?1:6));
    edge.setStyle(Paint.Style.STROKE);edge.setStrokeWidth(Math.max(1f,dp(1)*.75f));
    edge.setColor(dark?0x4dffffff:0xffffffff);
    for(int i=0;i<labels.length;i++){
      final int n=i;
      TextView label=new TextView(context);
      label.setText(labels[i]);label.setGravity(Gravity.CENTER);
      label.setTextSize(icons==null?13:12);label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
      label.setPadding(dp(2),dp(7),dp(2),dp(7));label.setMinHeight(dp(icons==null?48:58));
      label.setFocusable(true);label.setClickable(true);
      label.setAccessibilityDelegate(new View.AccessibilityDelegate(){
        @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
          super.onInitializeAccessibilityNodeInfo(v,info);info.setClassName("android.widget.RadioButton");info.setCheckable(true);info.setChecked(v.isSelected());
        }
      });
      if(icons!=null){
        label.setCompoundDrawablesWithIntrinsicBounds(0,icons[i],0,0);
        label.setCompoundDrawablePadding(dp(3));
      }
      Motion.press(label);
      label.setOnClickListener(v->choose(n));
      label.setOnFocusChangeListener((v,f)->invalidate());
      addView(label,new LayoutParams(0,LayoutParams.MATCH_PARENT,1f));
    }
    select(initial,false);
  }
  private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
  private float cell(){return (getWidth()-2f*inset)/getChildCount();}
  void preview(float value){
    if(animation!=null)animation.cancel();
    position=DisplayPolicy.clamp(value,getChildCount());
    highlight(Math.round(position));
    stretch=ValueAnimator.areAnimatorsEnabled()?DisplayPolicy.widthFactor(position-(float)Math.floor(position),1):1;
    invalidate();
  }
  // Keep preference drags local even when they start on a child label.
  @Override public boolean dispatchTouchEvent(MotionEvent event){
    if(!isNav && event.getActionMasked()==MotionEvent.ACTION_DOWN)
      getParent().requestDisallowInterceptTouchEvent(true);
    return super.dispatchTouchEvent(event);
  }
  private void choose(int n){
    boolean changed=selected!=n;
    if(!isNav)select(n,true);
    if(changed)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    if(changed||isNav)callback.accept(n);
  }
  private void highlight(int n){
    if(highlighted==n)return;
    highlighted=n;
    for(int i=0;i<getChildCount();i++){
      TextView v=(TextView)getChildAt(i);
      v.setSelected(i==n);
      v.setTextColor(i==n?ink:sub);
      v.setCompoundDrawableTintList(ColorStateList.valueOf(i==n?ink:sub));
    }
  }
  void select(int n,boolean animate) {
    if(animation!=null){animation.cancel();animation=null;}
    selected=n;
    highlight(n);
    if(!animate||!ValueAnimator.areAnimatorsEnabled()||!isLaidOut()){
      position=n;stretch=1;invalidate();return;
    }
    float start=position,delta=n-start,oldWidth=stretch;
    animation=ValueAnimator.ofFloat(0,1);
    animation.setDuration(325);
    animation.setInterpolator(new PathInterpolator(.22f,.78f,.25f,1.09f));
    animation.addUpdateListener(a->{
      float t=(Float)a.getAnimatedValue();
      position=start+delta*t;
      stretch=DisplayPolicy.widthFactor(t,delta)+(oldWidth-1)*(1-t);
      invalidate();
    });
    animation.start();
  }
  @Override protected void onSizeChanged(int w,int h,int ow,int oh){
    super.onSizeChanged(w,h,ow,oh);
    fill.setShader(new LinearGradient(0,0,0,Math.max(1,h),
        dark?new int[]{0xc74d807b,0xe126514f,0xdf2f5b59}:new int[]{0xc1c2f3e7,0xe2beeee2,0xf0ddf8f1},
        null,Shader.TileMode.CLAMP));
  }
  private void bounds(float index,float scale){
    float width=cell()*scale,c=inset+(index+.5f)*cell();
    float left=Math.max(inset,Math.min(getWidth()-inset-width,c-width/2f));
    lens.set(left,inset,left+width,getHeight()-inset);
  }
  @Override protected void onDraw(Canvas c){
    super.onDraw(c);
    if(cell()<=0)return;
    bounds(position,stretch);
    float r=lens.height()/2;
    lens.offset(0,dp(1));edge.setColor(0x22000000);c.drawRoundRect(lens,r,r,edge);
    lens.offset(0,-dp(1));c.drawRoundRect(lens,r,r,fill);
    edge.setColor(dark?0x55ffffff:0xffffffff);c.drawRoundRect(lens,r,r,edge);
    if(!isInTouchMode())for(int i=0;i<getChildCount();i++)if(getChildAt(i).hasFocus()){
      bounds(i,1);edge.setColor(ink);c.drawRoundRect(lens,r,r,edge);
    }
  }
  @Override public boolean onInterceptTouchEvent(MotionEvent ev){
    if(ev.getActionMasked()==MotionEvent.ACTION_DOWN){
      downX=ev.getX();downY=ev.getY();dragging=false;
    }else if(ev.getActionMasked()==MotionEvent.ACTION_MOVE){
      float dx=Math.abs(ev.getX()-downX);
      if(dx>slop && dx>Math.abs(ev.getY()-downY)){
        dragging=true;
        if(animation!=null)animation.cancel();
        getParent().requestDisallowInterceptTouchEvent(true);
        return true;
      }
    }
    return false;
  }
  @Override public boolean onTouchEvent(MotionEvent ev){
    if(!dragging || cell()<=0)return super.onTouchEvent(ev);
    int action=ev.getActionMasked();
    if(action==MotionEvent.ACTION_MOVE){
      position=DisplayPolicy.clamp((ev.getX()-inset)/cell()-.5f,getChildCount());
      if(scrub!=null)scrub.at(position);
      stretch=ValueAnimator.areAnimatorsEnabled()?1.12f:1f;invalidate();
    }else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
      dragging=false;
      getParent().requestDisallowInterceptTouchEvent(false);
      if(action==MotionEvent.ACTION_CANCEL){
        if(isNav)callback.accept(selected);else select(selected,true);
      }else choose(Math.round(DisplayPolicy.clamp((ev.getX()-inset)/cell()-.5f,getChildCount())));
    }
    return true;
  }
  @Override protected void onDetachedFromWindow(){
    if(animation!=null)animation.cancel();
    super.onDetachedFromWindow();
  }
}
