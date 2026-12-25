package dev.dotsy.mod;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Draw on the existing view overlay, never add or replace an input target. */
final class Halo extends Drawable implements View.OnAttachStateChangeListener {
    static final WeakHashMap<View,Integer> live=new WeakHashMap<>();
    static final int MARK=0x7e0c0779;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final int area;
    int bg,accent;boolean plus,story;
    Halo(int area){this.area=area;}
    static void clear(int area){
        for(View v:live.keySet().toArray(new View[0]))if(v!=null && v.getTag(MARK) instanceof Halo && ((Halo)v.getTag(MARK)).area==area)remove(v);
    }
    static void remove(View v){
        Object tag=v.getTag(MARK);if(!(tag instanceof Halo))return;
        Halo halo=(Halo)tag;v.getOverlay().remove(halo);v.removeOnAttachStateChangeListener(halo);v.setTag(MARK,null);live.remove(v);
    }
    public void onViewAttachedToWindow(View v){}
    public void onViewDetachedFromWindow(View v){remove(v);}
    static void install(View v,int area,int bg,boolean plus,boolean story){
        if(!Host.visible(v) || Math.abs(v.getWidth()-v.getHeight())>Math.min(v.getWidth(),v.getHeight())*.21f)return;
        Halo h=v.getTag(MARK) instanceof Halo?(Halo)v.getTag(MARK):null;
        if(h!=null && h.area!=area){remove(v);h=null;}
        if(h==null){
            h=new Halo(area);v.setTag(MARK,h);v.addOnAttachStateChangeListener(h);live.put(v,area);
            h.setBounds(0,0,v.getWidth(),v.getHeight());v.getOverlay().add(h);
        }
        h.setBounds(0,0,v.getWidth(),v.getHeight());
        if(h.bg!=bg || h.accent!=Mono.ALERT || h.plus!=plus || h.story!=story){
            h.bg=bg;h.accent=Mono.ALERT;h.plus=plus;h.story=story;h.invalidateSelf();
        }
    }
    static void avatar(View v,int area,int bg){install(v,area,bg,false,area==4);}
    static final class Find {
        final int[] loc=new int[2];int budget=520;
        float dp,ax,ay,best=100,small=100;
        View face,follow;boolean story;
        void scan(View v,int depth){
            if(--budget<0 || depth>27 || !Host.visible(v) || v.getAlpha()<.3f || v instanceof TextView || v instanceof SurfaceView || v instanceof TextureView)return;
            float w=v.getWidth()/dp,h=v.getHeight()/dp;
            if(w<12 || h<12)return;
            if(w<=76 && h<=79 && Math.abs(w-h)<Math.min(11,w*.32f)){
                v.getLocationInWindow(loc);
                float dx=Math.abs((loc[0]+v.getWidth()*.5f-ax)/dp),dy=(ay-loc[1]-v.getHeight()*.5f)/dp;
                if(dx<=11 && dy>=12 && dy<=110){
                    String name=v.getClass().getName().toLowerCase(Locale.ROOT);
                    boolean isStory=name.contains("story") || name.contains("ring") || Boolean.TRUE.equals(v.getTag(0x7e0c0637));
                    if(w>=33 && w<=64 && dy>=34 && dy<=99){
                        boolean image=v instanceof ImageView && !(((ImageView)v).getDrawable() instanceof Ink);
                        boolean avatar=name.contains("avatar")||name.contains("drawee");
                        if(isStory)story=true;
                        if(image || avatar || isStory || v instanceof ViewGroup){
                            float score=dx+Math.abs(dy-56)*.6f+Math.abs(w-49)*.6f-(avatar?6:image?3:0)-(isStory?7:0);
                            if(score<best){best=score;face=v;}
                        }
                    }else if(w>=14 && w<=28 && dy<=60 && (v instanceof ImageView || v.isClickable() || name.contains("follow"))){
                        if(v instanceof ImageView && (((ImageView)v).getDrawable() instanceof Ink || ((ImageView)v).getDrawable() instanceof BitmapDrawable))return;
                        float score=dx+Math.abs(dy-35)+Math.abs(w-21);
                        if(score<small){small=score;follow=v;}
                    }
                }
            }
            if(v instanceof ViewGroup){
                ViewGroup g=(ViewGroup)v;
                for(int i=g.getChildCount()-1;i>=0 && budget>0;i--)scan(g.getChildAt(i),depth+1);
            }
        }
        void run(View page,View like){
            dp=page.getResources().getDisplayMetrics().density;
            like.getLocationInWindow(loc);ax=loc[0]+like.getWidth()*.5f;ay=loc[1]+Math.min(like.getHeight()*.5f,dp*19);
            page.getLocationInWindow(loc);
            if(ax-loc[0]<page.getWidth()*.71f || ay-loc[1]<page.getHeight()*.23f)return;
            scan(page,0);
            if(face==null){follow=null;return;}
            face.getLocationInWindow(loc);
            float x=loc[0]+face.getWidth()*.5f,y=loc[1]+face.getHeight()*.5f;
            View frame=face;
            for(int i=0;i<4 && Host.parent(frame)!=null;i++){
                View parent=Host.parent(frame);int w=parent.getWidth();
                if(w>dp*60 || w<frame.getWidth() || Math.abs(w-parent.getHeight())>dp*4)break;
                parent.getLocationInWindow(loc);
                if(Math.abs(x-loc[0]-w*.5f)>dp*3 || Math.abs(y-loc[1]-parent.getHeight()*.5f)>dp*4)break;
                if(w>frame.getWidth()+dp*2)story=true;
                frame=parent;
            }
            face=frame;
            if(follow!=null){
                follow.getLocationInWindow(loc);
                float delta=loc[1]+follow.getHeight()*.5f-y;
                if(Math.abs(x-loc[0]-follow.getWidth()*.5f)>dp*6 || delta<face.getHeight()*.25f || delta>face.getHeight()*.65f)follow=null;
            }
            install(face,1,0xff121213,false,story || face.getWidth()>=dp*46);
            if(follow!=null)install(follow,1,0xff111112,true,true);
        }
    }
    public void draw(Canvas c){
        Rect b=getBounds();float r=Math.min(b.width(),b.height())*.5f;
        if(r<=0)return;int state=c.save();c.translate(b.exactCenterX(),b.exactCenterY());
        p.setStyle(Paint.Style.FILL);
        if(plus){
            p.setColor(bg);c.drawCircle(0,0,r,p);p.setColor(accent);c.drawCircle(0,0,.91f*r,p);
            p.setColor(Host.on(accent));
            for(int i=-2;i<=2;i++){c.drawCircle(i*r*.242f,0,r*.099f,p);if(i!=0)c.drawCircle(0,i*r*.242f,r*.099f,p);}
        }else{
            float thickness=area==1?.126f:.081f;
            p.setColor(bg);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(r*thickness);
            float radius=r*(1-thickness*.5f);
            if(area==2)c.drawArc(-radius,-radius,radius,radius,68,314,false,p);
            else c.drawCircle(0,0,radius,p);
            p.setStyle(Paint.Style.FILL);
            int steps=area==1?38:54;
            for(int i=0;i<steps;i++){
                p.setColor(story?(i<steps/4?accent:Host.on(bg)):i<3?accent:Host.on(bg));
                float angle=i*360f/steps;
                if(area!=2 || angle<112 || angle>158)c.drawCircle(0,-radius,r*thickness*(story?.35f:.245f),p);
                c.rotate(360f/steps);
            }
        }
        c.restoreToCount(state);
    }
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
