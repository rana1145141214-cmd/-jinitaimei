package app.jini.sound;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Icon;
import android.text.InputFilter;
import java.io.File;
import java.io.FileOutputStream;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final int PICK = 10, PICK_ICON = 12;
    private static final String PLAY_SHORTCUT = "app.jini.sound.PLAY_SHORTCUT";
    private EditText shortcutName;
    private SharedPreferences prefs;
    private LinearLayout panel;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("sound", MODE_PRIVATE);
        selectedTrack=prefs.getString("exportClip",null);
        if(state!=null){
            selectedTrack=state.getString("track");pendingTrack=state.getString("pending");pendingName=state.getString("name");
        }
        if (state == null && (Intent.ACTION_MAIN.equals(getIntent().getAction()) || PLAY_SHORTCUT.equals(getIntent().getAction())) && source() != null) {
            play();
        } else {
            settings();
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if(shortcutName!=null)rememberName();
        state.putString("track",selectedTrack);state.putString("pending",pendingTrack);state.putString("name",pendingName);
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

    private Trim editor;
    @Override protected void onDestroy(){
        if(editor!=null)editor.dialog.dismiss();
        super.onDestroy();
    }
    @Override protected void onStop(){
        if(editor!=null)editor.stop();
        super.onStop();
    }
    private void trim(Uri input,boolean exportOnly){
        rememberName();
        stopService(new Intent(this, PlayerService.class));
        editor=new Trim(this,input,clip->{
            if(exportOnly){
                discardExport();
                selectedTrack=clip.toString();prefs.edit().putString("exportClip",selectedTrack).apply();
                showMusic();
                toast("打包时只写入所选片段");
            }else{
                save(clip.toString());
                settings();
                toast("已保存，点桌面图标即可播放");
            }
        });
    }
    private void discardExport(){
        if(selectedTrack!=null && selectedTrack.startsWith("file:"))
            new File(Uri.parse(selectedTrack).getPath()).delete();
        selectedTrack=null;prefs.edit().remove("exportClip").apply();
    }
    private void play() {
        Uri uri = source();
        if (uri == null) { settings(); return; }
        try {
            Intent launch=new Intent(this,PlayerService.class);
            if ("file".equals(uri.getScheme())) launch.putExtra("slice",uri.toString());
            else launch.setData(uri);
            startForegroundService(launch);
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
        logo.setImageResource(R.drawable.portrait);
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
        note.setText("可裁切 0.1 至 18 秒的片段，试听满意后保存。点图标播放，再点可叠加。长按图标，选择「换歌与停止」回到这里。");
        note.setPadding(0, 0, 0, pad);
        panel.addView(note);
        button("停止全部播放", () -> stopService(new Intent(this, PlayerService.class)));

        button("选择音乐并裁切", () -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*")
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(pick, PICK); }
            catch (ActivityNotFoundException e) { toast("找不到系统文件选择器"); }
        });
        if(source()!=null)button("裁切当前音乐",()->trim(source(),false));
        if (bundled() != 0) button("使用内置片段", () -> { save(null); play(); });
        if (source() != null) button("播放当前音乐", this::play);
        customize();

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            button("允许在通知栏停止播放", () ->
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 11));
        }
    }

    private File iconFile() { return new File(getFilesDir(), "shortcut.png"); }

    private static final int EXPORT = 101, MUSIC = 102;
    private String selectedTrack;
    private Button musicButton;
    private String pendingName, pendingTrack;
    private void customize() {
        TextView header = new TextView(this);
        header.setText("自定义名称和图标");
        header.setTextSize(24);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setPadding(0,32,0,16);
        panel.addView(header);
        ImageView preview = new ImageView(this);
        int side = Math.round(84 * getResources().getDisplayMetrics().density);
        Bitmap icon = BitmapFactory.decodeFile(iconFile().getPath());
        if (icon == null) preview.setImageResource(R.drawable.portrait);
        else preview.setImageBitmap(icon);
        panel.addView(preview, side, side);
        shortcutName = new EditText(this);
        shortcutName.setSingleLine(true);
        shortcutName.setHint("应用名称");
        shortcutName.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32)});
        shortcutName.setText(prefs.getString("shortcut_name", getString(R.string.title)));
        panel.addView(shortcutName);
        button("从相册选择图标", () -> {
            rememberName();
            pickFile("image/*",PICK_ICON);
        });
        button("添加到桌面 · 快捷方式", this::pin);
        TextView note=new TextView(this);
        note.setText("快捷方式使用当前播放的音乐，部分桌面会加小角标。想去掉角标？展开下方选项，生成后再安装一次。");
        panel.addView(note);
        LinearLayout main=panel;
        LinearLayout advanced=new LinearLayout(this);
        advanced.setOrientation(LinearLayout.VERTICAL);
        boolean open=selectedTrack!=null;
        advanced.setVisibility(open?0:8);
        Button toggle=new Button(this);
        toggle.setText(open?"收起独立应用选项":"生成独立 APK");
        toggle.setOnClickListener(v -> {
            boolean show=advanced.getVisibility()!=0;
            advanced.setVisibility(show?0:8);
            toggle.setText(show?"收起独立应用选项":"生成独立 APK");
        });
        main.addView(toggle);
        main.addView(advanced);
        panel=advanced;
        musicButton = new Button(this);
        musicButton.setOnClickListener(v -> {rememberName();pickFile("audio/*",MUSIC);});
        panel.addView(musicButton);
        showMusic();
        button("改用内置音乐", () -> {discardExport();showMusic();});
        TextView info=new TextView(this);
        info.setText("每次生成一个新应用。图片居中裁成正方形，选择音频后只打包裁切出的片段，最长 18 秒。请勿分享含私人录音的安装包。");
        info.setTextSize(15);
        panel.addView(info);
        button("生成并保存 APK", () -> {
            pendingName=rememberName();
            pendingTrack=selectedTrack;
            String filename=pendingName.replaceAll("[^\\p{L}\\p{N}._-]","_");
            Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/vnd.android.package-archive").putExtra(Intent.EXTRA_TITLE, filename+".apk");
            try { startActivityForResult(create, EXPORT); }
            catch (ActivityNotFoundException e) { toast("找不到系统文件管理器"); }
        });
        panel=main;
        button("恢复默认名称和图标", () -> {
            prefs.edit().remove("shortcut_name").apply();
            iconFile().delete(); settings();
        });
    }
    private void pickFile(String type,int request) {
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(type)
                .addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), request); }
        catch (ActivityNotFoundException e) {toast("找不到系统文件选择器");}
    }
    private void showMusic(){
        musicButton.setText(selectedTrack==null?"APK 音频 · 选择并裁切（默认内置）":"已裁切 · 重新选择 APK 音频");
    }
    private String rememberName(){
        String name=shortcutName.getText().toString().trim();
        if(name.isEmpty()) name=getString(R.string.title);
        prefs.edit().putString("shortcut_name",name).apply();
        return name;
    }
    private void pin() {
        String name = rememberName();
        ShortcutManager manager = getSystemService(ShortcutManager.class);
        if (manager == null || !manager.isRequestPinShortcutSupported()) {
            toast("当前桌面不支持添加快捷方式");
            return;
        }
        Bitmap bitmap = BitmapFactory.decodeFile(iconFile().getPath());
        Icon icon = bitmap == null ? Icon.createWithResource(this, R.drawable.portrait) : Icon.createWithBitmap(bitmap);
        Intent intent = new Intent(this, MainActivity.class).setAction(PLAY_SHORTCUT);
        ShortcutInfo shortcut = new ShortcutInfo.Builder(this, "custom_sound")
            .setShortLabel(name).setLongLabel(name).setIcon(icon).setIntent(intent).build();
        try {
            if (manager.getPinnedShortcuts().stream().anyMatch(s -> s.getId().equals("custom_sound"))) {
                if (manager.updateShortcuts(java.util.Collections.singletonList(shortcut))) {
                    toast("桌面快捷方式已更新"); return;
                }
            }
            if (!manager.requestPinShortcut(shortcut, null)) toast("桌面未接受添加请求");
            else toast("请在桌面确认添加");
        } catch (RuntimeException e) { toast("无法添加快捷方式，请检查桌面设置"); }
    }

    private void exportPlayer(Uri destination){
        if(pendingName==null){toast("请重新生成");return;}
        String name=pendingName, track=pendingTrack;
        android.app.AlertDialog progress=new android.app.AlertDialog.Builder(this)
            .setMessage("正在本机打包并签名…").setCancelable(false).show();
        new Thread(()->{
            File temp=null,output=null;
            try {
                temp=File.createTempFile("unsigned",".bin",getCacheDir());
                output=File.createTempFile("signed",".apk",getCacheDir());
                byte[] audio;
                try(java.io.InputStream input=track==null?getResources().openRawResource(R.raw.clip):
                        getContentResolver().openInputStream(Uri.parse(track))){
                    audio=Pack.read(input,20000000);
                    if(audio.length==0)throw new java.io.IOException("音频为空");
                }
                Bitmap icon=BitmapFactory.decodeFile(iconFile().getPath());
                if(icon==null){
                    icon=Bitmap.createBitmap(384,384,Bitmap.Config.ARGB_8888);
                    android.graphics.drawable.Drawable d=getDrawable(R.drawable.portrait);
                    d.setBounds(0,0,384,384);d.draw(new android.graphics.Canvas(icon));
                }
                java.io.ByteArrayOutputStream png=new java.io.ByteArrayOutputStream();
                icon.compress(Bitmap.CompressFormat.PNG,100,png);
                String alias="jini_local_apk_v1";
                java.security.KeyStore store=java.security.KeyStore.getInstance("AndroidKeyStore");
                store.load(null);
                if(!store.containsAlias(alias)){
                    java.security.KeyPairGenerator g=java.security.KeyPairGenerator.getInstance("RSA","AndroidKeyStore");
                    g.initialize(new android.security.keystore.KeyGenParameterSpec.Builder(alias,
                        android.security.keystore.KeyProperties.PURPOSE_SIGN|android.security.keystore.KeyProperties.PURPOSE_VERIFY)
                        .setDigests("SHA-256").setSignaturePaddings("PKCS1").setKeySize(2048).build());
                    g.generateKeyPair();
                }
                try(java.io.InputStream template=getAssets().open("player.bin")){
                    Pack.build(template,temp,output,name,png.toByteArray(),audio,
                        (java.security.PrivateKey)store.getKey(alias,null),
                        (java.security.cert.X509Certificate)store.getCertificate(alias));
                }
                if(getPackageManager().getPackageArchiveInfo(output.getPath(),PackageManager.GET_SIGNING_CERTIFICATES)==null)
                    throw new java.io.IOException("系统未能校验安装包");
                try(java.io.InputStream in=new java.io.FileInputStream(output);
                    java.io.OutputStream out=getContentResolver().openOutputStream(destination,"wt")){
                    byte[] buf=new byte[32768];int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);
                }
                runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()){
                    progress.dismiss();
                    new android.app.AlertDialog.Builder(this).setTitle("已保存安装包")
                      .setMessage("在文件管理器打开刚才保存的 APK，按系统提示安装。每次生成的应用都可独立保留。")
                      .setPositiveButton("知道了",null).show();}});
            } catch(Exception | LinkageError ex){
                runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()){
                    progress.dismiss();toast("生成失败："+ex.getClass().getSimpleName()+" "+ex.getMessage());}});
            } finally { if(temp!=null)temp.delete(); if(output!=null)output.delete(); }
        }).start();
    }

    private void importIcon(Uri uri) {
        File tmp = new File(getFilesDir(), "shortcut.tmp");
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri),
                (decoder, info, source) -> {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    double factor = Math.min(1.0, 512.0 / Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,(int)(w*factor)), Math.max(1,(int)(h*factor)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
            int n = Math.min(b.getWidth(), b.getHeight());
            Bitmap square = Bitmap.createBitmap(b, (b.getWidth()-n)/2, (b.getHeight()-n)/2,n,n);
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                if (!square.compress(Bitmap.CompressFormat.PNG,100,out)) throw new java.io.IOException();
            }
            if (!tmp.renameTo(iconFile())) throw new java.io.IOException();
            settings();
        } catch (Exception e) { tmp.delete(); toast("图片读取失败，请换一张"); }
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
        if(old!=null && old.startsWith("file:") && !old.equals(uri)){
            new File(Uri.parse(old).getPath()).delete();
        }else if (old != null && !old.equals(uri)) {
            try { getContentResolver().releasePersistableUriPermission(Uri.parse(old),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION); }
            catch (SecurityException ignored) { /* Access was already revoked. */ }
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result!=RESULT_OK || data==null || data.getData()==null || !"content".equals(data.getData().getScheme()))return;
        if (request==EXPORT){exportPlayer(data.getData());return;}
        if (request==MUSIC){trim(data.getData(),true);return;}
        if (request == PICK_ICON && result == RESULT_OK && data != null && data.getData() != null) { importIcon(data.getData()); return; }
        if(request==PICK)trim(data.getData(),false);
    }
}
