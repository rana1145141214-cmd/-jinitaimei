package app.jini.sound;
import java.io.*;
class PcmTest {
 public static void main(String[] args)throws Exception{
  for(int rate:new int[]{8000,44100,48000,96000,192000}){
   for(int ms:new int[]{100,500,1700,18000}){
    int count=0;
    for(int pos=0;pos<rate*24;pos+=1024){
     long ts=pos*1000000L/rate;
     int a=Pcm.frame(3500000-ts,rate,1024),b=Pcm.frame(3500000+1000L*ms-ts,rate,1024);
     count+=b-a;
    }
    if(Math.abs(count-(long)rate*ms/1000)>1)throw new AssertionError(count);
   }
  }
  try(RandomAccessFile f=new RandomAccessFile("out/test.wav","rw")){
    f.setLength(44+48000*4*2);Pcm.finish(f,48000,2);
  }
  System.out.println("20 trim tests passed");
 }
}
