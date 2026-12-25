import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;
import java.util.function.Consumer;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

final class Pixel {
    static final String APP="com.zhiliaoapp.musically";
    static final Path ADB=adbPath();
    static Path adbPath(){
        var first=Fork.KIT.resolve("platform-tools/adb.exe");
        for(var f:List.of(first,Fork.KIT.resolve("platform-tools/platform-tools/adb.exe"),Fork.ROOT.resolve("platform-tools/adb.exe")))
            if(Files.isRegularFile(f))return f;
        return first;
    }
    static final Map<String,Pattern> signals=new LinkedHashMap<>();
    static void signal(String key,String regex){signals.put(key,Pattern.compile(regex,Pattern.CASE_INSENSITIVE));}
    static {
        signal("provider","failed to find provider|no content provider|failed to acquire provider|unknown authority|unable to get provider|couldn.t find meta-data for provider");
        signal("resource","Resources[$.]NotFoundException|resource ID #0x0\\b|No package ID|failed to find resource|ResourceType error");
        signal("render","InflateException|Error inflating class|WindowManager[$.]BadTokenException|SurfaceOutOfResourcesException|EGL_BAD_ALLOC");
        signal("runtime","FATAL EXCEPTION|Unable to start activity|Unable to resume activity|Unable to instantiate activity|IllegalStateException|NullPointerException|OutOfMemoryError");
        signal("code","VerifyError|NoSuchMethodError|ClassNotFoundException|IncompatibleClassChangeError|NoClassDefFoundError|IllegalAccessError");
        signal("native","UnsatisfiedLinkError|dlopen failed|Fatal signal [0-9]+|SIGSEGV|SIGABRT");
        signal("permission","Permission Denial|SecurityException");
        signal("dns","UnknownHostException|ERR_NAME_NOT_RESOLVED|Unable to resolve host");
        signal("tls","SSLHandshakeException|SSLPeerUnverifiedException|CertPathValidatorException|ERR_CERT_");
        signal("connection","ConnectException|SocketTimeoutException|ERR_INTERNET_DISCONNECTED|ERR_CONNECTION_|ENETUNREACH|ETIMEDOUT");
        signal("webview","MissingWebViewPackageException|WebViewFactory.*(?:fail|exception)|RenderProcessGone|AwBrowserProcess.*failed");
        signal("login_config","DEVELOPER_ERROR|ApiException: 10(?:\\D|$)|invalid_client|redirect_uri_mismatch");
        signal("dotsy_stack","\\bat dev[.]dotsy[.]mod[.]");
        signal("margy_stack","\\bat cat[.]narezany[.]margyt[.]");
    }
    static void adb(Consumer<String> consume,String... args)throws Exception{
        List<String> command=new ArrayList<>();command.add(ADB.toString());command.addAll(List.of(args));
        Process process=new ProcessBuilder(command).redirectErrorStream(true).start();
        Thread timeout=new Thread(()->{
            try{if(!process.waitFor(40,TimeUnit.SECONDS))process.destroyForcibly();}catch(InterruptedException ignored){}
        });
        timeout.setDaemon(true);timeout.start();
        try(var r=new BufferedReader(new InputStreamReader(process.getInputStream(),StandardCharsets.UTF_8))){
            String line;while((line=r.readLine())!=null)consume.accept(line);
        }finally{if(process.isAlive() && !process.waitFor(3,TimeUnit.SECONDS))process.destroyForcibly();}
        Fork.need(process.waitFor()==0,"ADB не ответил. Подключите один разблокированный Pixel по USB и разрешите отладку.");
    }
    static String one(String regex,String... args)throws Exception{
        String[] result={""};adb(line->{if(line.trim().matches(regex))result[0]=line.trim();},args);
        return result[0];
    }
    static void collect()throws Exception{
        Fork.need(Files.isRegularFile(ADB),"Распакуйте Android SDK Platform-Tools в "+ADB.getParent()+"  https://developer.android.com/tools/releases/platform-tools");
        Fork.need("device".equals(one("device","get-state")),"Проверьте USB и разрешение отладки.");
        String pid=one("[1-9][0-9]{0,8}","shell","pidof","-s",APP);
        Fork.need(!pid.isEmpty(),"Откройте Dotsy Mod и оставьте его на белом экране.");
        String android=one("[0-9]{1,3}","shell","getprop","ro.build.version.sdk");
        Set<String> providers=new HashSet<>();
        for(String line:Files.readAllLines(Fork.KIT.resolve("proof/identity.tsv")).subList(1,24))providers.add(line.split("\\t")[1]);
        Set<String> visible=new HashSet<>();
        adb(line->{for(String key:providers)if(line.contains("["+key+"]"))visible.add(key);},"shell","dumpsys","package",APP);
        int[] focus={0};
        adb(line->{
            if((line.contains("ResumedActivity")||line.contains("mFocusedApp")||line.contains("topResumedActivity")) && line.contains(APP+"/")){
                if(line.contains("com.ss.android.ugc.aweme.main.MainActivity"))focus[0]=1;
                else if(line.contains("cat.narezany.margyt.SettingsActivity"))focus[0]=2;
                else if(focus[0]==0)focus[0]=3;
            }
        },"shell","dumpsys","activity","activities",APP);
        Map<String,Integer> counts=new LinkedHashMap<>();signals.keySet().forEach(k->counts.put(k,0));
        int[] total={0},own={0},old={0};
        adb(line->{
            if(line.startsWith("---------"))return;
            total[0]++;
            signals.forEach((key,p)->{if(p.matcher(line).find())counts.merge(key,1,Integer::sum);});
            if(signals.get("provider").matcher(line).find()){
                if(line.contains(APP+"."))own[0]++;
                if(line.contains("com.zhiliaoapp.musically."))old[0]++;
            }
        },"logcat","--pid="+pid,"-d","-t","3000","-v","brief","*:W");
        boolean same=pid.equals(one("[1-9][0-9]{0,8}","shell","pidof","-s",APP));
        StringBuilder text=new StringBuilder("DOTSY  /  PIXEL  /  diagnostic 1.0\npackage=com.zhiliaoapp.musically\n");
        text.append("android_api=").append(android.isEmpty()?"unknown":android).append("\n");
        text.append("foreground_hint=").append(new String[]{"unknown","MainActivity","SettingsActivity","other"}[focus[0]]).append("\n");
        text.append("process_unchanged=").append(same).append("\n");
        text.append("provider_names_visible=").append(visible.size()).append("/23\n");
        text.append("filtered_lines=").append(total[0]).append("\n");
        counts.forEach((key,n)->text.append(key).append("=").append(n).append("\n"));
        text.append("provider_new_name=").append(own[0]).append("\nprovider_old_name=").append(old[0]).append("\n");
        Path dir=Fork.KIT.resolve("reports");Files.createDirectories(dir);
        Path file=Files.createTempFile(dir,"pixel-",".txt");
        Files.writeString(file,text.toString());
        System.out.println(text);
        if(!same)System.out.println("Процесс перезапустился. Повторите проверку, когда экран снова станет белым.");
        if(total[0]==0)System.out.println("В журнале нет доступных предупреждений процесса. Это не подтверждает исправность.");
        System.out.println("Сохранён только отчёт со счётчиками   "+file);
    }
    // Only classify warnings for our own PID. Do not retain free text or any callback contents.
    static final Map<String,Pattern> loginSignals=new LinkedHashMap<>();
    static {
        loginSignals.put("rate_limit",Pattern.compile("too many (?:login |sign.in |verification )?(?:attempts|requests)|слишком много попыток|(?:http(?:/\\d(?:\\.\\d)?)?|status(?:_code)?|response(?: code)?)[ :=]+429\\b|\\brate[_ -]limit(?:ed| exceeded)\\b",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE));
        loginSignals.put("config",Pattern.compile("DEVELOPER_ERROR|ApiException:\\s*10\\b|\\binvalid_client\\b|\\bunauthorized_client\\b|\\bredirect_uri_mismatch\\b|SIGN_IN_CLIENT_INVALID",Pattern.CASE_INSENSITIVE));
        loginSignals.put("return",Pattern.compile("no stored state|state mismatch|state returned in authorization response|no authorization request|no stored request|authorization flow was cancelled|ActivityNotFoundException|No Activity found to handle Intent|no matching redirect",Pattern.CASE_INSENSITIVE));
        loginSignals.put("cancel",Pattern.compile("SIGN_IN_CANCELLED|SIGN_IN_CANCELED|ApiException:\\s*12501\\b|USER_CANCELED|USER_CANCELLED|Authorization canceled",Pattern.CASE_INSENSITIVE));
        loginSignals.put("services",Pattern.compile("SERVICE_VERSION_UPDATE_REQUIRED|SERVICE_MISSING|SERVICE_DISABLED|Google Play services (?:out of date|not available|is missing)|GooglePlayServicesNotAvailableException",Pattern.CASE_INSENSITIVE));
        loginSignals.put("network",Pattern.compile("NETWORK_ERROR|ApiException:\\s*7\\b|UnknownHostException|ERR_NAME_NOT_RESOLVED|ConnectException|SocketTimeoutException|ERR_INTERNET_DISCONNECTED|ENETUNREACH|ETIMEDOUT",Pattern.CASE_INSENSITIVE));
        loginSignals.put("tls",signals.get("tls"));
        loginSignals.put("webview",signals.get("webview"));
        loginSignals.put("crash",Pattern.compile("FATAL EXCEPTION|Unable to start activity|Unable to resume activity|VerifyError|NoClassDefFoundError",Pattern.CASE_INSENSITIVE));
    }
    static String result(Set<String> seen, String finish, boolean pidChange){
        if(seen.contains("rate_limit"))return "RATE_LIMIT";
        if(seen.contains("config"))return "CONFIG";
        if(seen.contains("services"))return "SERVICES";
        if(seen.contains("crash"))return "CRASH";
        if(pidChange)return "RESTART";
        if(seen.contains("tls"))return "TLS";
        if(seen.contains("network"))return "NETWORK";
        if(seen.contains("webview"))return "WEBVIEW";
        if("1".equals(finish))return "ACTIVITY";
        if(seen.contains("return"))return "RETURN";
        if(seen.contains("cancel"))return "CANCEL";
        return "UNKNOWN";
    }
    static String advice(String key){
        return switch(key){
            case "RATE_LIMIT" -> "В предупреждениях замечен лимит. Останови попытки входа и запросы кода. Дождись указанного срока. Если сообщение остаётся, используй поддержку TikTok. По одному совпадению нельзя определить источник.";
            case "CONFIG" -> "Возможна ошибка регистрации клиента Google. Смена имени пакета не заменит сертификат. Проверь вход в официальном TikTok. Для этого же аккаунта используй уже привязанную почту или телефон.";
            case "SERVICES" -> "Проверь, включены ли Сервисы Google Play. Обнови их и перезапусти Pixel.";
            case "CRASH","RESTART" -> "Возможен перезапуск процесса. Открой Dotsy заново. Если включено «Не сохранять действия», отключи эту настройку и повтори вход.";
            case "TLS" -> "Проверь автоматические дату и время и повтори на обычной сети. Не отключай проверку сертификатов.";
            case "NETWORK" -> "Проверь соединение и попробуй другую сеть. Ошибка могла относиться к другому запросу приложения.";
            case "WEBVIEW" -> "Обнови Chrome и Android System WebView через Google Play и повтори.";
            case "ACTIVITY" -> "В параметрах разработчика отключи «Не сохранять действия», затем заново начни вход в Dotsy.";
            case "RETURN","CANCEL" -> "Закрой старую вкладку входа. Начни вход в Dotsy один раз и выбери Dotsy при возврате. Не открывай параллельно Margy.";
            default -> "В предупреждениях нет однозначной подсказки. Проверь тот же аккаунт в официальном TikTok. См. раздел про вход в GUIDE.html.";
        };
    }
    static void login()throws Exception{
        Fork.need(Files.isRegularFile(ADB),"Нужен adb.exe в "+ADB.getParent()+"   https://developer.android.com/tools/releases/platform-tools");
        Fork.need("device".equals(one("device","get-state")),"Подключи один Pixel и разреши отладку по USB.");
        String pid=one("[1-9][0-9]{0,8}","shell","pidof","-s",APP);
        Fork.need(!pid.isEmpty(),"Открой Dotsy и оставь его на экране после ошибки.");
        String finish=one("[01]","shell","settings","get","global","always_finish_activities");
        String timestamp=one("[0-9]{10,12}","shell","date","+%s");
        Fork.need(!timestamp.isEmpty(),"Не удалось прочитать время на телефоне. Проверь подключение.");
        long end=Long.parseLong(timestamp);
        var seen=new LinkedHashSet<String>();
        Pattern time=Pattern.compile("^\\s*(\\d{10,12})[.]\\d+\\s+");
        int[] count={0};
        adb(line->{
            var match=time.matcher(line);
            if(!match.find())return;
            long instant=Long.parseLong(match.group(1));
            if(instant<end-120 || instant>end)return;
            count[0]++;
            loginSignals.forEach((key,p)->{if(p.matcher(line).find())seen.add(key);});
        },"logcat","--pid="+pid,"-d","-t","2000","-v","epoch","*:W");
        boolean changed=!pid.equals(one("[1-9][0-9]{0,8}","shell","pidof","-s",APP));
        String key=result(seen,finish,changed);
        String safe="DOTSY  /  LOGIN   1.0.5\nresult="+key+"\nflags="+(seen.isEmpty()?"none":String.join(",",seen))+
                "\nprocess_changed_during_check="+changed+"\nalways_finish="+(finish.isEmpty()?"unknown":finish)+
                "\nwarnings_last_120s="+count[0]+"\n";
        Path dir=Fork.KIT.resolve("reports");Files.createDirectories(dir);
        Path file=Files.createTempFile(dir,"login-",".txt");
        Files.writeString(file,safe);
        System.out.println(safe);
        System.out.println("Это подсказка по предупреждениям процесса. Причина ошибки входа может быть другой.");
        System.out.println(advice(key));
        System.out.println("Отчёт без исходных строк журнала   "+file);
    }
    public static void main(String[] args){
        try{if(args.length==1 && "login".equals(args[0]))login();else collect();}catch(Exception ex){System.err.println("ОШИБКА   "+ex.getMessage());System.exit(1);}
    }
}
