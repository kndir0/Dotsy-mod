import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import com.reandroid.arsc.chunk.xml.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.function.Consumer;

final class Signing {
    static final Path KEY=Fork.KEY;
    static void need(boolean b,String m)throws IOException{Fork.need(b,m);}
    static void checkPass(char[] pw)throws IOException{
        need(pw!=null && pw.length>=8,"Задайте пароль от 8 знаков.");
        for(char v:pw) need(v>=33 && v<=126,"Для ключа используйте латинские буквы, цифры и знаки без пробелов.");
    }
    static ApkSigner.SignerConfig signing(char[] pw)throws Exception{
        checkPass(pw);
        if(!Files.exists(KEY)){
            Files.createDirectories(KEY.getParent());
            Path temp=Files.createTempDirectory(Fork.TEMP,"new-"), dest=temp.resolve("signing.p12");
            try{
                var tool=Path.of(System.getProperty("java.home"),"bin",File.separatorChar=='\\'?"keytool.exe":"keytool");
                var process=new ProcessBuilder(tool.toString(),"-genkeypair","-noprompt","-keystore",dest.toString(),"-storetype","PKCS12",
                  "-keyalg","RSA","-keysize","3072","-validity","10000","-alias","dotsy","-dname","CN=Dotsy Local").redirectErrorStream(true).start();
                try(var text=new OutputStreamWriter(process.getOutputStream(),StandardCharsets.US_ASCII)){
                    text.write(pw);text.write('\n');text.write(pw);text.write('\n');
                }
                process.getInputStream().transferTo(OutputStream.nullOutputStream());
                need(process.waitFor()==0 && Files.exists(dest),"keytool не создал ключ. Проверьте установку JDK и права на домашнюю папку.");
                Files.move(dest,KEY);
            }finally{Files.deleteIfExists(dest);Files.deleteIfExists(temp);}
        }
        KeyStore ks=KeyStore.getInstance("PKCS12");
        try(InputStream in=Files.newInputStream(KEY)){ks.load(in,pw);}
        catch(IOException e){throw new IOException("Проверьте пароль существующего ключа "+KEY,e);}
        var key=(PrivateKey)ks.getKey("dotsy",pw);
        var cert=(X509Certificate)ks.getCertificate("dotsy");
        return new ApkSigner.SignerConfig.Builder("DOTSY",key,List.of(cert)).build();
    }
    static void verify(Path output)throws Exception{
        var result=new ApkVerifier.Builder(output.toFile()).build().verify();
        need(result.isVerified() && result.isVerifiedUsingV2Scheme() && result.isVerifiedUsingV3Scheme(),"Подпись не прошла проверку. "+result.getErrors());
        try(var apk=new ZipFile(output.toFile())){Fork.check(apk);}
        System.out.println("Подпись проверена. v1 = "+result.isVerifiedUsingV1Scheme()+", v2 = true, v3 = true.");
        if(!result.getWarnings().isEmpty()){
            System.out.println("Количество предупреждений apksig — "+result.getWarnings().size());
            result.getWarnings().stream().limit(8).forEach(System.out::println);
        }
        try(var in=Files.newInputStream(output)){
            var digest=MessageDigest.getInstance("SHA-256");
            in.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(),digest));
            System.out.println("SHA-256   "+HexFormat.of().formatHex(digest.digest()));
        }
    }
    static void sign(char[] pw)throws Exception{
        var cfg=signing(pw);
        Path signed=Files.createTempFile(Fork.TEMP,"signed-",".apk");
        try{
            new ApkSigner.Builder(List.of(cfg)).setInputApk(Fork.UNSIGNED.toFile()).setOutputApk(signed.toFile())
             .setV4SigningEnabled(false).setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(true)
             .setAlignmentPreserved(false).setLibraryPageAlignmentBytes(16384).build().sign();
            verify(signed);Files.move(signed,Fork.RESULT);
            System.out.println("Ключ обновлений   "+KEY+"\nГотово   "+Fork.RESULT);
        }finally{Files.deleteIfExists(signed);}
    }
}
