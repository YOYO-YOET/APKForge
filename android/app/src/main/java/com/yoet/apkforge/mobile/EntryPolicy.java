package com.yoet.apkforge.mobile;

/** Legal consent and release notes are independent of the Android SDK licence. */
final class EntryPolicy {
  static final int NOTICE=1, RELEASE=901;
  enum Screen { RISKS, NEWS, HOME }
  static Screen next(int accepted,int seen){
    if(accepted!=NOTICE)return Screen.RISKS;
    return seen<RELEASE ? Screen.NEWS : Screen.HOME;
  }
}
