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
  static int adjacent(int current,int count,float dx){
    return Math.min(count-1,Math.max(0,current+(dx<0?1:dx>0?-1:0)));
  }
  static boolean commit(float offset,int width,float density,long elapsedMs){
    float dp=offset*width/density;
    return offset>=.28f || (dp>=36 && dp>=.55f*Math.max(1,elapsedMs));
  }
}
