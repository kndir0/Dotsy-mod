import com.reandroid.arsc.chunk.TableBlock;
import com.reandroid.arsc.chunk.xml.*;
import com.reandroid.arsc.value.ValueType;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.zip.*;

final class Identity {
    static final String OLD="com.zhiliaoapp.musically", NEW=OLD, TITLE="Dotsy Mod";
    static final String MOD="cat.narezany.margyt.", MAN="AndroidManifest.xml";
    final Set<String> oldProviders=new TreeSet<>(),oldPerms=new TreeSet<>();
    final Set<String> icons=new HashSet<>();
    int iconId,components;
    List<String> routes;
    Map<String,String> owners;
    List<String> authComponents;
    static List<String> auth(AndroidManifestBlock m){
        var out=new ArrayList<String>();
        for(var a:m.listApplicationElementsByTag("activity")){
            var name=attr(a,"name");
            if(!name.startsWith("net.openid.appauth.") && !name.endsWith(".SignInHubActivity"))continue;
            out.add(name+"|"+attr(a,"exported")+"|"+attr(a,"launchMode")+"|"+attr(a,"enabled"));
            for(var i=a.recursiveElements();i.hasNext();){
                var e=i.next();
                out.add(e.getName()+"|"+attr(e,"name")+"|"+attr(e,"scheme")+"|"+attr(e,"host")+"|"+attr(e,"path"));
            }
        }
        return out;
    }
    static List<String> routes(AndroidManifestBlock m){
        var items=new ArrayList<String>();
        for(var it=m.recursiveElements();it.hasNext();){
            var e=it.next();String tag=e.getName();
            if(Set.of("activity","activity-alias","service","receiver","provider","application").contains(tag))
                items.add(tag+" "+attr(e,"name")+" "+attr(e,"targetActivity")+" "+attr(e,"process")+" "+attr(e,"exported"));
            if(tag.equals("data")){
                StringBuilder row=new StringBuilder("data");
                for(String key:List.of("scheme","host","port","path","pathPrefix","pathPattern","mimeType"))row.append('|').append(attr(e,key));
                items.add(row.toString());
            }
        }
        return items;
    }
    static Map<String,String> owners(AndroidManifestBlock m){
        var links=new TreeMap<String,String>();
        for(var e:m.listApplicationElementsByTag("provider"))
            for(String key:attr(e,"authorities").split(";"))links.put(key,attr(e,"name"));
        return links;
    }
    static String attr(ResXmlElement e,String key){
        var a=e.searchAttributeByName(key);return a==null?"":Objects.toString(a.getValueAsString(),"");
    }
    static void need(boolean yes,String message)throws IOException{if(!yes)throw new IOException(message);}
    static AndroidManifestBlock read(ZipFile apk)throws Exception{
        var e=apk.getEntry(MAN);need(e!=null && e.getSize()>0 && e.getSize()<16L<<20,"Нет манифеста APK.");
        try(var in=apk.getInputStream(e)){return AndroidManifestBlock.load(in);}
    }
    static String modVersion(AndroidManifestBlock m){
        for(var e:m.listApplicationElementsByTag("meta-data"))
            if((MOD+"version").equals(attr(e,"name")))return attr(e,"value");
        return "";
    }
    static Set<String> providers(AndroidManifestBlock m)throws IOException{
        var all=new TreeSet<String>();
        for(var e:m.listApplicationElementsByTag("provider"))
            for(var p:attr(e,"authorities").split(";"))need(!p.isBlank() && all.add(p),"Повтор адреса провайдера "+p);
        return all;
    }
    static Set<String> permissions(AndroidManifestBlock m){
        var all=new TreeSet<String>();m.getManifestElement().getElements("permission").forEachRemaining(e->all.add(attr(e,"name")));return all;
    }
    static void removeGame(AndroidManifestBlock m) throws Exception {
        int count=m.getApplicationElement().getElementsCount();
        m.getApplicationElement().removeElementsIf(e->"activity".equals(e.getName()) && (MOD+"PartyActivity").equals(attr(e,"name")));
        need(m.getApplicationElement().getElementsCount()==count-1,"Не найден единственный экран игры в исходном манифесте.");
    }
    void inspect(AndroidManifestBlock m)throws Exception{
        need(OLD.equals(m.getPackageName()) && "47.9.3".equals(m.getVersionName()) && Integer.valueOf(2024709030).equals(m.getVersionCode())
          && "2.5.2".equals(modVersion(m)),"Требуется исходный MargyT 2.5.2 на TikTok 47.9.3 (2024709030).");
        need(!m.isSplit(),"Требуется полный APK.");
        removeGame(m);
        routes=routes(m);owners=owners(m);authComponents=auth(m);
        oldProviders.addAll(providers(m));oldPerms.addAll(permissions(m));
        need(oldProviders.size()==23 && oldPerms.size()==6,"Набор провайдеров или разрешений отличается от dotsy_small.zip.");
        iconId=m.getIconResourceId();components=m.getApplicationElement().getElementsCount();
    }
    void verify(AndroidManifestBlock m)throws Exception{
        need(NEW.equals(m.getPackageName()) && TITLE.equals(m.getApplicationLabelString()),"Неверное имя или пакет.");
        need(routes.equals(routes(m)),"Изменились имена компонентов или маршруты возврата в приложение.");
        need(authComponents.equals(auth(m)),"Изменились компоненты Google или AppAuth. Сборка остановлена.");
        need(owners.equals(owners(m)) && oldProviders.equals(providers(m)) && oldPerms.equals(permissions(m)), "Изменились адреса провайдеров или разрешения.");
        need(components==m.getApplicationElement().getElementsCount() && "2.5.2".equals(modVersion(m)),"Изменился состав компонентов.");
        boolean launcher=false;
        for(var alias:m.listApplicationElementsByTag("activity-alias"))
            if((MOD+"IconDefault").equals(attr(alias,"name")))launcher=TITLE.equals(attr(alias,"label"));
        need(launcher,"Не найдена стандартная иконка запуска.");
    }
    void edit(Path manifest)throws Exception{
        var m=AndroidManifestBlock.load(manifest.toFile());
        removeGame(m);
        need(OLD.equals(m.getPackageName()),"Неверный пакет базы.");
        m.setApplicationLabel(TITLE);
        for(var it=m.recursiveElements();it.hasNext();){
            var label=it.next().searchAttributeByName("label");
            if(label==null || label.getValueType()!=ValueType.STRING)continue;
            String value=label.getValueAsString();
            if(value!=null && value.contains("MargyT"))label.setValueAsString(value.replace("MargyT settings",TITLE).replace("MargyT",TITLE));
        }
        m.refresh();
        byte[] binary=m.getBytes();verify(AndroidManifestBlock.load(new ByteArrayInputStream(binary)));
        Files.write(manifest,binary);
        System.out.println("Исходный пакет и провайдеры сохранены   "+OLD);
    }
    void icon(Path work,Path kit)throws Exception{
        var table=TableBlock.load(work.resolve("resources.arsc").toFile());
        var resource=table.getResource(iconId);
        need(resource!=null,"Не найден ресурс стандартной иконки.");
        var files=resource.getStringValues();
        while(files.hasNext()){
            String name=files.next();
            if(!name.matches("res/[A-Za-z0-9._+/=-]+\\.(xml|png|webp|jpg|jpeg)"))continue;
            Path base=work.resolve("unknown").toAbsolutePath().normalize();
            Path dest=base.resolve(name).normalize();
            if(!dest.startsWith(base)||!Files.isRegularFile(dest))continue;
            Files.copy(kit.resolve("resources").resolve(name.endsWith(".xml")?"logo.axml":"dotsy.png"),dest,StandardCopyOption.REPLACE_EXISTING);
            icons.add(name);
        }
        System.out.println(icons.isEmpty()?"Внимание. Стандартная иконка не найдена в таблице путей. Сохранена исходная.":"Обновлён значок Dotsy для "+icons.size()+" вариантов экрана.");
    }
}
