package app.jini.sound;
import java.io.*;
import java.nio.*;
final class Pcm {
    static int frame(long deltaUs, int rate, int max) {
        if (deltaUs<=0) return 0;
        if (deltaUs>18000000L) return max;
        return (int)Math.min(max,(deltaUs*rate+999999)/1000000);
    }
    static void finish(RandomAccessFile out,int rate,int channels) throws IOException {
        int size=(int)out.length()-44, stride=channels*2;
        if(size<=0 || size%stride!=0) throw new IOException("没有可用的音频");
        ByteBuffer h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.putInt(0x46464952).putInt(size+36).putInt(0x45564157).putInt(0x20746d66)
         .putInt(16).putShort((short)1).putShort((short)channels).putInt(rate)
         .putInt(stride*rate).putShort((short)stride).putShort((short)16)
         .putInt(0x61746164).putInt(size);
        out.seek(0); out.write(h.array());
    }
}
