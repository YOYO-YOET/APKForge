package com.yoet.apkforge.mobile;
public final class DisplayTest {
  static void check(boolean v){ if(!v)throw new AssertionError(); }
  public static void main(String[] args){
    for (boolean night:new boolean[]{true,false}) {
      check(DisplayPolicy.dark("system",night)==night);
      check(DisplayPolicy.dark("dark",night));check(!DisplayPolicy.dark("light",night));
    }
    for (String lang:new String[]{"zh","en","fr","ja"}) {
      check(DisplayPolicy.english("system",lang)!=lang.equals("zh"));
      check(DisplayPolicy.english("en",lang));check(!DisplayPolicy.english("zh",lang));
    }
    for(int count:new int[]{3,4}) {
      check(DisplayPolicy.clamp(-1,count)==0);
      check(DisplayPolicy.clamp(10,count)==count-1);
      for(int i=0;i<=100;i++) {
        float w=DisplayPolicy.widthFactor(i/100f,count-1);
        check(w>=1f && w<=1.45f);
        if(i==0||i==100)check(w==1f);
      }
    }
    for(int i=0;i<4;i++){
      check(DisplayPolicy.adjacent(i,4,-120)==Math.min(3,i+1));
      check(DisplayPolicy.adjacent(i,4,120)==Math.max(0,i-1));
      check(DisplayPolicy.adjacent(i,4,0)==i);
    }
    check(!DisplayPolicy.horizontal(4,0,8));
    check(!DisplayPolicy.horizontal(70,95,8));
    check(DisplayPolicy.horizontal(-90,20,8));
    check(DisplayPolicy.commit(.30f,1080,3,600));
    check(!DisplayPolicy.commit(.23f,1080,3,600));
    check(DisplayPolicy.commit(.15f,1080,3,70));
    check(!DisplayPolicy.commit(.03f,1080,3,10));
    check(DisplayPolicy.destination(0,.46f,5100,162,4)==3);
    check(DisplayPolicy.destination(3,2.8f,-2600,-94,4)==1);
    check(DisplayPolicy.destination(2,2.25f,640,73,4)==3);
    check(DisplayPolicy.destination(1,1.29f,0,97,4)==2);
    check(DisplayPolicy.destination(1,1.07f,4900,24,4)==1);
    check(DisplayPolicy.destination(2.76f,2.2f,0,-190,4)==2);
    check(DisplayPolicy.destination(0,0,-5000,-207,4)==0);
    check(DisplayPolicy.destination(3,3,4500,167,4)==3);
    System.out.println("PASS: one, two and three page flings, partial restart and edge clamping");
    System.out.println("PASS: horizontal gestures, vertical rejection, first/last page, threshold and flick");
    System.out.println("PASS: light/dark system and overrides, locale zh/en/ja/fr and overrides, 3/4 item slide bounds. JVM policy tests only.");
  }
}
