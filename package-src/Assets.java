import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.*;

/** Only the fixed name field of ResTable_package with id 0x7f may change. */
final class Assets {
    static final String ARSC="resources.arsc";
    static final String LATIN="assets/dotsy/Latin.ttf";
    static final Path INPUT=Fork.KIT.resolve("type/NType 82.ttf");
    static final List<String> ADDITIONS=new ArrayList<>(List.of(
        "assets/dotsy/Slab350.ttf",
        "assets/dotsy/Slab350-LICENSE.txt",
        "assets/dotsy/Slab350-NOTICE.txt",
        "assets/dotsy/DotsyMatrix.ttf",
        "assets/dotsy/DotsyText.ttf",
        "assets/dotsy/OFL.txt",
        "assets/dotsy/avatar.jpg",
        "assets/dotsy/cat1.jpg",
        "assets/dotsy/cat2.jpg",
        "assets/dotsy/cat3.jpg",
        "assets/dotsy/geologica-OFL.txt",
        "assets/dotsy/geologica.ttf",
        "assets/dotsy/ibmplexmono-OFL.txt",
        "assets/dotsy/ibmplexmono.ttf",
        "assets/dotsy/inter-OFL.txt",
        "assets/dotsy/inter.ttf",
        "assets/dotsy/jetbrainsmono-OFL.txt",
        "assets/dotsy/jetbrainsmono.ttf",
        "assets/dotsy/montserrat-OFL.txt",
        "assets/dotsy/montserrat.ttf",
        "assets/dotsy/roboto-OFL.txt",
        "assets/dotsy/roboto.ttf",
        "assets/dotsy/unbounded-OFL.txt",
        "assets/dotsy/unbounded.ttf"));
    static { if(Files.isRegularFile(INPUT))ADDITIONS.add(LATIN); }
    static Path source(String name){
        return name.equals(LATIN)?INPUT:Fork.KIT.resolve("resources").resolve(name);
    }
    static void checkLatin()throws Exception{
        if(!ADDITIONS.contains(LATIN)){
            System.out.println("Dotsy UI  /  Roboto Slab 350");return;
        }
        Fork.need(Files.size(INPUT)>0 && Files.size(INPUT)<16*1024*1024,"Проверьте размер "+INPUT);
        java.awt.Font font=java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT,INPUT.toFile());
        Fork.need(font.canDisplayUpTo("Dotsy Mod 0123456789")==-1,"В локальном шрифте нет латиницы или цифр.");
        System.out.println("Dotsy UI  /  "+font.getFontName(Locale.ROOT)+" + Roboto Slab 350");
    }
    static final Path RECORD=Fork.KIT.resolve("proof/patch.sha256");
    static boolean override(String name){return ARSC.equals(name)||ADDITIONS.contains(name);}
    static byte[] read(ZipFile f,String name)throws Exception{
        var e=f.getEntry(name);
        Fork.need(Fork.exact(e,name) && e.getSize()>0 && e.getSize()<=384L*1024*1024,"Не удалось проверить "+name);
        try(var in=f.getInputStream(e)){return in.readAllBytes();}
    }
    static String sha(byte[] b)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
    }
    static String fixTable(byte[] b)throws Exception{
        ByteBuffer data=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
        Fork.need(b.length>=12 && data.getShort(0)==2 && data.getInt(4)==b.length,"Неверная таблица resources.arsc.");
        int pos=Short.toUnsignedInt(data.getShort(2));int found=0;String old="";
        Fork.need(pos>=12,"Повреждён заголовок таблицы ресурсов.");
        while(pos<b.length){
            Fork.need(b.length-pos>=8,"Обрыв секции resources.arsc.");
            int kind=data.getShort(pos),header=Short.toUnsignedInt(data.getShort(pos+2)),size=data.getInt(pos+4);
            Fork.need(header>=8 && size>=header && size<=b.length-pos,"Повреждён раздел resources.arsc.");
            if(kind==0x0200 && header>=268 && data.getInt(pos+8)==127){
                int name=pos+12;
                String raw=new String(b,name,256,StandardCharsets.UTF_16LE);
                int end=raw.indexOf(0);
                old=raw.substring(0,end<0?raw.length():end);
                found++;
            }
            pos+=size;
        }
        Fork.need(found==1,"Не найден единственный пакет ресурсов с ID 0x7f.");
        return old;
    }
    static String prepare(ZipFile base)throws Exception{
        byte[] raw=read(base,ARSC);String previous=fixTable(raw);
        String report="resources.arsc  0x7f  preserved  "+previous;
        System.out.println(report);Files.write(Fork.WORK.resolve(ARSC),raw);
        for(String name:ADDITIONS){
            Fork.need(base.getEntry(name)==null,"Конфликт исходного файла "+name);
            Path to=Fork.WORK.resolve(name);Files.createDirectories(to.getParent());
            Files.copy(source(name),to);
        }
        return report;
    }
    static void verify(ZipFile base,ZipFile out)throws Exception{
        byte[] expected=read(base,ARSC);fixTable(expected);
        Fork.need(Arrays.equals(expected,read(out,ARSC)),"Неверная таблица ресурсов Dotsy 1.1.0. Запустите FIX.cmd.");
        Fork.need(base.getEntry(ARSC).getMethod()==out.getEntry(ARSC).getMethod(),"Изменилось сжатие resources.arsc.");
        for(String name:ADDITIONS)Fork.need(Arrays.equals(read(out,name),Files.readAllBytes(source(name))),"Изменён файл "+name);
    }
    static void patches(boolean copy,Identity id)throws Exception{
        Set<String> names=new HashSet<>();
        for(String line:Files.readAllLines(RECORD)){
            String[] pair=line.split("  ",2);String sub=pair[1];Path from=Fork.KIT.resolve(sub).normalize();
            Fork.need(from.startsWith(Fork.KIT) && names.add(sub) && Files.isRegularFile(from) && sha(Files.readAllBytes(from)).equals(pair[0]),"Распакуйте заново файл "+sub);
            if(copy && sub.startsWith("patch/smali_classes58/") && sub.endsWith(".smali")){
                Path target=Fork.WORK.resolve(sub.substring(6)).normalize();
                Fork.need(target.startsWith(Fork.WORK.resolve(Fork.SMALI)),"Ошибка пути патча.");
                Files.createDirectories(target.getParent());
                Files.writeString(target,Fork.rewrite(Files.readString(from),id));
            }
        }
        Fork.need(names.contains("patch/smali_classes58/dev/dotsy/mod/Home.smali"),"Нет списка патчей 1.1.0.");
    }
}
