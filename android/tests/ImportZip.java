package com.yoet.apkforge.mobile;
import java.io.*;
public class ImportZip {
 public static void main(String[] args) throws Exception {
   File zip=new File(args[0]), dir=new File(args[1]), input=new File(dir,"src");
   String sha=Fileset.hash(zip);
   try(Job j=new Job(new File(dir,"report"))){
     Fileset.unpack(j,zip,input,true);
     boolean original=args.length>2 && args[2].equals("original");
     if(args.length>5)j.flavor=args[5];
     if(args.length>4)j.target=args[4];
     if(args.length>2 && args[2].equals("rules")){
       Repair r=new Repair(sha,0);
       r.scan(j,input,null,"");
       System.out.println(r.preview());
       r.apply(input,j);
     }
     Plan p=Plan.auto(j,input,new File(dir,"project"),original,args.length>2 && args[2].equals("rules"));
     if(args.length>3){
       j.repairTests=args[2].equals("rules");
       HostAcceptance.base=new File(args[3]).getCanonicalFile();
       Engine e=HostAcceptance.engine(j);
       e.probe();
       e.build(p,true);
     }
     System.out.println(j.recent());
     if(!sha.equals(Fileset.hash(zip))) throw new AssertionError();
     System.out.println("PASS "+p.app+" "+sha);
   }
 }
}
