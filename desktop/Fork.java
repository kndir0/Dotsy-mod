import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import javax.swing.*;

public final class Fork {
    static final Path ROOT=Path.of(File.separatorChar=='\\'?"C:\\apktool":"apktool").toAbsolutePath().normalize();
    static final Path KIT=ROOT.resolve("dotsy_build"),SRC=ROOT.resolve("margy"),APK=ROOT.resolve("MargyT.apk");
    static final Path WORK=ROOT.resolve("dotsy_margy"),RESULT=ROOT.resolve("dotsy_margy.apk"),TEMP=KIT.resolve("temp-margy");
    static final Path UNSIGNED=TEMP.resolve("unsigned.apk"),KEY=KIT.resolve("dotsy-signing.p12");
    static final String SMALI="smali_classes58",CODE="cat/narezany/margyt",MAN="AndroidManifest.xml";
    static final Pattern DEX=Pattern.compile("classes([1-9][0-9]*)?\\.dex");
    static void need(boolean yes,String message)throws IOException{Identity.need(yes,message);}
    static String sha(Path p)throws Exception{
        byte[] data=Files.readString(p).replace("\r\n","\n").replace("\r","\n").getBytes(StandardCharsets.UTF_8);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
    }
    static void apktool(String... args)throws Exception{
        Files.createDirectories(TEMP);
        var command=new ArrayList<>(List.of(Path.of(System.getProperty("java.home"),"bin",File.separatorChar=='\\'?"java.exe":"java").toString(),
            "-Xmx3g","-Dfile.encoding=UTF-8","-Djava.io.tmpdir="+TEMP,"-jar",KIT.resolve("lib/apktool.jar").toString()));
        command.addAll(Arrays.asList(args));command.addAll(List.of("-j","2","-p",TEMP.resolve("framework").toString()));
        int code=new ProcessBuilder(command).directory(KIT.toFile()).inheritIO().start().waitFor();
        need(code==0,"Apktool завершился с кодом "+code+". См. строки выше.");
    }
    static void preflight(boolean update)throws Exception{
        need(Runtime.version().feature()>=17,"Нужен Temurin JDK 21.");
        need(Files.isRegularFile(APK),"Скопируйте оригинал в "+APK);
        need(Files.isRegularFile(SRC.resolve("apktool.yml")) && Files.isDirectory(SRC.resolve(SMALI)),"Нужна полная распакованная папка "+SRC);
        if(!update)need(!Files.exists(WORK),"Уже есть "+WORK+". Для продолжения существующей сборки используйте build или sign. Для новой копии сначала переименуйте папку.");
        if(!update)need(!Files.exists(RESULT),"Сохраните предыдущий APK под другим именем. Сборщик его не перезаписывает.");
        need(sha(KIT.resolve("proof/patch.sha256")).equals("4f136e258309b19bccb06a04f531000c4349040afcf891fe99a45d14c661a266"),"Требуется комплект Dotsy 1.0.");
        Assets.patches(false,null);
        Assets.checkLatin();
        try(var base=new ZipFile(APK.toFile())){
            new Identity().inspect(Identity.read(base));
            Assets.fixTable(Assets.read(base,Assets.ARSC));
            need(base.getEntry("classes58.dex")!=null,"Нет classes58.dex.");
        }
        for(String line:Files.readAllLines(KIT.resolve("proof/inputs.sha256"))){
            var pair=line.split(" ",2);Path p=SRC.resolve(SMALI).resolve(CODE).resolve(pair[1]);
            need(Files.isRegularFile(p)&&sha(p).equals(pair[0]),"Файл отличается от dotsy_small.zip. Проверьте декодирование Apktool 3.0.3 — "+p);
        }
    }
    static int classCount(Path dex)throws Exception{
        try(InputStream in=Files.newInputStream(dex)){
            byte[] header=in.readNBytes(112);need(header.length==112 && header[0]=='d' && header[1]=='e' && header[2]=='x',"Необычный формат DEX.");
            return ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).getInt(96);
        }
    }
    static String rewrite(String original,Identity id){return original;}
    static void group(Path dex,String dir,Identity id,Path backup)throws Exception{
        Path source=SRC.resolve(dir),dest=WORK.resolve(dir);
        need(Files.isDirectory(source),"Не хватает группы исходников "+source);
        List<Path> list;
        try(var stream=Files.walk(source)){
            list=stream.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.toString().endsWith(".smali")).toList();
        }
        need(list.size()==classCount(dex),"Число классов не совпало с APK в "+source+". Проверьте полноту распаковки.");
        // Filter only the known game classes from the generated project, never delete originals.
        if(dir.equals(SMALI)){
            Path mod=source.resolve(CODE);
            int before=list.size();
            list=list.stream().filter(f->!f.getParent().equals(mod) ||
                !f.getFileName().toString().matches("Party(?:Activity|Battle|Deco|Enemies|Game|Gfx|Input|Rect|Rooms|Screens|Sfx|Story|Text|Tr|Vec|World)?(?:-IA)?(?:[$][A-Za-z0-9_$-]+)?[.]smali")).toList();
            need(before-list.size()==60,"Не совпадает состав классов мини-игры.");
        }
        int updated=0;
        for(var f:list){
            String before=Files.readString(f);String after=rewrite(before,id);
            if(!before.equals(after)){
                Path to=dest.resolve(source.relativize(f));Files.createDirectories(to.getParent());Files.writeString(to,after);updated++;
            }
        }
        if(updated==0 && !dir.equals(SMALI))return;
        for(Path f:list){
            Path to=dest.resolve(source.relativize(f));
            if(!Files.exists(to)){Files.createDirectories(to.getParent());Files.copy(f,to);}
        }
        Files.move(dex,backup.resolve(dex.getFileName()));
        System.out.println(dir+"   исходных классов "+list.size()+", файлов с переименованными ссылками "+updated);
    }
    static void prepare()throws Exception{
        preflight(false);var id=new Identity();
        try(var input=new ZipFile(APK.toFile())){
            id.inspect(Identity.read(input));
            need(input.getEntry("classes58.dex")!=null && input.getEntry("resources.arsc")!=null,"Нужен полный APK.");
        }
        apktool("d","-r","-s",APK.toString(),"-o",WORK.toString());
        Path backup=Files.createTempDirectory(TEMP,"raw-");
        id.edit(WORK.resolve(MAN));id.icon(WORK,KIT);
        String arsc;
        try(var base=new ZipFile(APK.toFile())){arsc=Assets.prepare(base);}
        List<Path> all;try(var stream=Files.list(WORK)){all=stream.sorted().toList();}
        for(Path dex:all){
            var match=DEX.matcher(dex.getFileName().toString());
            if(!match.matches())continue;
            String folder=match.group(1)==null?"smali":"smali_classes"+match.group(1);
            if(folder.equals(SMALI))group(dex,folder,id,backup);
        }
        Assets.patches(true,id);
        Files.writeString(TEMP.resolve("identity-release.txt"),"Dotsy 1.0   com.zhiliaoapp.musically\n"+arsc+
          "\nmanifest.providers="+id.oldProviders.size()+"   permissions="+id.oldPerms.size()+"\ncomponents and callback filters checked\n");
        need(Files.isRegularFile(WORK.resolve(SMALI+"/dev/dotsy/mod/Entry.smali")),"Отсутствует Entry.smali.");
        Files.write(TEMP.resolve("icons.txt"),id.icons);
        Files.writeString(TEMP.resolve("ready.txt"),sha(WORK.resolve(SMALI+"/"+CODE+"/SettingsRow.smali")));
        System.out.println("Подготовлено   "+WORK);
    }
    static void build()throws Exception{
        need(Files.isRegularFile(TEMP.resolve("ready.txt")) && Files.isRegularFile(WORK.resolve(SMALI+"/dev/dotsy/mod/Entry.smali")),"Сначала выполните prepare.");
        need(!Files.exists(RESULT),"Сначала переименуйте предыдущий APK.");
        apktool("b","-f",WORK.toString(),"-o",UNSIGNED.toString());
        repairUnsigned();
    }
    // APK entry names are case-sensitive, and may end in a dot or a space.
    // Never use a filesystem Path to reconstruct an entry name.
    static boolean resource(String name){
        return name.startsWith("res/") || name.startsWith("assets/") ||
               name.startsWith("lib/") || name.equals("resources.arsc");
    }
    static boolean exact(ZipEntry e,String name){
        return e!=null && !e.isDirectory() && e.getName().equals(name);
    }
    static void copyEntry(ZipOutputStream target,ZipFile archive,ZipEntry from,byte[] buffer)throws IOException {
        var entry=new ZipEntry(from.getName());
        entry.setMethod(from.getMethod());
        entry.setSize(from.getSize());
        entry.setCrc(from.getCrc());
        if(from.getTime()>=0)entry.setTime(from.getTime());
        if(from.getMethod()==ZipEntry.STORED)entry.setCompressedSize(from.getSize());
        target.putNextEntry(entry);
        CRC32 crc=new CRC32();
        long total=0;
        try(var stream=archive.getInputStream(from)){
            for(int n;(n=stream.read(buffer))!=-1;){
                target.write(buffer,0,n);
                total+=n;
                crc.update(buffer,0,n);
            }
        }
        target.closeEntry();
        need(total==from.getSize() && crc.getValue()==from.getCrc(),"Ошибка чтения записи APK «"+from.getName()+"»");
    }
    static boolean restoreResources(Path fixed)throws Exception{
        var id=new Identity();
        try(var base=new ZipFile(APK.toFile());var candidate=new ZipFile(UNSIGNED.toFile())){
            id.inspect(Identity.read(base));
            id.verify(Identity.read(candidate));
            Set<String> icons=new HashSet<>(Files.readAllLines(TEMP.resolve("icons.txt")));
            for(String icon:icons){
                need(icon.startsWith("res/") && exact(base.getEntry(icon),icon) && exact(candidate.getEntry(icon),icon),
                     "Не найден изменённый значок Dotsy «"+icon+"». Проверьте проект.");
            }
            int missing=0,changed=0,extra=0;
            for(var entries=base.entries();entries.hasMoreElements();){
                var src=entries.nextElement();String name=src.getName();
                if(src.isDirectory() || !resource(name) || icons.contains(name) || Assets.override(name))continue;
                var cur=candidate.getEntry(name);
                if(!exact(cur,name))missing++;
                else if(src.getSize()!=cur.getSize() || src.getCrc()!=cur.getCrc() || src.getMethod()!=cur.getMethod())changed++;
                else continue;
                if(missing+changed<=6)System.out.println("Восстановление из MargyT.apk   «"+name+"»");
            }
            for(var entries=candidate.entries();entries.hasMoreElements();){
                var e=entries.nextElement();String name=e.getName();
                if(!e.isDirectory() && resource(name) && !Assets.override(name) && !exact(base.getEntry(name),name))extra++;
            }
            if(missing+changed+extra==0)return false;
            System.out.println("Пропущено "+missing+", отличается содержимое или сжатие "+changed+", лишних путей "+extra+".");
            System.out.println("Копирую ресурсы напрямую между APK. Не закрывайте окно.");
            byte[] buffer=new byte[128*1024];
            try(var z=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(fixed),buffer.length))){
                z.setLevel(Deflater.BEST_SPEED);
                // Use Dotsy's manifest, compiled DEX, other entries and selected icons.
                // Original signatures and signing blocks are never copied from the base.
                for(var entries=candidate.entries();entries.hasMoreElements();){
                    var e=entries.nextElement();
                    if(!e.isDirectory() && (!resource(e.getName()) || icons.contains(e.getName()) || Assets.override(e.getName())))
                        copyEntry(z,candidate,e,buffer);
                }
                for(var entries=base.entries();entries.hasMoreElements();){
                    var e=entries.nextElement();
                    if(!e.isDirectory() && resource(e.getName()) && !icons.contains(e.getName()) && !Assets.override(e.getName()))
                        copyEntry(z,base,e,buffer);
                }
            }
            return true;
        }
    }
    static void repairUnsigned()throws Exception{
        need(Files.isRegularFile(UNSIGNED),"Не найден "+UNSIGNED+". Запустите REBUILD.cmd.");
        need(Files.isRegularFile(TEMP.resolve("icons.txt")),"Не найден temp\\icons.txt. Проверьте папку подготовки.");
        Path fixed=Files.createTempFile(TEMP,"recover-",".apk");
        try{
            boolean repaired=restoreResources(fixed);
            try(var file=new ZipFile((repaired?fixed:UNSIGNED).toFile())){check(file);}
            if(!repaired)return;
            // Close all ZIP handles before moving files on Windows.
            Path backup=Files.createTempDirectory(TEMP,"before-repair-").resolve("unsigned.apk");
            Files.move(UNSIGNED,backup);
            try{Files.move(fixed,UNSIGNED);}
            catch(IOException problem){
                try{Files.move(backup,UNSIGNED);}
                catch(IOException rollback){
                    problem.addSuppressed(rollback);
                    System.err.println("Исходная сборка сохранена в "+backup);
                }
                throw problem;
            }
            System.out.println("Ресурсы восстановлены. Предыдущая сборка сохранена в "+backup);
        }finally{Files.deleteIfExists(fixed);}
    }
    static void check(ZipFile out)throws Exception{
        var id=new Identity();
        try(var base=new ZipFile(APK.toFile())){
            id.inspect(Identity.read(base));id.verify(Identity.read(out));Assets.verify(base,out);
            Set<String> icons=new HashSet<>(Files.readAllLines(TEMP.resolve("icons.txt")));
            int keep=0;
            for(var entries=base.entries();entries.hasMoreElements();){
                var old=entries.nextElement();String name=old.getName();
                if(old.isDirectory() || !(resource(name) || DEX.matcher(name).matches()))continue;
                var e=out.getEntry(name);need(exact(e,name),"После сборки потерян файл «"+name+"»");
                var dex=DEX.matcher(name);
                if(dex.matches()){
                    String folder=dex.group(1)==null?"smali":"smali_classes"+dex.group(1);
                    if(Files.isDirectory(WORK.resolve(folder)))continue;
                }
                if(icons.contains(name)){
                    byte[] data=Assets.read(out,name);
                    boolean matches=false;
                    for(String file:List.of("round.png","round.axml","adaptive.axml"))
                        if(Arrays.equals(data,Files.readAllBytes(KIT.resolve("resources").resolve(file))))matches=true;
                    need(matches,"Изменилась иконка "+name);continue;
                }
                if(Assets.override(name))continue;
                need(e.getSize()==old.getSize() && e.getCrc()==old.getCrc(),"Изменился исходный ресурс «"+name+"»");
                if(resource(name))need(e.getMethod()==old.getMethod(),"Изменился способ сжатия «"+name+"»");
                keep++;
            }
            try(var in=out.getInputStream(out.getEntry("classes58.dex"))){
                String dex=new String(in.readAllBytes(),StandardCharsets.ISO_8859_1);
                for(String marker:List.of("Ldev/dotsy/mod/Entry;","Ldev/dotsy/mod/Home;","Ldev/dotsy/mod/Navigator;","dotsyOpen","dotsyHeader","Lcat/narezany/margyt/DotsyBridge;","Lcat/narezany/margyt/SettingsRow;","Lcat/narezany/margyt/PlayerTools;"))
                    need(dex.contains(marker),"Не найдена часть Dotsy "+marker);
                need(!dex.contains("Lcat/narezany/margyt/Party"), "В DEX остался класс мини-игры.");
                for (String required : List.of("Ldev/dotsy/mod/Details;", "@grifftdr", "avatar.jpg", "cat1.jpg", "cat2.jpg", "cat3.jpg",
                        "Unbounded","Geologica","IBM Plex Mono","JetBrains Mono","Inter","Roboto","Montserrat",
                        "https://t.me/dotsymod", "https://t.me/grifftdr?profile",
                        "Ldev/dotsy/mod/Chrome;", "Ldev/dotsy/mod/Symbols;", "Ldev/dotsy/mod/Dna;", "Ldev/dotsy/mod/Recent;", "Ldev/dotsy/mod/ShareEntry;", "Ldev/dotsy/mod/Vinyl;", "dotsyLink"))
                    need(dex.contains(required+"\0"), "Проверьте версию патча. Отсутствует " + required);
                // Old handles and payment hosts are forbidden markers, never destination links.
                for (String retired : List.of("margymods","margytiktok","yoomoney.ru/","boosty.to/","funpay.com/",
                        "Telegram Stars","Send the receipt and the ID","https://t.me/narezany\0"))
                    need(!dex.contains(retired), "В модуле настроек осталась старая ссылка или форма оплаты. Распакуйте свежий комплект и запустите MARGY_PACKAGE.cmd.");
                System.out.println("Проверены адреса @dotsymod и @grifftdr. Старых ссылок на оплату в classes58.dex нет.");
                for(String marker:List.of("Ldev/dotsy/mod/Hud;","Ldev/dotsy/mod/Panel;"))
                    need(!dex.contains(marker),"В APK остался старый интерфейс. Запустите MARGY_PACKAGE.cmd.");
            }
            System.out.println("Сверены манифест, classes58.dex и "+keep+" исходных файлов.");
        }
    }
    static char[] password(){
        var field=new JPasswordField(24);var repeat=new JPasswordField(24);
        boolean fresh=!Files.exists(KEY);
        Object[] prompt=fresh?new Object[]{"Придумайте пароль для нового ключа Dotsy.","От 8 латинских букв, цифр или знаков, без пробелов.",field,"Повторите пароль",repeat,"Сохраните ключ и пароль для обновлений."}:new Object[]{"Введите пароль для "+KEY,field};
        for(;;){
            if(JOptionPane.showConfirmDialog(null,prompt,"Dotsy Mod  /  Подпись",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION)return null;
            char[] p=field.getPassword(),q=repeat.getPassword();
            boolean same=!fresh || Arrays.equals(p,q);Arrays.fill(q,'\0');field.setText("");repeat.setText("");
            if(same){
                try{Signing.checkPass(p);return p;}catch(IOException bad){
                    Arrays.fill(p,'\0');JOptionPane.showMessageDialog(null,bad.getMessage());continue;
                }
            }
            Arrays.fill(p,'\0');JOptionPane.showMessageDialog(null,"Пароли различаются.");
        }
    }
    static Path backup()throws Exception{
        Files.createDirectories(TEMP);
        Path backup=Files.createTempDirectory(KIT,"backup-margy-");
        System.out.println("Предыдущая версия сохраняется в "+backup);
        var moved=new LinkedHashMap<Path,Path>();
        try{
            for(Path path:List.of(WORK,RESULT,UNSIGNED,TEMP.resolve("icons.txt"),TEMP.resolve("ready.txt"),TEMP.resolve("identity-110.txt"),TEMP.resolve("identity-release.txt"))){
                if(!Files.exists(path,LinkOption.NOFOLLOW_LINKS))continue;
                need(!Files.isSymbolicLink(path),"Не перемещаю ссылку "+path);
                Path to=backup.resolve(path.getFileName());Files.move(path,to);moved.put(path,to);
            }
        }catch(Exception failure){
            for(var e:moved.entrySet())try{Files.move(e.getValue(),e.getKey());}catch(Exception err){failure.addSuppressed(err);}
            throw failure;
        }
        return backup;
    }
    static void update()throws Exception{
        preflight(true);
        need(Files.isRegularFile(KEY),"Для обновления верните прежний dotsy-signing.p12 в "+KIT+".");
        char[] pw=password();need(pw!=null,"Подпись отменена. Рабочие файлы на месте.");
        replaceWithUpdate(pw);
    }
    static void replaceWithUpdate(char[] pw)throws Exception{
        try{
            need(Files.isRegularFile(KEY),"Нет прежнего ключа.");
            var cfg=Signing.signing(pw);
            if(Files.isRegularFile(RESULT)){
                var old=new com.android.apksig.ApkVerifier.Builder(RESULT.toFile()).build().verify();
                need(old.isVerified() && old.getSignerCertificates().contains(cfg.getCertificates().get(0)),"Прежний APK подписан другим ключом или повреждён. Рабочие файлы на месте.");
            }
            if(Files.exists(WORK)||Files.exists(RESULT)||Files.exists(UNSIGNED))backup();prepare();build();Signing.sign(pw);
        }finally{Arrays.fill(pw,'\0');}
    }
    public static void main(String[] args)throws Exception{
        try{
            String mode=args.length==0?"all":args[0];
            if(mode.equals("update")){update();return;}
            need(Set.of("prepare","build","repair","sign","verify","all").contains(mode),"Режимы — prepare, build, repair, sign, verify, all.");
            if(mode.equals("prepare")||mode.equals("all"))prepare();
            if(mode.equals("build")||mode.equals("all"))build();
            if(mode.equals("repair"))repairUnsigned();
            if(mode.equals("sign")||mode.equals("all")){
                need(Files.isRegularFile(UNSIGNED)&&!Files.exists(RESULT),"Нет unsigned.apk или уже есть dotsy_margy.apk.");
                if(mode.equals("sign"))repairUnsigned();
                char[] pw=password();need(pw!=null,"Подпись отменена. Для продолжения используйте sign.");
                try{Signing.sign(pw);}finally{Arrays.fill(pw,'\0');}
            }
            if(mode.equals("verify"))Signing.verify(RESULT);
        }catch(Exception e){
            System.err.println("ОШИБКА  "+e.getMessage());e.printStackTrace();System.exit(1);
        }
    }
}
