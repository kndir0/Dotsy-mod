package dev.dotsy.mod;

import android.app.*;
import android.view.*;
import android.widget.*;
import android.os.*;
import cat.narezany.margyt.DotsyBridge;

final class Hud extends FrameLayout implements Runnable {
    final Activity a;
    Mono m;
    Matrix key,bar;
    TextView toast;
    View curtain,start;
    boolean running;
    Dialog panel;
    final Runnable hide=()->{if(toast!=null)toast.setVisibility(GONE);};
    Hud(Activity context){super(context);a=context;setClipChildren(false);setClickable(false);setFocusable(false);}
    int limit(){return Trace.MINUTES[Entry.prefs.getInt("limit",0)];}
    void resume(){
        if(!running){running=true; Entry.clock.start(SystemClock.elapsedRealtime());}
        refresh();
        if(!Entry.shown){
            Entry.shown=true;
            if(Entry.prefs.getBoolean("boot",true) && Matrix.motion())boot();
        }
    }
    void pause(){
        if(running){running=false;Entry.clock.stop(SystemClock.elapsedRealtime());}
        removeCallbacks(this);removeCallbacks(hide);stopBoot();
        if(panel!=null){panel.dismiss();panel=null;}
        if(key!=null)key.setVisibility(GONE);
        if(bar!=null)bar.setVisibility(GONE);
        hide.run();
    }
    @Override protected void onDetachedFromWindow(){pause();super.onDetachedFromWindow();}
    void refresh(){
        removeCallbacks(this);removeCallbacks(hide);
        boolean closed=curtain!=null;curtain=null;stopBoot();removeAllViews();m=new Mono(a);
        key=new Matrix(m,Matrix.MARK);key.setBackground(m.box(false));key.setFocusable(true);
        key.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        key.setContentDescription("Dotsy Mod. Нажмите для настроек, удерживайте для шторки");
        key.setOnClickListener(v->Panel.show(a,this));
        key.setOnLongClickListener(v->{veil();return true;});
        int side=Entry.prefs.getInt("dock",0);
        LayoutParams k=new LayoutParams(m.dp(48),m.dp(48),Gravity.TOP|(side==1?Gravity.RIGHT:Gravity.LEFT));
        k.setMargins(m.dp(12),m.dp(96),m.dp(12),0);
        if(side!=2)addView(key,k);
        bar=new Matrix(m,Matrix.LINE);bar.setBackground(m.box(false));
        LayoutParams b=new LayoutParams(-1,m.dp(14),Gravity.BOTTOM);
        b.setMargins(m.dp(24),0,m.dp(24),m.dp(92));addView(bar,b);
        bar.setVisibility(GONE);
        toast=m.label("",13,m.ink);toast.setGravity(Gravity.CENTER);toast.setPadding(m.dp(14),m.dp(10),m.dp(14),m.dp(10));
        toast.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        LayoutParams t=new LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        t.bottomMargin=m.dp(130);addView(toast,t);hide.run();
        if(closed)veil();
        if(running)post(this);
    }
    void message(String text,boolean alert){
        if(!running || curtain!=null)return;
        toast.setBackground(m.box(false));toast.setTextColor(m.ink);
        if(alert){android.graphics.drawable.GradientDrawable box=m.box(false);box.setStroke(m.dp(2),Mono.ALERT);toast.setBackground(box);}
        toast.setText(text);toast.setVisibility(VISIBLE);removeCallbacks(hide);postDelayed(hide,alert?6500:2000);
    }
    void veil(){
        if(curtain!=null)return;
        FrameLayout screen=new FrameLayout(a);curtain=screen;
        screen.setBackgroundColor(m.paper);screen.setClickable(true);screen.setFocusable(true);
        screen.addView(new Matrix(m,Matrix.DECK),new LayoutParams(-1,m.dp(150),Gravity.CENTER));
        TextView close=m.key("УДЕРЖИВАЙТЕ, ЧТОБЫ ОТКРЫТЬ",false);
        LayoutParams p=new LayoutParams(-2,-2,Gravity.CENTER);close.setTranslationY(m.dp(105));
        screen.addView(close,p);
        OnLongClickListener unlock=v->{removeView(screen);curtain=null;key.setVisibility(VISIBLE);return true;};
        close.setOnLongClickListener(unlock);screen.setOnLongClickListener(unlock);
        screen.setContentDescription("Шторка. Долгое нажатие, чтобы убрать");
        hide.run();key.setVisibility(GONE);bar.setVisibility(GONE);addView(screen,new LayoutParams(-1,-1));
    }
    private final Runnable finish=()->stopBoot();
    private void stopBoot(){removeCallbacks(finish);if(start!=null){removeView(start);start=null;}}
    void boot(){
        stopBoot();start=new Matrix(m,Matrix.START);start.setOnClickListener(v->stopBoot());
        addView(start,new LayoutParams(-1,-1));postDelayed(finish,850);
    }
    @Override public void run(){
        if(!running)return;
        boolean trace=Entry.prefs.getBoolean("trace",true);
        boolean pip=Build.VERSION.SDK_INT>=24 && a.isInPictureInPictureMode();
        key.setVisibility(pip || curtain!=null?GONE:VISIBLE);
        float fraction=trace && !pip && curtain==null && hasWindowFocus()?DotsyBridge.progress():-1;
        bar.setVisibility(fraction>=0?VISIBLE:GONE);if(fraction>=0)bar.progress(fraction,false);
        int minutes=limit();
        if(!pip && curtain==null && hasWindowFocus() && Entry.clock.reached(SystemClock.elapsedRealtime(),minutes))
            message("ПЕРЕРЫВ  /  "+minutes+" МИН\nДайте глазам отдохнуть",true);
        postDelayed(this,trace && !pip && curtain==null?300:1000);
    }
}
