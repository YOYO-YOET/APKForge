package com.yoet.apkforge.mobile;

import android.animation.*;
import android.view.View;
import android.view.animation.*;

final class Motion {
  static void press(View v){
    if(!ValueAnimator.areAnimatorsEnabled())return;
    StateListAnimator states=new StateListAnimator();
    states.addState(new int[]{android.R.attr.state_pressed,android.R.attr.state_enabled},
        scale(v,.956f,82,new DecelerateInterpolator()));
    states.addState(new int[0],scale(v,1f,300,new OvershootInterpolator(1.65f)));
    v.setStateListAnimator(states);
  }
  private static Animator scale(View target,float scale,long duration,TimeInterpolator easing){
    ObjectAnimator a=ObjectAnimator.ofPropertyValuesHolder(target,
        PropertyValuesHolder.ofFloat(View.SCALE_X,scale),PropertyValuesHolder.ofFloat(View.SCALE_Y,scale));
    a.setDuration(duration);
    a.setInterpolator(easing);
    return a;
  }
  static void enter(View v){
    if(!ValueAnimator.areAnimatorsEnabled())return;
    v.setScaleX(.88f);v.setScaleY(.88f);
    v.animate().scaleX(1).scaleY(1).setDuration(400).setInterpolator(new OvershootInterpolator(1.4f)).start();
  }
}
