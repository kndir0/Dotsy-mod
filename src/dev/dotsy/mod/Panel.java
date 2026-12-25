package dev.dotsy.mod;

import android.app.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import android.os.SystemClock;
import cat.narezany.margyt.DotsyBridge;

final class Panel {
    final Activity a;
    final Hud hud;
    final Mono m;
    final Dialog dialog;
    final LinearLayout list;
    final ScrollView scroll;
    boolean recreate;
    static void show(Activity a,Hud h){
        if(!a.isFinishing() && !a.isDestroyed() && (h==null || h.panel==null))new Panel(a,h,0);
    }
    Panel(Activity activity,Hud h,int offset){
        a=activity;hud=h;m=new Mono(a);
        dialog=new Dialog(a,android.R.style.Theme_Material_Dialog_NoActionBar);
        if(h!=null)h.panel=dialog;
        scroll=new ScrollView(a);list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(m.dp(18),m.dp(12),m.dp(18),m.dp(18));scroll.setBackground(m.box(false));scroll.addView(list,-1,-2);
        dialog.setContentView(scroll);
        LinearLayout head=new LinearLayout(a);head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(m.label("DOTSY  /  MOD",20,m.ink),new LinearLayout.LayoutParams(0,-2,1));
        TextView x=m.key("×",false);x.setContentDescription("Закрыть");x.setOnClickListener(v->dialog.dismiss());
        head.addView(x,m.dp(48),m.dp(48));list.addView(head,-1,-2);
        list.addView(new Matrix(m,Matrix.DECK),-1,m.dp(78));
        section("01   ИНТЕРФЕЙС");
        cycle("MONO","Палитра меню и шкалы","mono",new String[]{"Чёрная","Белая","Система"});
        toggle("GRID","Стиль Dotsy в настройках Margy","style",true);
        toggle("PULSE","Волна и пульсация точек","pulse",true);
        toggle("IGNITE","Заставка на первом открытии","boot",true);
        section("02   ГЛАВНЫЙ ЭКРАН");
        toggle("TRACE","Шкала текущего ролика","trace",true);
        cycle("DOCK","Кнопка D. Удержание включает шторку","dock",new String[]{"Слева","Справа","Скрыть"});
        note("VEIL закрывает изображение. Звук остаётся. Удерживайте шторку, чтобы вернуться. Меню доступно и в настройках мода.");
        cycle("INTERVAL","Напомнить об отдыхе","limit",new String[]{"Выкл","5 мин","10 мин","15 мин","30 мин","45 мин"});
        TextView reset=m.key("СБРОСИТЬ ТАЙМЕР",false);
        reset.setOnClickListener(v->{Entry.clock.reset(SystemClock.elapsedRealtime());reset.setText("ТАЙМЕР СБРОШЕН");});list.addView(reset,-1,-2);
        section("03   SIGNAL  /  MARGYT");
        note(DotsyBridge.status());
        note("Показаны настройки MargyT. Они не подтверждают результат на сервере. Знак ? означает, что состояние недоступно.");
        TextView save=m.key("ГОТОВО",true);save.setOnClickListener(v->dialog.dismiss());list.addView(save,-1,-2);
        dialog.setOnDismissListener(d->{
            if(hud!=null){hud.panel=null;if(hud.running){hud.refresh();hud.message("DOTSY  /  СОХРАНЕНО",false);}}
            else if(recreate && !a.isFinishing() && !a.isDestroyed())a.recreate();
        });
        Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));dialog.show();
        android.util.DisplayMetrics metrics=a.getResources().getDisplayMetrics();
        w.setLayout(Math.min(m.dp(440),metrics.widthPixels-m.dp(24)),(int)(metrics.heightPixels*.82f));
        scroll.post(()->scroll.scrollTo(0,offset));
    }
    void section(String text){
        TextView t=m.label(text,12,m.low);t.setLetterSpacing(.08f);t.setPadding(0,m.dp(18),0,m.dp(9));list.addView(t,-1,-2);
    }
    void note(String text){
        TextView t=m.label(text,12,m.low);t.setPadding(0,m.dp(9),0,m.dp(12));list.addView(t,-1,-2);
    }
    LinearLayout setting(String title,String subtitle,View value){
        View line=new View(a);line.setBackgroundColor(m.line);list.addView(line,-1,1);
        LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0,m.dp(10),0,m.dp(10));row.setMinimumHeight(m.dp(60));row.setFocusable(true);
        LinearLayout left=new LinearLayout(a);left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(0,0,m.dp(8),0);left.addView(m.label(title,15,m.ink));left.addView(m.label(subtitle,12,m.low));
        row.addView(left,new LinearLayout.LayoutParams(0,-2,1));row.addView(value);
        list.addView(row,-1,-2);return row;
    }
    void toggle(String title,String desc,String key,boolean def){
        Matrix sw=new Matrix(m,Matrix.SWITCH);sw.setLayoutParams(new LinearLayout.LayoutParams(m.dp(48),m.dp(34)));
        sw.on=Entry.prefs.getBoolean(key,def);LinearLayout row=setting(title,desc,sw);
        row.setContentDescription(desc+(sw.on?", включено":", выключено"));
        row.setOnClickListener(v->{
            sw.on=!sw.on;Entry.prefs.edit().putBoolean(key,sw.on).apply();sw.invalidate();
            row.setContentDescription(desc+(sw.on?", включено":", выключено"));row.announceForAccessibility(row.getContentDescription());
            if(key.equals("style"))recreate=true;
            if(key.equals("pulse"))for(int i=0;i<list.getChildCount();i++)list.getChildAt(i).invalidate();
        });
    }
    void cycle(String title,String desc,String key,String[] options){
        TextView value=m.label(options[Entry.prefs.getInt(key,0)],13,m.ink);
        LinearLayout row=setting(title,desc,value);
        row.setOnClickListener(v->{
            int i=(Entry.prefs.getInt(key,0)+1)%options.length;Entry.prefs.edit().putInt(key,i).apply();value.setText(options[i]);
            row.announceForAccessibility(options[i]);
            if(key.equals("limit"))Entry.clock.reset(SystemClock.elapsedRealtime());
            if(key.equals("mono")){
                int offset=scroll.getScrollY();dialog.setOnDismissListener(null);dialog.dismiss();
                Panel fresh=new Panel(a,hud,offset);fresh.recreate=true;
            }
        });
    }
}
