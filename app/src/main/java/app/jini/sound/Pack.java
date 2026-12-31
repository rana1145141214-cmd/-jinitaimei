package app.jini.sound;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;
import static java.nio.charset.StandardCharsets.*;
import com.android.apksig.ApkSigner;
public final class Pack {
    private static final String BASE="app.jini.p0000000000000000";
    static int find(byte[] data,byte[] pattern) throws IOException {
        outer: for(int i=0;i<=data.length-pattern.length;i++) {
            for(int j=0;j<pattern.length;j++) if(data[i+j]!=pattern[j]) continue outer;
            return i;
        }
        throw new IOException("模板不匹配");
    }
    static byte[] read(InputStream in,int limit) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[16384]; int n;
        while((n=in.read(buf))!=-1){
            if(out.size()+n>limit)throw new IOException("文件过大，请选择较短的音频");
            out.write(buf,0,n);
        }
        return out.toByteArray();
    }
    static void build(InputStream template,File tmp,File output,String title,byte[] icon,byte[] music,
            PrivateKey key,X509Certificate cert) throws Exception {
        String pkg="app.jini.p"+UUID.randomUUID().toString().replace("-","").substring(0,16);
        byte[] label=title.getBytes(UTF_8);
        if(title.trim().isEmpty()||label.length>110||title.indexOf(0)>=0) throw new IOException("请调整名称长度");
        try(ZipInputStream in=new ZipInputStream(template);
            ZipOutputStream out=new ZipOutputStream(new FileOutputStream(tmp))){
            ZipEntry e; int offset=0;
            while((e=in.getNextEntry())!=null){
                String path=e.getName(); byte[] b=read(in,4000000);
                if(path.equals("resources.arsc")||path.equals("AndroidManifest.xml")||path.equals("res/xml/shortcuts.xml")){
                    java.nio.charset.Charset enc=path.startsWith("res/")?UTF_8:UTF_16LE;
                    int p=find(b,BASE.getBytes(enc));
                    byte[] id=pkg.getBytes(enc); System.arraycopy(id,0,b,p,id.length);
                    if(path.equals("resources.arsc")){
                        int start=find(b,"TitlePlaceholder".getBytes(UTF_8));
                        if(b[start-1]!=112)throw new IOException("模板名称空间不匹配");
                        Arrays.fill(b,start,start+112,(byte)0);
                        b[start-2]=(byte)title.length(); b[start-1]=(byte)label.length;
                        System.arraycopy(label,0,b,start,label.length);
                    }
                } else if(path.equals("res/drawable/photo.png")) b=icon;
                else if(path.equals("res/raw/clip.m4a")) b=music;
                ZipEntry z=new ZipEntry(path); z.setTime(1609459200000L);
                CRC32 crc=new CRC32();crc.update(b);z.setCrc(crc.getValue());
                z.setMethod(ZipEntry.STORED);z.setSize(b.length);z.setCompressedSize(b.length);
                offset+=30+path.length();
                int pad=(-offset)&3;
                if(pad!=0){byte[] extra=new byte[4+pad];extra[0]=42;extra[1]=42;extra[2]=(byte)pad;z.setExtra(extra);offset+=extra.length;}
                out.putNextEntry(z);out.write(b);out.closeEntry();offset+=b.length;
            }
        }
        ApkSigner.SignerConfig cfg=new ApkSigner.SignerConfig.Builder("local",key,Collections.singletonList(cert)).build();
        new ApkSigner.Builder(Collections.singletonList(cfg)).setInputApk(tmp).setOutputApk(output)
            .setMinSdkVersion(29).setV1SigningEnabled(false).setV2SigningEnabled(true)
            .setV3SigningEnabled(false).setV4SigningEnabled(false).build().sign();
    }
}
