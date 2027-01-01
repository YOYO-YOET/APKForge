package com.yoet.apkforge.mobile;
final class DisplayPolicy {
  static boolean english(String override,String systemLanguage){
    return "en".equals(override) || (!"zh".equals(override) && !"zh".equalsIgnoreCase(systemLanguage));
  }
  static boolean dark(String override,boolean night){
    return "dark".equals(override) || (!"light".equals(override)&&night);
  }
  static float clamp(float position,int count){
    return Math.max(0f,Math.min(count-1f,position));
  }
  static float widthFactor(float fraction,float distance){
    return 1f + (float)Math.sin(Math.PI*fraction)*Math.min(.44f,Math.abs(distance)*.22f);
  }
  static boolean horizontal(float dx,float dy,int slop){
    return Math.abs(dx)>slop && Math.abs(dx)>1.35f*Math.abs(dy);
  }
  // Speed and travel are in dp so the thresholds stay stable on high-density devices.
  static int destination(float start,float current,float speed,float distance,int count){
    int origin=Math.round(start), target=Math.round(current);
    float magnitude=Math.abs(speed);
    if(Math.abs(distance)>=36 && magnitude>=600 && speed*distance>0){
      int jump=magnitude>=4000 && Math.abs(distance)>=128 ? 3 :
          magnitude>=2350 && Math.abs(distance)>=84 ? 2 : 1;
      target=origin+(speed>0 ? jump : -jump);
    }else if(Math.abs(start-origin)<.01f && Math.abs(current-origin)>=.28f){
      target=origin+(current>origin?1:-1);
    }
    return (int)clamp(target,count);
  }
  static int adjacent(int current,int count,float dx){
    return Math.min(count-1,Math.max(0,current+(dx<0?1:dx>0?-1:0)));
  }
  static boolean commit(float offset,int width,float density,long elapsedMs){
    float dp=offset*width/density;
    return offset>=.28f || (dp>=36 && dp>=.55f*Math.max(1,elapsedMs));
  }
}
