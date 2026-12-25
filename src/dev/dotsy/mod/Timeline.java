package dev.dotsy.mod;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.SeekBar;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import cat.narezany.margyt.DotsyBridge;

/** Replace just the two drawables on the native video scrubber (w4p, TikTok 47.9.3). */
public final class Timeline extends Drawable {
    static final int ID=0x7f0a7624, TAG=0x7e0c0753;
    private static final WeakHashMap<SeekBar,Boolean> installed=new WeakHashMap<>();
    private static WeakReference<SeekBar> recent=new WeakReference<>(null);
    private static long next;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final WeakReference<SeekBar> host;
    private final float dp;
    private final boolean cursor;
    private final int width,height;
    private int opacity=255;
    private float grip,source,target;
    private long began;
    public boolean isStateful(){return true;}
    protected boolean onStateChange(int[] states){
        boolean pressed=false;for(int f:states)if(f==android.R.attr.state_pressed)pressed=true;
        if(pressed==(target==1))return false;
        source=grip;target=pressed?1:0;began=Dock.motion()?android.os.SystemClock.uptimeMillis():0;
        if(began==0)grip=target;
        invalidateSelf();return true;
    }
    private static final class State {
        Drawable track,thumb;
        final boolean split;
        final int offset;
        State(SeekBar s){
            track=s.getProgressDrawable();thumb=s.getThumb();
            split=s.getSplitTrack();offset=s.getThumbOffset();
        }
    }
    private Timeline(SeekBar s,boolean thumb,Drawable old){
        cursor=thumb;host=new WeakReference<>(s);dp=s.getResources().getDisplayMetrics().density;
        width=thumb?Math.max(1,old==null?Math.round(10*dp):old.getIntrinsicWidth()):-1;
        height=Math.max(Math.round((thumb?10:4)*dp),old==null?0:old.getIntrinsicHeight());
    }
    static void restoreAll(){
        for(SeekBar s:installed.keySet().toArray(new SeekBar[0])){
            if(s==null || !(s.getTag(TAG) instanceof State))continue;
            State before=(State)s.getTag(TAG);
            if(s.getProgressDrawable() instanceof Timeline)s.setProgressDrawable(before.track);
            if(s.getThumb() instanceof Timeline){s.setThumb(before.thumb);s.setThumbOffset(before.offset);}
            s.setSplitTrack(before.split);s.setTag(TAG,null);
        }
        installed.clear();recent.clear();next=0;
    }
    static SeekBar find(View v,int depth,int[] budget){
        if(depth<0 || --budget[0]<0 || v.getVisibility()!=View.VISIBLE)return null;
        if(v.getId()==ID && v instanceof SeekBar)return (SeekBar)v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=g.getChildCount()-1;i>=0 && budget[0]>0;i--){
                SeekBar s=find(g.getChildAt(i),depth-1,budget);if(s!=null)return s;
            }
        }
        return null;
    }
    public static void update(View root){
        if(!DotsyBridge.feedStyle()){if(!installed.isEmpty())restoreAll();return;}
        SeekBar s=recent.get();long now=android.os.SystemClock.uptimeMillis();
        if(s==null || !s.isAttachedToWindow() || s.getRootView()!=root || !s.isShown()){
            if(now<next)return;
            next=now+120;
            s=find(root,40,new int[]{3500});
            if(s==null)return;
            recent=new WeakReference<>(s);
        }
        State state=(State)s.getTag(TAG);
        if(state==null){state=new State(s);s.setTag(TAG,state);installed.put(s,true);}
        if(!(s.getProgressDrawable() instanceof Timeline)){
            state.track=s.getProgressDrawable();
            s.setProgressDrawable(new Timeline(s,false,state.track));
        }
        if(s.getThumb()!=null && !(s.getThumb() instanceof Timeline)){
            state.thumb=s.getThumb();
            s.setThumb(new Timeline(s,true,state.thumb));s.setThumbOffset(state.offset);
        }
        if(s.getSplitTrack())s.setSplitTrack(false);
    }
    public int getIntrinsicWidth(){return width;}
    public int getIntrinsicHeight(){return height;}
    protected boolean onLevelChange(int l){invalidateSelf();return true;}
    public void draw(Canvas c){
        SeekBar s=host.get();Rect b=getBounds();if(s==null || b.isEmpty())return;
        float y=b.exactCenterY(),x=b.exactCenterX();
        if(began!=0){
            float f=Math.min(1,(android.os.SystemClock.uptimeMillis()-began)/138f);
            grip=source+(target-source)*f*f*(3-2*f);if(f<1)invalidateSelf();else began=0;
        }
        if(!cursor){
            float percent=Math.max(0,Math.min(1,getLevel()/10000f));
            int n=Math.max(2,Math.min(144,Math.round(b.width()/(7.6f*dp))));
            float step=(b.width()-3*dp)/(n-1);
            if(step<=0)return;
            for(int i=0;i<n;i++){
                p.setColor(Color.WHITE);
                p.setAlpha(i<percent*n?opacity:opacity*36/100);
                c.drawCircle(b.left+1.5f*dp+i*step,y,(1.39f+.32f*grip)*dp,p);
            }
            if(s.getThumb()!=null)return;
            x=b.left+b.width()*percent;
        }
        p.setColor(Mono.ALERT);p.setAlpha(opacity);
        c.drawCircle(x,y,(3.3f+1.4f*grip)*dp,p);
        p.setColor(Color.WHITE);p.setAlpha(opacity);c.drawCircle(x,y,1.08f*dp,p);
    }
    public void setAlpha(int a){opacity=a;invalidateSelf();}
    public void setColorFilter(ColorFilter ignored){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
