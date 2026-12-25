package dev.dotsy.mod;
import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.View;
import android.os.*;

final class Matrix extends View {
    static final int MARK=0,SWITCH=1,LINE=2;
    final Mono m;final int kind;
    final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    final long born=SystemClock.uptimeMillis();
    boolean on,critical;
    long changed;
    float fraction;
    Matrix(Mono style,int what){super(style.ctx);m=style;kind=what;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    static boolean motion(){
        return Entry.prefs.getBoolean("pulse",true) && (Build.VERSION.SDK_INT<26 || ValueAnimator.areAnimatorsEnabled());
    }
    void progress(float f,boolean red){fraction=Math.min(1,Math.max(0,f));critical=red;invalidate();}
    void switchTo(boolean value){on=value;changed=SystemClock.uptimeMillis();invalidate();}
    void dot(Canvas c,float x,float y,float r,int color,int alpha){
        pen.setColor(color);pen.setAlpha(alpha);c.drawCircle(x,y,r,pen);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2;
        long now=SystemClock.uptimeMillis(),age=now-born;
        boolean live=motion() && isShown() && hasWindowFocus();
        boolean wave=live && Entry.prefs.getBoolean("boot",true) && age<850;
        if(kind==LINE){
            int count=Math.max(8,Math.min(36,(int)(w/m.dp(11))));
            for(int i=0;i<count;i++){
                boolean lit=i<Math.round(fraction*count);
                float pulse=wave?Math.max(0,1-Math.abs(i/(float)count-age/650f+.12f)*8):0;
                dot(c,(i+.5f)*w/count,cy,m.dp(2.45f),lit?(critical?Mono.ALERT:m.ink):m.line,255);
                if(pulse>0)dot(c,(i+.5f)*w/count,cy,m.dp(2.45f),m.ink,(int)(255*pulse));
            }
            if(wave)postInvalidateOnAnimation();return;
        }
        if(kind==SWITCH){
            float t=live?Math.min(1,(now-changed)/210f):1;t=t*t*(3-2*t);
            Grid.toggle(this,c,pen,on?t:1-t,m.paper);
            if(t<1)postInvalidateOnAnimation();return;
        }
        float scale=Math.min(w,h)/1280f;
        float[] pts=Symbols.MARK;
        for(int i=0;i<pts.length;i+=3){
            float a=live && age<1800?.83f+.17f*(float)Math.cos(age*.0036-(pts[i]+pts[i+1])*.003f):1;
            if(wave)a*=Math.min(1,Math.max(.15f,(age-pts[i]*.26f)/220f));
            dot(c,cx+(pts[i]-640)*scale,cy+(pts[i+1]-640)*scale,20.45f*scale,pts[i+2]!=0?Mono.ALERT:Color.WHITE,(int)(255*a));
        }
        if(live && age<1800)postInvalidateDelayed(wave?16:42);
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)invalidate();}
}
