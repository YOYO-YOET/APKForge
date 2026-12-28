package com.yoet.apkforge.mobile;
import java.io.*;
import java.util.*;
public class ToolsTest {
 public static void main(String[] args)throws Exception{
  File base=new File(args[0]);
  try(Job j=new Job(new File(base,"tooltest"))){
    Setup s=new Setup(base,j);
    for(String file:Arrays.copyOfRange(args,1,args.length))s.local(new FileInputStream(file));
    for(Setup.Part p:Setup.EXTRA){
      Plan.require(Setup.ready(base,p),p.label);
      System.out.println("PASS "+p.label+" "+p.digest);
    }
    j.budget(1400,4,1500);Plan.require(j.heap==560&&j.workers==1,"low");
    j.budget(12000,16,8000);Plan.require(j.heap==2560&&j.workers==3,"high");
    System.out.println("PASS budget profiles");
  }
 }
}
