package app.jini.sound;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import java.util.*;

public final class PlayerService extends Service {
    private static final int LIMIT_MS = 18_000;
    private static final int MAX_LAYERS = 8;
    private static final String CHANNEL = "playback";
    private final Handler handler = new Handler(Looper.getMainLooper());
    // All callbacks and service lifecycle methods run on the main thread.
    private final Map<MediaPlayer, Runnable> layers = new LinkedHashMap<>();
    private final AudioAttributes media = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    private AudioFocusRequest focus;
    private AudioManager audio;

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "播放控制", NotificationManager.IMPORTANCE_LOW));
        audio = getSystemService(AudioManager.class);
    }

    private Notification notification() {
        PendingIntent stop = PendingIntent.getService(this, 0,
                new Intent(this, PlayerService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.play).setContentTitle(getString(R.string.title))
                .setContentText("正在播放 · " + Math.max(1, layers.size()) + " 层")
                .setOngoing(true).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(
                        android.graphics.drawable.Icon.createWithResource(this, R.drawable.play),
                        "停止全部", stop).build()).build();
    }

    @Override public int onStartCommand(Intent command, int flags, int startId) {
        if(command!=null && command.hasExtra("slice"))
            command.setData(Uri.parse(command.getStringExtra("slice")));
        if (command == null || "stop".equals(command.getAction()) || command.getData() == null) {
            stopAll();
            return START_NOT_STICKY;
        }
        startForeground(1, notification());
        if (focus == null) {
            focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(media).setOnAudioFocusChangeListener(change -> {
                        if (change < 0) stopAll();
                    }).build();
            if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                focus = null;
                Toast.makeText(this, "当前无法获得音频焦点", Toast.LENGTH_SHORT).show();
                stopAll();
                return START_NOT_STICKY;
            }
        }
        startLayer(command.getData());
        return START_NOT_STICKY;
    }

    private void startLayer(Uri source) {
        if (layers.size() >= MAX_LAYERS) release(layers.keySet().iterator().next());
        MediaPlayer player = new MediaPlayer();
        Runnable timeout = () -> finishLayer(player);
        layers.put(player, timeout);
        handler.postDelayed(timeout, 15000); // Limit preparation time for document providers.
        try {
            player.setAudioAttributes(media);
            player.setDataSource(this, source);
            player.setOnCompletionListener(this::finishLayer);
            player.setOnErrorListener((p, what, extra) -> { failed(p, source); return true; });
            player.setOnPreparedListener(p -> {
                if (!layers.containsKey(p)) return;
                handler.removeCallbacks(timeout);
                try {
                    p.start();
                    handler.postDelayed(timeout, LIMIT_MS);
                } catch (IllegalStateException e) { failed(p, source); }
            });
            player.prepareAsync();
            update();
        } catch (java.io.IOException | RuntimeException e) { failed(player, source); }
    }

    private void failed(MediaPlayer player, Uri source) {
        if (!layers.containsKey(player)) return;
        SharedPreferences prefs = getSharedPreferences("sound", MODE_PRIVATE);
        if (source.toString().equals(prefs.getString("uri", null))) {
            prefs.edit().remove("uri").apply();
            try { getContentResolver().releasePersistableUriPermission(source, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (SecurityException ignored) { /* File may have been removed. */ }
        }
        Toast.makeText(this, "音频无法播放，请长按图标重新选歌", Toast.LENGTH_LONG).show();
        finishLayer(player);
    }

    private void release(MediaPlayer player) {
        Runnable task = layers.remove(player);
        if (task == null) return;
        handler.removeCallbacks(task);
        player.release();
    }

    private void update() {
        float gain = (float) (1 / Math.sqrt(layers.size()));
        for (MediaPlayer p : layers.keySet()) p.setVolume(gain, gain);
        startForeground(1, notification());
    }

    private void finishLayer(MediaPlayer player) {
        if (!layers.containsKey(player)) return;
        release(player);
        if (layers.isEmpty()) stopAll();
        else update();
    }

    private void clear() {
        for (MediaPlayer player : new ArrayList<>(layers.keySet())) release(player);
        if (focus != null) audio.abandonAudioFocusRequest(focus);
        focus = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
    }

    private void stopAll() {
        clear();
        stopSelf();
    }

    @Override public void onDestroy() { clear(); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}
