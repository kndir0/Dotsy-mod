package dev.dotsy.mod;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.util.AtomicFile;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import cat.narezany.margyt.DotsyBridge;

/** One local, bounded history for this app installation. Only visible feed pages qualify. */
public final class Recent {
    static final int LIMIT=30,TAG=0x7e0c0760;
    static final ArrayList<Clip> items=new ArrayList<>();
    static final Handler ui=new Handler(Looper.getMainLooper());
    private static final ExecutorService io=Executors.newSingleThreadExecutor();
    private static AtomicFile store;
    private static boolean ready;
    private static long changed,flushed;
    private static String last="",candidate="",blocked="";
    private static long since;
    static Clip pending;static long expires;
    static final class Clip {
        final String id,nick,handle,desc;
        long pos,duration;
        Bitmap frame;
        boolean tried;
        Clip(String id,String nick,String handle,String desc){
            this.id=id;this.nick=shorten(nick,60);this.handle=shorten(handle,60);this.desc=shorten(desc,190);
        }
        String label(){return !handle.isEmpty()?"@"+handle:nick.isEmpty()?"Видео "+id.substring(Math.max(0,id.length()-4)):nick;}
        boolean resumable(){return pos>=1500 && duration-pos>1500;}
    }
    static String shorten(String s,int n){
        if(s==null)return "";
        String str=s.replace('\n',' ').replace('\r',' ').trim();
        if(str.length()<=n)return str;
        return str.substring(0,Character.isHighSurrogate(str.charAt(n-1))?n-1:n)+"…";
    }
    static boolean valid(String id){return id!=null && id.matches("[1-9][0-9]{5,21}");}
    static boolean enabled(){return Entry.prefs!=null && Entry.prefs.getBoolean("local_rewind",true);}
    static Activity activity(Context c){
        for(int i=0;i<16 && c instanceof ContextWrapper;i++){
            if(c instanceof Activity)return (Activity)c;
            Context base=((ContextWrapper)c).getBaseContext();if(base==c)break;c=base;
        }
        return null;
    }
    static void start(Context c){
        Entry.init(c);if(store!=null)return;
        store=new AtomicFile(new File(c.getNoBackupFilesDir(),"dotsy-recent-v1"));
        long gen=changed;
        io.execute(()->{
            ArrayList<Clip> list=new ArrayList<>();
            try(DataInputStream in=new DataInputStream(new BufferedInputStream(store.openRead()))){
                int n=in.readInt();
                if(n<0 || n>LIMIT)throw new IOException();
                for(int i=0;i<n;i++){
                    Clip x=new Clip(in.readUTF(),in.readUTF(),in.readUTF(),in.readUTF());x.pos=in.readLong();x.duration=in.readLong();
                    if(valid(x.id) && x.duration>=0 && x.pos>=0 && x.pos<=x.duration)list.add(x);
                }
            }catch(IOException|RuntimeException missing){list.clear();}
            ui.post(()->{if(gen==changed)items.addAll(list);ready=true;});
        });
    }
    static void loaded(Context c,Runnable callback){
        start(c);
        if(ready)callback.run();else ui.postDelayed(()->loaded(c,callback),60);
    }
    static void save(){
        if(store==null)return;
        changed++;flushed=SystemClock.uptimeMillis();
        ArrayList<Clip> copy=new ArrayList<>();
        for(Clip x:items){
            Clip y=new Clip(x.id,x.nick,x.handle,x.desc);y.pos=x.pos;y.duration=x.duration;copy.add(y);
        }
        io.execute(()->{
            FileOutputStream stream=null;
            try{
                if(copy.isEmpty()){store.delete();return;}
                stream=store.startWrite();DataOutputStream out=new DataOutputStream(new BufferedOutputStream(stream));
                out.writeInt(copy.size());
                for(Clip x:copy){out.writeUTF(x.id);out.writeUTF(x.nick);out.writeUTF(x.handle);out.writeUTF(x.desc);out.writeLong(x.pos);out.writeLong(x.duration);}
                out.flush();store.finishWrite(stream);
            }catch(IOException|RuntimeException e){if(stream!=null)store.failWrite(stream);}
        });
    }
    static void clear(){
        blocked=last;candidate=last="";for(Clip c:anchors.values()){c.frame=null;c.tried=false;c.pos=c.duration=0;}
        items.clear();pending=null;save();
    }
    static void history(boolean on){
        Entry.prefs.edit().putBoolean("local_rewind",on).apply();
        last=candidate=blocked="";pending=null;if(on)wake();
    }
    static Clip record(Clip next,long pos,long duration){
        Clip x=next;
        for(int i=0;i<items.size();i++)if(items.get(i).id.equals(next.id)){
            Clip old=items.remove(i);x.frame=old.frame;x.pos=old.pos;x.duration=old.duration;break;
        }
        if(duration>0 && pos>=0 && pos<=duration){x.pos=pos;x.duration=duration;}
        items.add(0,x);
        if(items.size()>LIMIT){Clip evicted=items.remove(LIMIT);evicted.frame=null;evicted.tried=false;}
        return x;
    }
    private static final WeakHashMap<View,Clip> anchors=new WeakHashMap<>();
    private static final Monitor monitor=new Monitor();
    static void wake(){
        if(!monitor.queued && (enabled() || pending!=null)){
            monitor.queued=true;ui.postDelayed(monitor,180);
        }
    }
    static void paused(){
        if(!items.isEmpty() && SystemClock.uptimeMillis()-flushed>500)save();
    }
    public static void bind(View anchor,String id,String nick,String handle,String desc){
        if(anchor==null)return;
        if(Looper.myLooper()!=Looper.getMainLooper()){anchor.post(()->bind(anchor,id,nick,handle,desc));return;}
        start(anchor.getContext());
        if(anchor.getTag(TAG)==null){anchor.setTag(TAG,monitor);anchor.addOnAttachStateChangeListener(monitor);}
        if(anchor.isAttachedToWindow())ShareEntry.watch(anchor);
        if(!valid(id)){anchors.remove(anchor);return;}
        Clip old=anchors.get(anchor);
        if(old==null || !old.id.equals(id))anchors.put(anchor,new Clip(id,nick,handle,desc));
        wake();
    }
    // A single timer for the entire feed, including when multiple pages have been pre-bound.
    static final class Monitor implements Runnable,View.OnAttachStateChangeListener {
        final Rect bounds=new Rect();
        boolean queued;
        public void onViewAttachedToWindow(View v){ShareEntry.watch(v);wake();}
        public void onViewDetachedFromWindow(View v){
            Clip clip=anchors.get(v);if(clip!=null && last.equals(clip.id))paused();
        }
        public void run(){
            queued=false;
            if(!enabled() && pending==null)return;
            boolean awake=false;
            try{
                View best=null;Clip selected=null;int score=0;
                for(Map.Entry<View,Clip> binding:anchors.entrySet()){
                    View anchor=binding.getKey();
                    if(anchor==null || !anchor.isAttachedToWindow() || !anchor.hasWindowFocus()
                            || anchor.getWindowVisibility()!=View.VISIBLE)continue;
                    awake=true;
                    if(!ready || !anchor.isShown() || !anchor.getGlobalVisibleRect(bounds)
                            || bounds.height()<anchor.getHeight()*.7f || bounds.width()<anchor.getWidth()*.7f)continue;
                    View page=FeedCopy.page(anchor);
                    if(page==null)page=anchor;
                    if(!page.getGlobalVisibleRect(bounds) || bounds.height()<page.getHeight()*.80f
                            || bounds.width()<page.getWidth()*.80f)continue;
                    int area=bounds.height()*bounds.width();
                    if(area>score){best=page;score=area;selected=binding.getValue();}
                }
                if(best!=null)sample(best,selected);
                else candidate="";
            }catch(RuntimeException|LinkageError unsupported){}
            if(pending!=null && SystemClock.uptimeMillis()>=expires)pending=null;
            if(awake && !anchors.isEmpty() && !queued){queued=true;ui.postDelayed(this,450);}
        }
    }
    static void sample(View page,Clip clip){
        long now=SystemClock.uptimeMillis();
        if(pending!=null && now>=expires)pending=null;
        if(!candidate.equals(clip.id)){candidate=clip.id;since=now;return;}
        if(now-since<360)return;
        long[] time=DotsyBridge.clock();
        long t=time==null?0:time[0],d=time==null?0:time[1];
        if(pending!=null && pending.id.equals(clip.id)){
            if(d<=0 || now-since<740)return;
            Clip target=pending;pending=null;
            if(Math.abs(target.duration-d)<=Math.max(1500,d/20) && Math.abs(t-target.pos)>1200){
                seek(page,target.pos,d);return;
            }
        }
        if(!enabled() || blocked.equals(clip.id))return;
        blocked="";
        boolean fresh=!clip.id.equals(last) || items.isEmpty();
        if(fresh){
            last=clip.id;record(clip,t,d);save();
        }else if(d>0 && t>=0 && t<=d){
            Clip current=items.get(0);current.pos=t;current.duration=d;
            if(now-flushed>3000)save();
        }
        Clip active=items.get(0);
        if(!active.tried && active.frame==null && now-since>=790){
            active.tried=true;thumbnail(page,active);
        }
    }
    static void seek(View page,long pos,long duration){
        if(pos<=0 || pos>=duration)return;
        if(DotsyBridge.resume(pos))return;
        SeekBar bar=Timeline.find(page,32,new int[]{1200});
        if(bar==null || !bar.isEnabled() || bar.getMax()<=0)return;
        Bundle value=new Bundle();
        value.putFloat("android.view.accessibility.action.ARGUMENT_PROGRESS_VALUE",bar.getMax()*(pos/(float)duration));
        bar.performAccessibilityAction(android.R.id.accessibilityActionSetProgress,value);
    }
    static View surface(View v,int w,int h,int[] budget,int depth){
        if(depth>32 || --budget[0]<0 || v.getVisibility()!=View.VISIBLE)return null;
        if((v instanceof SurfaceView || v instanceof TextureView) && v.getWidth()>=w*.65f && v.getHeight()>=h*.28f)return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount() && budget[0]>0;i++){
                View found=surface(group.getChildAt(i),w,h,budget,depth+1);
                if(found!=null)return found;
            }
        }
        return null;
    }
    // Sample only the video surface. No screenshot of the UI, storage or remote thumbnail request.
    static void thumbnail(View page,Clip x){
        Activity a=activity(page.getContext());
        if(a==null || (a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0)return;
        if(page.getWidth()<page.getRootView().getWidth()*.6f)return;
        View v=surface(page,page.getWidth(),page.getHeight(),new int[]{600},0);
        if(v==null || !v.isShown())return;
        int w=v.getWidth(),h=v.getHeight();
        float k=192f/Math.max(w,h);
        int bw=Math.max(1,Math.round(k*w)),bh=Math.max(1,Math.round(k*h));
        if(v instanceof TextureView && ((TextureView)v).isAvailable())x.frame=((TextureView)v).getBitmap(bw,bh);
        else if(v instanceof SurfaceView && Build.VERSION.SDK_INT>=24)Frames.copy((SurfaceView)v,bw,bh,x);
    }
    private static class Frames {
        static void copy(SurfaceView v,int w,int h,Clip clip){
            Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            PixelCopy.request(v,b,result->{if(result==PixelCopy.SUCCESS && items.contains(clip) && clip.tried)clip.frame=b;},ui);
        }
    }
    static String link(Clip x){
        return x.handle.matches("[a-zA-Z0-9._]{1,60}")?"https://www.tiktok.com/@"+x.handle+"/video/"+x.id:"https://www.tiktok.com/video/"+x.id;
    }
    static boolean jump(Activity a,Clip x){
        if(!valid(x.id))return false;
        for(String url:new String[]{link(x),"snssdk1233://aweme/detail/"+x.id,"aweme://aweme/detail/"+x.id}){
            Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(a.getPackageName());
            try{
                if(intent.resolveActivity(a.getPackageManager())==null)continue;
                a.startActivity(intent);
                candidate="";
                pending=x.resumable()?x:null;expires=SystemClock.uptimeMillis()+16000;wake();
                return true;
            }catch(RuntimeException unsupported){}
        }
        return false;
    }
}
