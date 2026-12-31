package app.jini.sound;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final int PICK = 10;
    private SharedPreferences prefs;
    private LinearLayout panel;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("sound", MODE_PRIVATE);
        if (state == null && Intent.ACTION_MAIN.equals(getIntent().getAction()) && source() != null) {
            play();
        } else {
            settings();
        }
    }

    private int bundled() {
        return getResources().getIdentifier("clip", "raw", getPackageName());
    }

    private Uri source() {
        String choice = prefs.getString("uri", null);
        if (choice != null) return Uri.parse(choice);
        int id = bundled();
        return id == 0 ? null : Uri.parse("android.resource://" + getPackageName() + "/" + id);
    }

    private void play() {
        Uri uri = source();
        if (uri == null) { settings(); return; }
        try {
            startForegroundService(new Intent(this, PlayerService.class).setData(uri));
            finish();
        } catch (RuntimeException e) {
            toast("无法启动播放，请重试");
            settings();
        }
    }

    private void settings() {
        ScrollView page = new ScrollView(this);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        panel.setPadding(pad, 3 * pad, pad, 3 * pad);
        page.addView(panel);
        setContentView(page);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.photo);
        panel.addView(logo, 3 * pad, 3 * pad);
        TextView title = new TextView(this);
        title.setText(R.string.title);
        title.setTextSize(30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, pad, 0, pad / 2);
        panel.addView(title);
        TextView note = new TextView(this);
        note.setTextSize(16);
        note.setLineSpacing(0, 1.3f);
        note.setText("默认播放内置原曲，也可以选择自己的音乐。点图标播放前 18 秒，再点可叠加。长按图标，选择「换歌与停止」回到这里。");
        note.setPadding(0, 0, 0, pad);
        panel.addView(note);
        button("选择音乐并播放", () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*")
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(pick, PICK); }
            catch (ActivityNotFoundException e) { toast("找不到系统文件选择器"); }
        });
        if (bundled() != 0) button("使用内置片段", () -> { save(null); play(); });
        if (source() != null) button("播放当前音乐", this::play);
        button("停止全部播放", () -> stopService(new Intent(this, PlayerService.class)));
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            button("允许在通知栏停止播放", () ->
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 11));
        }
    }

    private void button(String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setOnClickListener(v -> action.run());
        panel.addView(button);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    private void save(String uri) {
        String old = prefs.getString("uri", null);
        prefs.edit().putString("uri", uri).apply();
        if (old != null && !old.equals(uri)) {
            try { getContentResolver().releasePersistableUriPermission(Uri.parse(old),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (SecurityException ignored) { /* Access was already revoked. */ }
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (!"content".equals(uri.getScheme())) { toast("请从系统文件选择器选择音频"); return; }
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            save(uri.toString());
            play();
        } catch (SecurityException e) {
            toast("无法保留读取权限，请换一个本地文件");
        }
    }
}

