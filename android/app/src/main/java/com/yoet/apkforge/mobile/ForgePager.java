package com.yoet.apkforge.mobile;

import android.animation.*;
import android.content.Context;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.Bundle;

/** Four persistent full-width pages. Only the two involved in a slide are visible. */
final class ForgePager extends FrameLayout {
  private final int slop;
  private final float density;
  private float downX,downY,offset;
  private long downTime;
  private boolean blocked,dragging;
  private int index,neighbor=-1;
  private LiquidRail dock;
  private ValueAnimator animation;

  ForgePager(Context context) {
    super(context);
    slop=ViewConfiguration.get(context).getScaledTouchSlop();
    density=getResources().getDisplayMetrics().density;
    setClipChildren(true);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    setLayoutDirection(LAYOUT_DIRECTION_LTR);
  }

  void attach(LiquidRail rail,int initial) {
    dock=rail;
    index=Math.max(0,Math.min(initial,getChildCount()-1));
    rest();
  }

  int index(){return index;}

  private void rest(){
    offset=0;
    neighbor=-1;
    for(int n=0;n<getChildCount();n++){
      View v=getChildAt(n);
      v.setVisibility(n==index?VISIBLE:INVISIBLE);
      v.setImportantForAccessibility(n==index?IMPORTANT_FOR_ACCESSIBILITY_AUTO:IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
      v.setTranslationX(0);
      v.setScaleY(1f);
    }
  }

  private void stopAnimation(){
    if(animation!=null){
      animation.removeAllListeners();
      animation.cancel();
      animation=null;
    }
  }

  private void slide(int from,int to,float amount){
    int direction=Integer.signum(to-from);
    View outgoing=getChildAt(from),incoming=getChildAt(to);
    incoming.setVisibility(VISIBLE);
    outgoing.setTranslationX(-direction*amount*getWidth());
    incoming.setTranslationX(direction*(1-amount)*getWidth());
    float scale=ValueAnimator.areAnimatorsEnabled()?1f-.028f*(float)Math.sin(Math.PI*amount):1f;
    incoming.setScaleY(scale);
    outgoing.setScaleY(scale);
  }

  void show(int target){
    if(target<0||target>=getChildCount())return;
    stopAnimation();
    dragging=false;
    blocked=true;
    rest();
    if(index!=target)settle(target,0,true);
    else dock.select(index,false);
  }

  private void settle(int other,float start,boolean change){
    int from=index;
    if(change)index=other;
    dock.select(index,true);
    if(other<0||other==from||!isLaidOut()||!ValueAnimator.areAnimatorsEnabled()){
      rest();
      return;
    }
    getChildAt(from).setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    slide(from,other,start);
    animation=ValueAnimator.ofFloat(start,change?1:0);
    animation.setDuration(285);
    animation.setInterpolator(new PathInterpolator(.22f,.04f,.14f,1f));
    animation.addUpdateListener(a->slide(from,other,(float)a.getAnimatedValue()));
    animation.addListener(new AnimatorListenerAdapter(){
      @Override public void onAnimationEnd(Animator a){animation=null;rest();}
    });
    animation.start();
  }

  @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
    super.onInitializeAccessibilityNodeInfo(info);
    info.setScrollable(getChildCount()>1);
    if(index>0)info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT);
    if(index+1<getChildCount())info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT);
  }

  @Override public boolean performAccessibilityAction(int action,Bundle arguments){
    if(action==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT.getId() && index>0){
      show(index-1);return true;
    }
    if(action==AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT.getId() && index+1<getChildCount()){
      show(index+1);return true;
    }
    return super.performAccessibilityAction(action,arguments);
  }

  @Override public boolean onInterceptTouchEvent(MotionEvent event){
    switch(event.getActionMasked()){
      case MotionEvent.ACTION_DOWN:
        blocked=animation!=null;
        dragging=false;
        downX=event.getX();downY=event.getY();downTime=event.getEventTime();
        return blocked;
      case MotionEvent.ACTION_POINTER_DOWN:
        blocked=true;
        break;
      case MotionEvent.ACTION_MOVE:
        if(!blocked && getWidth()>0){
          float dx=event.getX()-downX,dy=event.getY()-downY;
          if(DisplayPolicy.horizontal(dx,dy,slop)){
            dragging=true;
            getParent().requestDisallowInterceptTouchEvent(true);
            drag(dx);
            return true;
          }
          if(Math.abs(dy)>slop)blocked=true;
        }
        break;
    }
    return false;
  }

  private void drag(float dx){
    int next=DisplayPolicy.adjacent(index,getChildCount(),dx);
    if(next==index){
      if(neighbor>=0){rest();dock.preview(index);}
      return;
    }
    if(next!=neighbor)rest();
    neighbor=next;
    offset=Math.min(1f,Math.abs(dx)/Math.max(1,getWidth()));
    slide(index,next,offset);
    dock.preview(index+(next-index)*offset);
  }

  @Override public boolean onTouchEvent(MotionEvent event){
    if(!dragging)return blocked||super.onTouchEvent(event);
    int action=event.getActionMasked();
    if(action==MotionEvent.ACTION_MOVE)drag(event.getX()-downX);
    if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
      if(action==MotionEvent.ACTION_UP)drag(event.getX()-downX);
      dragging=false;
      blocked=true;
      getParent().requestDisallowInterceptTouchEvent(false);
      boolean commit=neighbor>=0 && action==MotionEvent.ACTION_UP &&
          DisplayPolicy.commit(offset,getWidth(),density,event.getEventTime()-downTime);
      settle(neighbor,offset,commit);
    }
    return true;
  }

  @Override protected void onDetachedFromWindow(){
    stopAnimation();rest();super.onDetachedFromWindow();
  }
}
