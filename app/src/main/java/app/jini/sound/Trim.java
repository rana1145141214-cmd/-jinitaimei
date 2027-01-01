package app.jini.sound;
import android.app.*;
import android.widget.*;
import android.media.*;
import android.net.Uri;
import android.view.*;
import java.io.*;
import java.util.Locale;
import java.util.concurrent.*;
final class Trim {
    final Activity host;
    final Uri uri;
    final java.util.function.Consumer<Uri> save;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final SeekBar start,end;
    final TextView range;
    final Button demo,apply;
    final AlertDialog dialog;
    MediaPlayer player;
    boolean closed,adjust;
    static String stamp(int ms){return String.format(Locale.ROOT,"%d:%02d.%d",ms/60000,ms/1000%60,ms/100%10);}
    Trim(Activity a,Uri source,java.util.function.Consumer<Uri> callback){
        host=a;uri=source;save=callback;
        LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(18*a.getResources().getDisplayMetrics().density);box.setPadding(p,p,p,p);
        range=new TextView(a);range.setTextSize(17);range.setText("正在读取音频…");box.addView(range);
        start=slider(box,"起点");end=slider(box,"终点");
        demo=new Button(a);demo.setText("试听片段");box.addView(demo);
        apply=new Button(a);apply.setText("保存并使用");box.addView(apply);
        ScrollView page=new ScrollView(a);page.addView(box);
        dialog=new AlertDialog.Builder(a).setTitle("裁切音乐 · 最长 18 秒").setView(page)
            .setNegativeButton("取消",null).create();
        dialog.setOnDismissListener(d->{closed=true;stop();worker.shutdownNow();});
        dialog.show();enable(false);
        demo.setOnClickListener(v->{if(player!=null)stop();else run(false);});
        apply.setOnClickListener(v->run(true));
        worker.execute(()->{
            MediaMetadataRetriever meta=new MediaMetadataRetriever();
            try{
                meta.setDataSource(a,uri);
                int duration=Integer.parseInt(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
                if(duration<100)throw new IOException();
                a.runOnUiThread(()->{
                    if(closed)return;
                    int max=duration/100;
                    start.setMax(max-1);end.setMax(max);end.setMin(1);end.setProgress(Math.min(max,180));
                    SeekBar.OnSeekBarChangeListener listener=new SeekBar.OnSeekBarChangeListener(){
                        public void onStartTrackingTouch(SeekBar b){}
                        public void onStopTrackingTouch(SeekBar b){}
                        public void onProgressChanged(SeekBar b,int pos,boolean user){
                            if(adjust)return;adjust=true;stop();
                            if(b==start)end.setProgress(Math.max(pos+1,Math.min(end.getProgress(),pos+180)));
                            else start.setProgress(Math.min(pos-1,Math.max(start.getProgress(),pos-180)));
                            adjust=false;show();
                        }
                    };
                    start.setOnSeekBarChangeListener(listener);end.setOnSeekBarChangeListener(listener);
                    show();enable(true);
                });
            }catch(Exception ex){a.runOnUiThread(()->{if(!closed){dialog.dismiss();toast("无法读取时长，请换一个本地音频");}});}
            finally{try{meta.release();}catch(Exception ignored){}}
        });
    }
    SeekBar slider(LinearLayout box,String title){
        TextView t=new TextView(host);t.setText(title);box.addView(t);
        SeekBar b=new SeekBar(host);b.setContentDescription(title);b.setKeyProgressIncrement(1);box.addView(b);
        LinearLayout row=new LinearLayout(host);box.addView(row);
        for(int step:new int[]{-1,1}){
            Button btn=new Button(host);btn.setText(step<0?"− 0.1 秒":"+ 0.1 秒");
            btn.setOnClickListener(v->{if(b.isEnabled())b.incrementProgressBy(step);});
            row.addView(btn,new LinearLayout.LayoutParams(0,-2,1));
        }
        return b;
    }
    void show(){
        int l=start.getProgress()*100,r=end.getProgress()*100;
        range.setText(stamp(l)+"  —  "+stamp(r)+"    共 "+((r-l)/1000.0)+" 秒");
    }
    void enable(boolean v){start.setEnabled(v);end.setEnabled(v);demo.setEnabled(v);apply.setEnabled(v);}
    void toast(String s){Toast.makeText(host,s,Toast.LENGTH_LONG).show();}
    void stop(){if(player!=null){player.release();player=null;}demo.setText("试听片段");}
    void run(boolean commit){
        stop();enable(false);range.setText("正在裁切…");
        int l=start.getProgress()*100,r=end.getProgress()*100;
        worker.execute(()->{
            File file=new File(host.getFilesDir(),"slice-"+java.util.UUID.randomUUID()+".wav");
            try{
                Cutter.cut(host,uri,l,r,file);
                host.runOnUiThread(()->{
                    if(closed||host.isDestroyed()||host.isFinishing()){file.delete();return;}
                    show();enable(true);
                    if(commit){dialog.dismiss();save.accept(Uri.fromFile(file));return;}
                    try{
                        player=new MediaPlayer();
                        try(FileInputStream in=new FileInputStream(file)){player.setDataSource(in.getFD());}
                        player.setOnCompletionListener(p->stop());
                        player.setOnErrorListener((p,w,x)->{stop();toast("无法试听");return true;});
                        player.prepare();player.start();demo.setText("停止试听");
                    }catch(Exception e){stop();toast("无法试听");}finally{file.delete();}
                });
            }catch(Exception e){file.delete();host.runOnUiThread(()->{if(!closed){show();enable(true);toast("无法裁切，请换用本地 MP3、M4A 或 WAV");}});}
        });
    }
}
