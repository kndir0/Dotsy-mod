package dev.dotsy.mod;

import android.app.Activity;
import android.view.*;
import android.widget.*;
import android.graphics.Typeface;
import android.os.SystemClock;
import cat.narezany.margyt.DotsyBridge;

/** Native child views of SettingsActivity.column, including the nine original groups. */
final class Home {
    final Activity a; final Navigator nav; final Mono m; final LinearLayout list;
    static final String[] MENU={"Feed & Video","Privacy","Profile","Chats & Alerts","Appearance","Tools","Fun","Plugins","About"};
    static final int[] GROUPS={3,9,2,7,1,4,8,6,5};
    Home(Activity a,LinearLayout column){
        this.a=a;nav=(Navigator)a;m=new Mono(a);
        list=vertical();list.setPadding(d(16),0,d(16),d(12));column.addView(list,-1,-2);
        LinearLayout style=vertical();Glow trim=new Glow(m,Glow.EDGE,true);style.setBackground(trim);style.setPadding(d(12),d(4),d(12),d(12));
        list.addView(style,-1,-2);
        LinearLayout line=row(style,52);line.addView(Ink.icon(m,"look",24,m.ink),d(29),d(29));
        TextView title=m.title("Appearance",18);title.setPadding(d(6),0,0,0);line.addView(title,weight());
        TextView pulse=m.title("Pulse",14);line.addView(pulse);
        Matrix motion=new Matrix(m,Matrix.SWITCH);motion.on=Entry.prefs.getBoolean("pulse",true);line.addView(motion,d(56),d(30));
        line.setFocusable(true);line.setContentDescription("Пульс, "+(motion.on?"включено":"выключено"));
        line.setOnClickListener(v->{boolean on=!motion.on;Entry.prefs.edit().putBoolean("pulse",on).apply();motion.switchTo(on);trim.flash();Geometry.pulse(v,on);
            v.setContentDescription("Пульс, "+(on?"включено":"выключено"));v.announceForAccessibility(v.getContentDescription());column.invalidate();});
        LinearLayout palette=new LinearLayout(a);String[] choices={"Dark","Light","System"};
        for(int i=0;i<3;i++){
            int next=i;boolean selected=Entry.prefs.getInt("mono",0)==i;
            TextView key=m.key(choices[i],selected);Mono.menuStyle(key);key.setSelected(selected);key.setTextSize(13);key.setPadding(d(3),d(6),d(3),d(6));
            key.setOnClickListener(v->{if(selected)return;v.setEnabled(false);Entry.prefs.edit().putInt("mono",next).apply();a.recreate();});
            LinearLayout.LayoutParams p=weight();if(i!=0)p.leftMargin=d(6);palette.addView(key,p);
        }
        style.addView(palette,-1,-2);
        LinearLayout sec=row(list,64);sec.addView(m.title("Sections",24));
        Matrix divider=new Matrix(m,Matrix.LINE);LinearLayout.LayoutParams dp=weight();dp.height=d(12);dp.setMargins(d(10),0,d(10),0);sec.addView(divider,dp);
        TextView num=m.text("10",19);Mono.display(num);num.setTextColor(m.low);sec.addView(num);
        LinearLayout first=new LinearLayout(a);list.addView(first,-1,-2);
        first.addView(tile(0,true),new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout pair=vertical();LinearLayout.LayoutParams pp=weight();pp.leftMargin=d(8);first.addView(pair,pp);
        pair.addView(tile(1,false),-1,-2);pair.addView(new View(a),-1,d(8));pair.addView(tile(2,false),-1,-2);
        for(int i=3;i<GROUPS.length;i+=2){
            LinearLayout r=new LinearLayout(a);r.setPadding(0,d(8),0,0);list.addView(r,-1,-2);
            r.addView(tile(i,false),weight());LinearLayout.LayoutParams rp=weight();rp.leftMargin=d(8);r.addView(tile(i+1,false),rp);
        }
        LinearLayout dna=row(list,64);dna.setBackground(m.box(false));dna.setPadding(d(12),d(8),d(12),d(8));
        ((LinearLayout.LayoutParams)dna.getLayoutParams()).topMargin=d(8);
        dna.addView(m.title("Dotsy DNA",18),weight());
        dna.addView(new Dna.Helix(m),d(98),d(34));dna.addView(Ink.icon(m,"go",20,m.low),d(26),d(26));
        dna.setFocusable(true);dna.setContentDescription("Dotsy DNA, оформление и обмен темами");
        dna.setOnClickListener(v->Dna.open(a));
        link(list,"+","Quick Settings",95);
        LinearLayout top=vertical();top.setBackground(m.box(false));top.setPadding(d(14),0,d(14),d(10));list.addView(top,-1,-2);
        toggle(top,"Intro","Волна при открытии меню","boot");
        line(top);cycle(top,"Break","limit",new String[]{"Выкл","5 мин","10 мин","15 мин","30 мин","45 мин"});
        Matrix meter=new Matrix(m,Matrix.LINE);top.addView(meter,-1,d(20));
        int index=Interval.index();
        if(index!=0){
            meter.progress(Interval.clock.time(SystemClock.elapsedRealtime())/(60000f*Trace.MINUTES[index]),Interval.clock.shown);
            TextView reset=m.key("Reset Timer",false);Mono.menuStyle(reset);top.addView(reset,-1,-2);
            reset.setOnClickListener(v->{Interval.reset(a);meter.progress(0,false);reset.setText("Timer Reset");});
        }else{
            float f=DotsyBridge.progress();meter.progress(f<0?0:f,false);
            if(f>=0){
                meter.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                meter.setContentDescription("Позиция видео "+Math.round(f*100)+"%");
            }
        }
        LinearLayout history=row(list,58);
        history.addView(Ink.icon(m,"note",22,m.low),d(36),d(30));
        history.addView(m.title("Time Machine",17),weight());
        history.addView(Ink.icon(m,"go",20,m.low),d(24),d(24));
        history.setFocusable(true);history.setOnClickListener(v->Vinyl.open(a));
        section("Status");
        String[] states=DotsyBridge.status().split("\n");
        LinearLayout health=vertical();health.setPadding(d(14),d(10),d(14),d(10));health.setBackground(m.box(false));
        list.addView(health,-1,-2);
        for(String state:states){
            int pos=state.lastIndexOf(' ');
            if(pos<0)continue;
            LinearLayout r=row(health,39);r.addView(m.label(state.substring(0,pos).trim(),14,m.low),weight());
            r.addView(m.text(state.substring(pos+1),15));
        }
        TextView base=m.label("Dotsy  1.0    /    TikTok  47.9.3",12,m.low);
        base.setPadding(0,d(14),0,d(6));list.addView(base,-1,-2);
        if(Matrix.motion() && Entry.prefs.getBoolean("boot",true)){
            top.setTranslationY(d(6));top.animate().translationY(0).setDuration(280).start();
        }
    }
    View tile(int slot,boolean large){
        int index=Dna.slot(slot,Dna.first);
        String[] glyph={"play","lock","user","chat","look","tune","fun","plugin","info"};
        int group=GROUPS[index];String caption=nav.dotsyName(group);
        LinearLayout r=new LinearLayout(a);r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(large?new Glow(m,Glow.PANEL,true):m.box(false));r.setMinimumHeight(d(64));r.setPadding(d(10),d(9),d(10),d(9));
        if(large)r.setOrientation(LinearLayout.VERTICAL);
        TextView text=m.title(MENU[index],large?18:16);if(large)r.addView(text,-1,-2);else r.addView(text,weight());
        ImageView icon=Ink.icon(m,glyph[index],large?68:22,large?m.line:m.low);
        if(large){LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(d(74),0,1);ip.gravity=Gravity.END;r.addView(icon,ip);}
        else r.addView(icon,d(25),d(27));
        r.setFocusable(true);r.setContentDescription(caption);r.setOnClickListener(v->nav.dotsyOpen(group));return r;
    }
    int d(int n){return m.dp(n);}
    LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,-2,1);}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(LinearLayout host,int height){
        LinearLayout r=new LinearLayout(a);r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(d(height));r.setPadding(0,d(7),0,d(7));host.addView(r,-1,-2);return r;
    }
    void section(String text){
        TextView t=m.title(text,20);t.setPadding(0,d(25),0,d(12));list.addView(t,-1,-2);
    }
    void line(LinearLayout host){View v=new View(a);v.setBackgroundColor(m.line);host.addView(v,-1,Math.max(1,d(1)/2));}
    void link(LinearLayout host,String number,String label,int group){
        LinearLayout r=row(host,58);TextView numberView=m.text(number,14);numberView.setTextColor(m.low);
        r.addView(numberView,d(40),-2);r.addView(m.title(label,18),weight());
        TextView arrow=m.label("→",20,m.low);arrow.setTypeface(Typeface.MONOSPACE);r.addView(arrow);
        r.setFocusable(true);r.setContentDescription(label);r.setOnClickListener(v->nav.dotsyOpen(group));
    }
    void toggle(LinearLayout host,String title,String desc,String key){
        LinearLayout r=row(host,68),copy=vertical();copy.addView(m.title(title,18));copy.addView(m.label(desc,14,m.low));r.addView(copy,weight());
        Matrix sw=new Matrix(m,Matrix.SWITCH);sw.on=Entry.prefs.getBoolean(key,true);r.addView(sw,d(52),d(32));r.setFocusable(true);
        r.setContentDescription(title+", "+desc+(sw.on?", включено":", выключено"));
        r.setOnClickListener(v->{
            Entry.prefs.edit().putBoolean(key,!sw.on).apply();sw.switchTo(!sw.on);
            r.setContentDescription(title+", "+desc+(sw.on?", включено":", выключено"));r.announceForAccessibility(r.getContentDescription());
        });
    }
    void cycle(LinearLayout host,String title,String key,String[] options){
        LinearLayout r=row(host,60);r.addView(m.title(title,18),weight());
        int option=Math.max(0,Math.min(options.length-1,Entry.prefs.getInt(key,0)));
        TextView val=m.label(options[option]+"  →",15,m.ink);r.addView(val);
        r.setFocusable(true);r.setContentDescription(title+", "+options[option]+". Нажмите для смены");
        r.setOnClickListener(v->{
            v.setEnabled(false);Entry.prefs.edit().putInt(key,(option+1)%options.length).apply();
            if("limit".equals(key))Interval.reset(a);
            a.recreate();
        });
    }
}
