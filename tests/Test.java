package app.jini.sound;

import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.ZipFile;

class Test {
    public static void main(String[] args) throws Exception {
        KeyStore ks = KeyStore.getInstance(new File("out/debug.jks"), "android".toCharArray());
        // Use a test PNG independent of the launcher icon, which is a vector drawable.
        byte[] icon = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAIAAAACCAIAAAD91JpzAAAAFklEQVR4nGP8z8DAwMDAxMDAwMDAAAANHQEDasKb6QAAAABJRU5ErkJggg==");
        File apk = new File("out/test.apk");
        Pack.build(new FileInputStream("app/src/main/assets/player.bin"), new File("out/temp.apk"),
                apk, args[0], icon, Files.readAllBytes(Paths.get("out/test.wav")),
                (PrivateKey)ks.getKey("androiddebugkey", "android".toCharArray()),
                (X509Certificate)ks.getCertificate("androiddebugkey"));
        try (ZipFile zip = new ZipFile(apk)) {
            byte[] packed = zip.getInputStream(zip.getEntry("res/drawable/photo.png")).readAllBytes();
            if (!Arrays.equals(icon, packed)) throw new AssertionError("Custom icon changed");
        }
    }
}
