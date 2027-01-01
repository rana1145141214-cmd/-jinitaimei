package app.jini.sound;
import java.io.*;import java.nio.file.*;import java.security.*;import java.security.cert.X509Certificate;
class Test {
 public static void main(String[] args)throws Exception{
 KeyStore ks=KeyStore.getInstance(new File("out/debug.jks"),"android".toCharArray());
 Pack.build(new FileInputStream("app/src/main/assets/player.bin"),new File("out/temp.apk"),new File("out/test.apk"),args[0], Files.readAllBytes(Paths.get("app/src/main/res/drawable-xxxhdpi/portrait.png")),Files.readAllBytes(Paths.get("out/test.wav")),(PrivateKey)ks.getKey("androiddebugkey","android".toCharArray()),(X509Certificate)ks.getCertificate("androiddebugkey"));
 }}
