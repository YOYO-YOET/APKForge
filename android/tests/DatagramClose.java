import java.net.*;
public class DatagramClose{
 public static void main(String[] args)throws Exception{
  DatagramSocket s=new DatagramSocket(0);
  if(args.length>0)s.setSoTimeout(800);
  Thread t=new Thread(()->{try{s.receive(new DatagramPacket(new byte[128],128));}catch(Exception e){System.out.println("woke: "+e);}});
  t.start();Thread.sleep(400);System.out.println("closing");s.close();t.join(2300);
  System.out.println("alive after close="+t.isAlive());
  System.exit(t.isAlive()?1:0);
 }
}
