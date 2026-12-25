package dev.dotsy.mod;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.util.JsonReader;
import android.util.JsonToken;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import cat.narezany.margyt.DotsyBridge;

/** Only the enumerated presentation choices below cross the document boundary. */
public final class Dna {
    static final int[] COLORS={0xffd71921,0xffff7143,0xffbbdd42,0xff58c6ff,0xffb5a0ff,0xffe6e6e6};
    static final String[] TINT={"Signal","Ember","Lime","Ice","Iris","Chalk"};
    static final String[] FONTS={"dotsyUI","geologica","inter","roboto","montserrat","unbounded","ibmplexmono","jetbrainsmono","DotsyMatrix","DotsyText","keep"};
    static final String[] MODE={"Dark","Light","System"},FORM={"Capsule","Square","Soft"},GAP={"Обычно","Шире","К центру"};
    static final String[] KEYS={"version","mode","accent","font","shape","spacing","first","pulse","intro"};
    static final int[] MAX={1,2,COLORS.length-1,FONTS.length-1,2,2,8,1,1};
    static final int READ=0x6d31,WRITE=0x6d32;
    static final ExecutorService files=Executors.newSingleThreadExecutor();
    static int shape,spacing,first;
    static int radius(){return shape==1?3:shape==2?17:7;}
    static int slot(int pos,int featured){return pos==0?featured:pos==featured?0:pos;}
    static int option(String key,int max){
        int n=Entry.prefs.getInt(key,0);return n<0 || n>max?0:n;
    }
    static void sync(){
        Mono.ALERT=COLORS[option("dna.accent",COLORS.length-1)];
        shape=option("dna.shape",2);spacing=option("dna.spacing",2);first=option("dna.first",8);
    }
    static int[] current(){
        int font=Arrays.asList(FONTS).indexOf(DotsyBridge.font());
        return new int[]{1,option("mono",2),option("dna.accent",COLORS.length-1),font<0?FONTS.length-1:font,shape,spacing,first,
            Entry.prefs.getBoolean("pulse",true)?1:0,Entry.prefs.getBoolean("boot",true)?1:0};
    }
    static String encode(int[] data){
        StringBuilder text=new StringBuilder("{");
        for(int i=0;i<KEYS.length;i++)text.append(i==0?"":",").append('"').append(KEYS[i]).append("\":").append(data[i]);
        return text.append("}").toString();
    }
    static int[] decode(String text)throws IOException{
        int[] data=new int[KEYS.length];Arrays.fill(data,-1);
        if(text.length()>4096)throw new IOException();
        try(JsonReader r=new JsonReader(new StringReader(text))){
            r.setLenient(false);r.beginObject();
            while(r.hasNext()){
                int i=Arrays.asList(KEYS).indexOf(r.nextName());
                if(i<0 || data[i]>=0 || r.peek()!=JsonToken.NUMBER)throw new IOException();
                String raw=r.nextString();
                if(!raw.matches("[0-9]{1,2}"))throw new IOException();
                int value=Integer.parseInt(raw);
                if(value>MAX[i])throw new IOException();
                data[i]=value;
            }
            r.endObject();
            if(r.peek()!=JsonToken.END_DOCUMENT || data[0]!=1)throw new IOException();
            for(int n:data)if(n<0)throw new IOException();
        }catch(RuntimeException invalid){throw new IOException(invalid);}
        return data;
    }
    private static WeakReference<Dna> screen=new WeakReference<>(null);
    final PanelPage page;
    final Mono m;
    final int[] draft;
    final TextView message;
    final TextView[] values=new TextView[KEYS.length];
    final View[] swatches=new View[COLORS.length];
    final Sample sample;
    static void open(Activity a){
        Dna previous=screen.get();
        if(previous!=null && previous.page.dialog.isShowing() && previous.page.a==a)return;
        Dna d=new Dna(a);screen=new WeakReference<>(d);d.page.show();
    }
    Dna(Activity a){
        page=new PanelPage(a,"Dotsy DNA",true);m=page.m;draft=current();
        LinearLayout preview=page.stack();preview.setBackground(m.box(false));preview.setPadding(m.dp(15),m.dp(12),m.dp(15),m.dp(12));
        LinearLayout top=page.row();top.addView(m.title("Preview",18),page.weight());
        page.helix=new Helix(m);top.addView(page.helix,m.dp(104),m.dp(32));preview.addView(top,-1,-2);
        sample=new Sample(m,draft);preview.addView(sample,-1,m.dp(130));page.add(preview,0);
        message=page.tip("");page.add(message,10);
        page.pair(page.key("Импорт",false,v->pick(false)),page.key("Экспорт",false,v->pick(true)));
        page.add(m.title("Accent",19),19);
        LinearLayout palette=page.row();page.add(palette,4);
        for(int i=0;i<COLORS.length;i++){
            int k=i;View dot=new Swatch(a,m,k);dot.setFocusable(true);dot.setContentDescription(TINT[i]);
            dot.setOnClickListener(v->{draft[2]=k;refresh(false);});
            palette.addView(dot,new LinearLayout.LayoutParams(0,m.dp(50),1));swatches[i]=dot;
        }
        LinearLayout block=page.stack();block.setBackground(m.box(false));page.add(block,8);
        choice(block,1,"Тема");choice(block,3,"Шрифт");choice(block,4,"Форма");choice(block,5,"Нижняя панель");
        choice(block,6,"Крупная плитка");choice(block,7,"Pulse");choice(block,8,"Вступление");
        page.add(page.tip("Нажми на строку для смены. В .dotsy сохраняется только оформление. Шрифты, история и данные профиля в файл не попадают."),12);
        page.pair(page.key("Сбросить",false,v->load(new int[]{1,0,0,0,0,0,0,1,1},"Стандартная тема")),page.key("Применить",true,v->apply()));
        if(Entry.prefs.contains("dna.undo"))page.add(page.key("Показать предыдущую тему",false,v->{
            try{load(decode(Entry.prefs.getString("dna.undo","")),"Предыдущая тема");}
            catch(IOException e){page.toast("Не удалось восстановить тему");}
        }),9);
        refresh(false);
    }
    void choice(LinearLayout host,int index,String label){
        LinearLayout r=page.row();r.setMinimumHeight(m.dp(55));r.setPadding(m.dp(12),m.dp(5),m.dp(10),m.dp(5));
        r.addView(m.label(label,15,m.low),page.weight());
        TextView t=m.text("",15);values[index]=t;t.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);r.addView(t,page.weight());
        r.addView(Ink.icon(m,"go",17,m.low),m.dp(22),m.dp(22));
        r.setFocusable(true);r.setOnClickListener(v->{
            draft[index]=(draft[index]+1)%(MAX[index]+1);refresh(false);r.announceForAccessibility(label+" "+t.getText());
        });host.addView(r,-1,-2);
    }
    static String font(int n){return n==FONTS.length-1?"Оставить свой":Details.name(FONTS[n]);}
    void refresh(boolean external){
        String[] names={"",MODE[draft[1]],"",font(draft[3]),FORM[draft[4]],GAP[draft[5]],Home.MENU[draft[6]],draft[7]==1?"Вкл":"Выкл",draft[8]==1?"Вкл":"Выкл"};
        for(int i=1;i<values.length;i++)if(values[i]!=null)values[i].setText(names[i]);
        for(int i=0;i<COLORS.length;i++){
            swatches[i].setSelected(i==draft[2]);swatches[i].invalidate();
        }
        sample.invalidate();
        message.setText((external?"Импорт · ":"")+TINT[draft[2]]+" / "+MODE[draft[1]]+" / "+names[3]+"\n"+
            (Arrays.equals(draft,current())?"Текущая тема":"Предпросмотр. Нажми «Применить» для сохранения."));
    }
    void load(int[] data,String title){
        System.arraycopy(data,0,draft,0,draft.length);refresh(true);page.scroller.scrollTo(0,0);page.toast(title);
    }
    void apply(){
        int[] old=current();
        if(Arrays.equals(draft,old)){page.dialog.dismiss();return;}
        SharedPreferences.Editor e=Entry.prefs.edit().putString("dna.undo",encode(old))
            .putInt("mono",draft[1]).putInt("dna.accent",draft[2]).putInt("dna.shape",draft[4])
            .putInt("dna.spacing",draft[5]).putInt("dna.first",draft[6])
            .putBoolean("pulse",draft[7]==1).putBoolean("boot",draft[8]==1);
        // Unknown personal fonts have no portable ID. Keep the local choice in that case.
        if(draft[3]!=old[3] && draft[3]!=FONTS.length-1)DotsyBridge.selectFont(FONTS[draft[3]]);
        e.apply();sync();page.dialog.dismiss();page.a.recreate();
    }
    void pick(boolean save){
        Intent i=new Intent(save?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(save?"application/octet-stream":"*/*");
        if(save){
            i.putExtra(Intent.EXTRA_TITLE,"Dotsy-"+TINT[draft[2]]+".dotsy");
            Entry.prefs.edit().putString("dna.export",encode(draft)).apply();
        }
        try{page.a.startActivityForResult(i,save?WRITE:READ);}
        catch(RuntimeException missing){page.toast("Нужен системный выбор файлов Android");}
    }
    static int[] read(InputStream stream)throws IOException{
        if(stream==null)throw new IOException();
        byte[] data=new byte[4097];int used=0;
        while(used<data.length){
            int n=stream.read(data,used,data.length-used);if(n<0)break;if(n==0)throw new IOException();used+=n;
        }
        if(used>4096)throw new IOException();
        return decode(new String(data,0,used,StandardCharsets.UTF_8));
    }
    public static boolean result(Activity a,int code,int status,Intent data){
        if(code!=WRITE && code!=READ)return false;
        Entry.init(a);
        String payload=Entry.prefs.getString("dna.export","");
        Entry.prefs.edit().remove("dna.export").apply();
        if(status!=Activity.RESULT_OK || data==null)return true;
        Uri uri=data.getData();
        if(uri==null || !"content".equals(uri.getScheme()))return true;
        ContentResolver resolver=a.getContentResolver();
        files.execute(()->{
            try{
                if(code==WRITE){
                    byte[] bytes=encode(decode(payload)).getBytes(StandardCharsets.UTF_8);
                    try(OutputStream out=resolver.openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException();out.write(bytes);
                    }
                    notify(a,"Файл .dotsy сохранён");
                }else{
                    final int[] result;
                    try(InputStream in=resolver.openInputStream(uri)){result=read(in);}
                    a.runOnUiThread(()->{
                        if(a.isDestroyed() || a.isFinishing())return;
                        open(a);Dna d=screen.get();if(d!=null)d.load(result,"Тема загружена для просмотра");
                    });
                }
            }catch(IOException|RuntimeException fail){notify(a,code==READ?"Не удалось прочитать тему .dotsy":"Не удалось записать файл");}
        });
        return true;
    }
    private static void notify(Activity a,String msg){a.runOnUiThread(()->Toast.makeText(a.getApplicationContext(),msg,Toast.LENGTH_SHORT).show());}

    static final class Swatch extends View{
        final Paint p=new Paint(1);final int index;final Mono m;
        Swatch(Activity a,Mono m,int i){super(a);index=i;this.m=m;}
        protected void onDraw(Canvas c){
            float x=getWidth()*.5f,y=getHeight()*.5f,r=Math.min(Math.min(x,y)-m.dp(4),m.dp(18));
            if(r<=0)return;
            p.setStyle(Paint.Style.FILL);p.setColor(COLORS[index]);c.drawCircle(x,y,r*.81f,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(isSelected()?m.dp(1.7f):1);
            p.setColor(isSelected()?m.ink:m.line);c.drawCircle(x,y,isSelected()?r:r*.81f,p);
        }
    }
    static final class Helix extends View{
        float phase=1;
        final Paint p=new Paint(1);final Mono m;
        Helix(Mono m){super(m.ctx);this.m=m;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),r=Math.min(w/46,h/14);
            for(int i=0;i<=18;i++){
                float x=r+(w-2*r)*i/18f,off=(float)Math.sin(i*Math.PI/6+(1-phase)*(1-phase)*4.7)*h*.33f;
                if(i%2==1){p.setColor(m.line);c.drawLine(x,h/2-off,x,h/2+off,p);}
                p.setColor(m.ink);c.drawCircle(x,h/2+off,r,p);
                p.setColor(Mono.ALERT);c.drawCircle(x,h/2-off,r,p);
            }
        }
    }
    static final class Sample extends View{
        final Paint p=new Paint(1);final Mono m;final int[] a;
        Sample(Mono m,int[] a){super(m.ctx);this.m=m;this.a=a;}
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(),u=Math.min(w/270,h/124);if(u<=0)return;
            int state=c.save();c.translate((w-270*u)/2,(h-124*u)/2);c.scale(u,u);
            boolean dark=a[1]==0 || a[1]==2 && (getResources().getConfiguration().uiMode&48)==32;
            int bg=dark?0xff050505:0xfff6f6f6,ink=dark?Color.WHITE:Color.BLACK;
            int radius=a[4]==0?7:a[4]==1?3:17;
            p.setColor(bg);c.drawRoundRect(0,2,270,122,radius,radius,p);
            p.setColor(ink);p.setTextSize(19);p.setTypeface(TypePair.menu(m.ctx));c.drawText(Home.MENU[a[6]],14,30,p);
            Typeface face=Details.face(m.ctx,FONTS[a[3]]);p.setTypeface(face==null?Mono.body:face);
            p.setTextSize(14);c.drawText("Музыка и видео",14,54,p);
            p.setColor(dark?0xff262626:0xffe0e0e0);int r=a[4]==0?22:radius;
            c.drawRoundRect(7,70,263,114,r,r,p);
            String[] icons={"home","note","add","mail","user"};
            int pitch=a[5]==0?47:a[5]==1?51:41;
            for(int i=0;i<5;i++){
                float x=135+(i-2)*pitch;
                if(i==0){p.setColor(COLORS[a[2]]);c.drawRoundRect(x-18,76,x+18,108,7,7,p);}
                p.setColor(i==0?0xff090909:ink);float[] pts=Symbols.points(icons[i]);
                for(int j=0;j<pts.length;j+=2)c.drawCircle(x+(pts[j]-12)*.88f,92+(pts[j+1]-12)*.88f,.95f,p);
            }
            c.restoreToCount(state);
        }
    }
}
