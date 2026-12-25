package dev.dotsy.mod;
import android.app.*;
import android.os.*;
import android.content.Context;
import java.util.WeakHashMap;

/** Opt-in vibration. No views, windows, player polling or background service. */
final class Interval implements Application.ActivityLifecycleCallbacks,Runnable {
    static Interval timer;
    static final Trace clock=new Trace();
    final WeakHashMap<Activity,Boolean> resumed=new WeakHashMap<>();
    final Handler handler=new Handler(Looper.getMainLooper());
    final Application app;
    Interval(Application a){app=a;}
    static int index(){return Math.max(0,Math.min(Trace.MINUTES.length-1,Entry.prefs.getInt("limit",0)));}
    static void startIfEnabled(Application a){
        if(index()!=0 && timer==null){
            timer=new Interval(a);a.registerActivityLifecycleCallbacks(timer);
        }
    }
    static void reset(Activity a){
        startIfEnabled(a.getApplication());
        clock.reset(SystemClock.elapsedRealtime());
        if(timer!=null){
            timer.handler.removeCallbacks(timer);
            if(index()==0){
                timer.app.unregisterActivityLifecycleCallbacks(timer);
                for(Activity act:timer.resumed.keySet())clock.stop(SystemClock.elapsedRealtime());
                timer=null;clock.reset(SystemClock.elapsedRealtime());
            }else timer.run();
        }
    }
    public void run(){
        handler.removeCallbacks(this);
        if(resumed.isEmpty() || index()==0 || clock.shown)return;
        long now=SystemClock.elapsedRealtime();int minutes=Trace.MINUTES[index()];
        if(clock.reached(now,minutes)){
            try{
                Vibrator v=(Vibrator)app.getSystemService(Context.VIBRATOR_SERVICE);
                if(v!=null && v.hasVibrator())v.vibrate(new long[]{0,65,90,65},-1);
            }catch(RuntimeException ignored){}
        }else handler.postDelayed(this,Math.max(500L,minutes*60000L-clock.time(now)));
    }
    public void onActivityResumed(Activity a){
        if(a instanceof Navigator || resumed.put(a,true)!=null)return;
        clock.start(SystemClock.elapsedRealtime());run();
    }
    public void onActivityPaused(Activity a){
        if(resumed.remove(a)!=null)clock.stop(SystemClock.elapsedRealtime());
        if(resumed.isEmpty())handler.removeCallbacks(this);
    }
    public void onActivityDestroyed(Activity a){onActivityPaused(a);}
    public void onActivityCreated(Activity a,Bundle b){}
    public void onActivityStarted(Activity a){}
    public void onActivityStopped(Activity a){}
    public void onActivitySaveInstanceState(Activity a,Bundle b){}
}
