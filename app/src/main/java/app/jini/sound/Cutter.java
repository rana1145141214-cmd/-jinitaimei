package app.jini.sound;
import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.ByteBuffer;
final class Cutter {
    static void cut(Context ctx, Uri uri,int start,int end,File file) throws Exception {
        if(start<0||end<=start||end-start>18000) throw new IOException("片段应在 18 秒以内");
        MediaExtractor e=new MediaExtractor();
        MediaCodec codec=null;
        try(RandomAccessFile out=new RandomAccessFile(file,"rw")){
            out.setLength(0); out.seek(44);
            e.setDataSource(ctx,uri,null);
            int track=0;
            while(track<e.getTrackCount()&&!e.getTrackFormat(track).getString("mime").startsWith("audio/"))track++;
            if(track==e.getTrackCount())throw new IOException("找不到音轨");
            e.selectTrack(track);
            MediaFormat fmt=e.getTrackFormat(track);
            long first=Math.max(0,e.getSampleTime()),from=first+start*1000L,to=first+end*1000L;
            e.seekTo(Math.max(first,from-300000),MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            boolean raw="audio/raw".equals(fmt.getString("mime"));
            if(!raw){
                codec=MediaCodec.createDecoderByType(fmt.getString("mime"));
                codec.configure(fmt,null,null,0);codec.start();
            }
            ByteBuffer plain=raw?ByteBuffer.allocateDirect(1048576):null;
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            boolean eos=false;int rate=0,ch=0;
            long deadline=android.os.SystemClock.elapsedRealtime()+60000;
            while(true){
                if(Thread.interrupted()||android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("处理已取消或超时");
                int idx=-1; ByteBuffer data;
                if(raw){
                    if(e.getSampleTime()<0)break;
                    plain.clear();info.presentationTimeUs=e.getSampleTime();
                    info.size=e.readSampleData(plain,0); if(info.size<0)break;
                    data=plain;e.advance();
                }else{
                    if(!eos){
                        int i=codec.dequeueInputBuffer(5000);
                        if(i>=0){
                            long ts=e.getSampleTime();
                            ByteBuffer input=codec.getInputBuffer(i);input.clear();
                            int n=ts<0||ts>=to+300000?-1:e.readSampleData(input,0);
                            if(n<0){codec.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);eos=true;}
                            else{codec.queueInputBuffer(i,0,n,ts,0);e.advance();}
                        }
                    }
                    idx=codec.dequeueOutputBuffer(info,5000);
                    if(idx<0)continue;
                    if(info.size==0||(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)!=0){
                        codec.releaseOutputBuffer(idx,false);
                        if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
                        continue;
                    }
                    data=codec.getOutputBuffer(idx);fmt=codec.getOutputFormat(idx);
                }
                int r=fmt.getInteger("sample-rate"),c=fmt.getInteger("channel-count");
                if(r<8000||r>192000||c<1||c>2||fmt.getInteger("pcm-encoding",2)!=2||
                   (rate!=0&&(r!=rate||ch!=c)))throw new IOException("请换用单声道或立体声音乐");
                rate=r;ch=c;
                int stride=ch*2,frames=info.size/stride;
                int a=Pcm.frame(from-info.presentationTimeUs,rate,frames);
                int b=Pcm.frame(to-info.presentationTimeUs,rate,frames);
                int n=(b-a)*stride;
                if(n>0){
                    byte[] bytes=new byte[n];data.position(info.offset+a*stride);data.get(bytes);out.write(bytes);
                }
                if(!raw)codec.releaseOutputBuffer(idx,false);
                if(b<frames||(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0||out.length()>=44L+rate*stride*18L)break;
            }
            if(rate>0)out.setLength(Math.min(out.length(),44L+(end-start)*(long)rate*ch*2/1000/(ch*2)*(ch*2)));
            if(rate==0||out.length()<44L+(end-start)*(long)rate*ch*2/1000-rate*ch/2)
                throw new IOException("片段不完整，请重选范围");
            Pcm.finish(out,rate,ch);
        }finally{if(codec!=null)codec.release();e.release();}
    }
}
