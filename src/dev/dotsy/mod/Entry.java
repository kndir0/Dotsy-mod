package dev.dotsy.mod;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.*;
import android.widget.*;
import java.util.WeakHashMap;

public final class Entry {
    private static final WeakHashMap<Activity,Boolean> owners=new WeakHashMap<>();
    static volatile SharedPreferences prefs;
    public static void init(Context c){
        if(prefs==null && c!=null){
            prefs=c.getSharedPreferences("dotsy_ui_v1",Context.MODE_PRIVATE);
            Dna.sync();
        }
    }
    public static void enter(Activity a){init(a);owners.put(a,true);}
    public static void leave(Activity a){owners.remove(a);}
    public static boolean active(){return android.os.Looper.myLooper()==android.os.Looper.getMainLooper() && !owners.isEmpty();}
    static TextView wordmark(Mono m){
        android.text.SpannableString logo=new android.text.SpannableString("Dotsy Mod");
        logo.setSpan(new android.text.style.ForegroundColorSpan(0xffd71921),6,9,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t=m.label("",48,m.ink);
        Mono.display(t);
        cat.narezany.margyt.DotsyBridge.keep(t);
        t.setText(logo);
        if(android.os.Build.VERSION.SDK_INT>=26){
            t.setMaxLines(1);
            t.setAutoSizeTextTypeUniformWithConfiguration(16,48,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        return t;
    }
    public static View header(Activity a,int top,boolean search){
        Navigator n=(Navigator)a;Mono m=new Mono(a);
        LinearLayout outer=new LinearLayout(a);outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(m.dp(15),top+m.dp(6),m.dp(15),m.dp(4));
        LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ink.key(m,"back","Назад",v->a.onBackPressed()),m.dp(48),m.dp(48));
        Matrix badge=new Matrix(m,Matrix.MARK);badge.setBackgroundColor(0xff000000);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(m.dp(38),m.dp(38));bp.setMargins(m.dp(10),0,m.dp(8),0);
        row.addView(badge,bp);
        TextView brand=m.title("Settings",19);brand.setMinHeight(m.dp(48));brand.setOnClickListener(v->n.dotsyTitle(brand));
        row.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(Ink.key(m,search?"close":"find",search?"Закрыть поиск":"Поиск по настройкам",v->n.dotsySearch()),m.dp(48),m.dp(48));
        outer.addView(row,-1,-2);
        TextView name=wordmark(m);name.setGravity(Gravity.CENTER);name.setOnClickListener(v->n.dotsyTitle(name));
        name.setPadding(0,m.dp(17),0,0);outer.addView(name,-1,-2);
        TextView ver=m.text("v1.0",17);ver.setTextColor(m.low);ver.setGravity(Gravity.CENTER);
        ver.setPadding(0,0,0,m.dp(12));outer.addView(ver,-1,-2);
        if(!search){
            LinearLayout links=new LinearLayout(a);links.setMinimumHeight(m.dp(78));String[] icons={"channel","group","code"},labels={"Channel","Forum","Source"};
            for(int i=0;i<3;i++){
                int k=i;LinearLayout cell=new LinearLayout(a);cell.setOrientation(i==0?0:1);cell.setGravity(Gravity.CENTER);
                cell.setPadding(m.dp(3),m.dp(7),m.dp(3),m.dp(7));cell.setMinimumHeight(m.dp(76));cell.setBackground(i==0?new Glow(m,Glow.PANEL,true):m.box(false));
                TextView text=m.title(labels[k],15);text.setGravity(Gravity.CENTER);
                if(i==0)cell.addView(text,new LinearLayout.LayoutParams(0,-2,1));
                cell.addView(Ink.icon(m,icons[k],i==0?35:28,i==0?m.ink:m.low),m.dp(i==0?40:32),m.dp(36));
                if(i!=0)cell.addView(text,-1,-2);
                cell.setContentDescription(labels[k]);cell.setFocusable(true);cell.setOnClickListener(v->n.dotsyLink(k));
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,i==0?1.4f:1f);if(i>0)p.leftMargin=m.dp(7);links.addView(cell,p);
            }
            outer.addView(links,-1,-2);
        }
        return outer;
    }
    /** Called with the original setting object and extra action supplied by quickChips. */
    public static View chip(Activity a,String icon,String title,boolean checked,Object handler,String help,Runnable extra){
        Mono m=new Mono(a);LinearLayout card=new LinearLayout(a);
        Glow speed="speed".equals(icon)?new Glow(m,Glow.PANEL,checked):null;
        card.setOrientation(LinearLayout.VERTICAL);card.setBackground(speed==null?m.box(false):speed);
        card.setPadding(m.dp(12),m.dp(9),m.dp(12),m.dp(11));card.setFocusable(true);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);
        String glyph="speed".equals(icon)?"bolt":"animation".equals(icon)?"wave":"fast_forward".equals(icon)?"skip":"ghost";
        ImageView sym=Ink.icon(m,glyph,27,m.ink);head.addView(sym,m.dp(28),m.dp(34));
        if(extra!=null)head.addView(Ink.key(m,"gear","Параметры "+title,v->extra.run()),m.dp(37),m.dp(37));
        head.addView(new View(a),new LinearLayout.LayoutParams(0,1,1));
        Matrix toggle=new Matrix(m,Matrix.SWITCH);toggle.on=checked;head.addView(toggle,m.dp(50),m.dp(28));card.addView(head,-1,-2);
        TextView label=m.title("speed".equals(icon)?"Quick Mode":"animation".equals(icon)?"Motion Relief":"fast_forward".equals(icon)?"SponsorBlock":"Ghost",16);label.setGravity(Gravity.BOTTOM|Gravity.START);
        card.addView(label,new LinearLayout.LayoutParams(-1,0,1));
        card.setTag(0x7e0c0651,checked);card.setContentDescription(title+(checked?", включено":", выключено"));
        card.setOnClickListener(v->{
            boolean value=!toggle.on;
            cat.narezany.margyt.DotsyBridge.setQuick(handler,value);toggle.switchTo(value);if(speed!=null)speed.light(value);
            card.setTag(0x7e0c0651,value);card.setContentDescription(title+(value?", включено":", выключено"));card.announceForAccessibility(card.getContentDescription());
        });
        if(help!=null && !help.isEmpty())card.setOnLongClickListener(v->{
            if(!(card.getParent() instanceof LinearLayout) || !(card.getParent().getParent() instanceof LinearLayout))return false;
            LinearLayout host=(LinearLayout)card.getParent().getParent();
            View old=host.findViewWithTag("dotsy-help");
            if(old!=null){host.removeView(old);if(help.contentEquals(((TextView)old).getText()))return true;}
            TextView detail=m.label(help,14,m.low);detail.setPadding(m.dp(8),m.dp(10),m.dp(8),m.dp(10));
            detail.setTag("dotsy-help");detail.setOnClickListener(t->host.removeView(t));host.addView(detail,-1,-2);return true;
        });
        return card;
    }
    /** Translate just group title views. Original labels remain available to search and accessibility. */
    public static void groupTitle(Activity a,TextView view){
        if(!(a instanceof Navigator))return;
        Navigator nav=(Navigator)a;
        CharSequence original=view.getText();
        for(int i=0;i<Home.GROUPS.length;i++){
            if(!android.text.TextUtils.equals(original,nav.dotsyName(Home.GROUPS[i])))continue;
            view.setContentDescription(original);
            view.setText(Home.MENU[i]);Mono.menuStyle(view);break;
        }
    }
    public static void home(Activity a,LinearLayout column){new Home(a,column);}
    public static void bind(Activity a,View root){
        Grid.bind(a,root);
        Interval.startIfEnabled(a.getApplication());
    }
}
