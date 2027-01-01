package com.yoet.apkforge.mobile;

import android.animation.*;
import android.content.Context;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** A fractional page coordinate drives both the viewport and the dock, even across interruptions. */
final class ForgePager extends FrameLayout {
  private final int slop;
  private final float density;
  private float downX, downY, position, anchor;
  private boolean vertical, dragging, interrupted;
  private int index;
  private LiquidRail dock;
  private ValueAnimator animation;
  private VelocityTracker velocity;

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
    dock.scrub=value->{ stopAnimation(); move(value); };
    index=(int)DisplayPolicy.clamp(initial,getChildCount());
    rest();
  }

  int index(){return index;}

  private void rest(){
    move(index);
    dock.select(index,false);
    for(int n=0;n<getChildCount();n++)
      getChildAt(n).setImportantForAccessibility(n==index ? IMPORTANT_FOR_ACCESSIBILITY_AUTO
          : IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
  }

  private void stopAnimation(){
    if(animation!=null){
      animation.removeAllListeners();
      animation.cancel();
      animation=null;
    }
  }

  private void move(float value){
    position=DisplayPolicy.clamp(value,getChildCount());
    float fraction=position-(float)Math.floor(position);
    float scale=ValueAnimator.areAnimatorsEnabled()?1f-.016f*(float)Math.sin(Math.PI*fraction):1f;
    for(int n=0;n<getChildCount();n++){
      View child=getChildAt(n);
      float distance=n-position;
      if(Math.abs(distance)>=1){child.setVisibility(INVISIBLE); continue;}
      child.setTranslationX(distance*getWidth());
      child.setScaleY(scale);
      child.setVisibility(VISIBLE);
    }
    dock.preview(position);
  }

  @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
    super.onSizeChanged(w,h,oldw,oldh);
    if(dock!=null)move(position);
  }

  void show(int target){
    if(target<0||target>=getChildCount())return;
    stopAnimation();
    if(dragging && getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
    dragging=interrupted=false;
    vertical=true;
    index=target;
    float distance=Math.abs(target-position);
    if(distance<.001f||!isLaidOut()||!ValueAnimator.areAnimatorsEnabled()){
      rest();
      return;
    }
    animation=ValueAnimator.ofFloat(position,index);
    animation.setDuration(Math.min(358,165+Math.round(94*distance)));
    animation.setInterpolator(new PathInterpolator(.18f,.66f,.21f,1f));
    animation.addUpdateListener(a->move((float)a.getAnimatedValue()));
    animation.addListener(new AnimatorListenerAdapter(){
      @Override public void onAnimationEnd(Animator a){
        animation=null;
        rest();
        sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED);
      }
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

  private void releaseTracker(){
    if(velocity!=null){velocity.recycle();velocity=null;}
  }

  @Override public boolean dispatchTouchEvent(MotionEvent event){
    int action=event.getActionMasked();
    if(action==MotionEvent.ACTION_DOWN){
      releaseTracker();
      velocity=VelocityTracker.obtain();
      downX=event.getX(); downY=event.getY();
      vertical=dragging=false;
      interrupted=animation!=null;
      if(interrupted)stopAnimation();
      anchor=position;
    }
    if(velocity!=null)velocity.addMovement(event);
    boolean handled=super.dispatchTouchEvent(event);
    if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)releaseTracker();
    return handled;
  }

  private void track(MotionEvent event){
    float dx=event.getX()-downX,dy=event.getY()-downY;
    if(!dragging && !vertical && getWidth()>0){
      if(DisplayPolicy.horizontal(dx,dy,slop)){
        dragging=true;
        getParent().requestDisallowInterceptTouchEvent(true);
      }else if(Math.abs(dy)>slop)vertical=true;
    }
    if(dragging)move(anchor-dx/Math.max(1,getWidth()));
  }

  @Override public boolean onInterceptTouchEvent(MotionEvent event){
    switch(event.getActionMasked()){
      case MotionEvent.ACTION_DOWN:return interrupted;
      case MotionEvent.ACTION_POINTER_DOWN:vertical=true;break;
      case MotionEvent.ACTION_MOVE:track(event);return dragging;
    }
    return false;
  }

  @Override public boolean onTouchEvent(MotionEvent event){
    int action=event.getActionMasked();
    if(action==MotionEvent.ACTION_MOVE)track(event);
    if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
      int target=index;
      if(dragging && action==MotionEvent.ACTION_UP){
        track(event);
        float speed=0;
        if(velocity!=null){
          velocity.computeCurrentVelocity(1000);
          speed=-velocity.getXVelocity()/density;
        }
        target=DisplayPolicy.destination(anchor,position,speed,(downX-event.getX())/density,getChildCount());
      }
      if(dragging||interrupted)show(target);
      vertical=true;
    }
    return true;
  }

  @Override protected void onDetachedFromWindow(){
    releaseTracker();
    stopAnimation();
    if(dock!=null)rest();
    super.onDetachedFromWindow();
  }
}
