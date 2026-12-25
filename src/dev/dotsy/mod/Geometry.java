package dev.dotsy.mod;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.PowerManager;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

/** Background of the existing settings root. Small, finite entrance only. */
final class Geometry extends Drawable implements Runnable,ValueAnimator.AnimatorUpdateListener {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int paper;
    private final float dp;
    private final PowerManager energy;
    private ValueAnimator drift;
    private int opacity=255;
    private float phase=1;
    private boolean pending;
    private Geometry(Mono m){
        paper=m.paper;dp=m.ctx.getResources().getDisplayMetrics().density;
        energy=(PowerManager)m.ctx.getSystemService(Context.POWER_SERVICE);
        pending=true;
    }
    static void install(View v,Mono m){
        Drawable old=v.getBackground();
        if(old instanceof Geometry){
            Geometry g=(Geometry)old;
            if(g.paper==m.paper)return;
            g.stop();
        }
        v.setBackground(new Geometry(m));
    }
    static void pulse(View v,boolean on){
        while(v!=null){
            if(v.getBackground() instanceof Geometry){
                Geometry g=(Geometry)v.getBackground();
                g.stop();
                if(on)g.arm();
                return;
            }
            v=v.getParent() instanceof View?(View)v.getParent():null;
        }
    }
    private boolean allowed(){
        return Dock.motion() && (energy==null || !energy.isPowerSaveMode());
    }
    private boolean showing(){
        if(!isVisible() || !(getCallback() instanceof View))return false;
        View host=(View)getCallback();
        return host.getBackground()==this && host.isShown() && host.isAttachedToWindow()
                && host.getWindowVisibility()==View.VISIBLE;
    }
    private void arm(){
        pending=true;
        invalidateSelf();
    }
    private void stop(){
        pending=false;
        if(getCallback() instanceof View)((View)getCallback()).removeCallbacks(this);
        if(drift!=null && drift.isStarted())drift.cancel();
        if(phase!=1){phase=1;invalidateSelf();}
    }
    public boolean setVisible(boolean visible,boolean restart){
        boolean change=super.setVisible(visible,restart);
        if(!visible)stop();
        else if(change || restart){stop();arm();}
        return change;
    }
    public void run(){
        if(!showing() || !allowed()){stop();return;}
        if(drift==null){
            drift=ValueAnimator.ofFloat(0,1);
            drift.setDuration(1450);
            drift.setInterpolator(new AccelerateDecelerateInterpolator());
            drift.addUpdateListener(this);
        }
        drift.start();
    }
    public void onAnimationUpdate(ValueAnimator a){
        if(!showing() || !allowed()){stop();return;}
        phase=a.getAnimatedFraction();invalidateSelf();
    }
    private void color(int c,int a){p.setColor(c);p.setAlpha(a*opacity/255);}
    public void draw(Canvas c){
        Rect r=getBounds();if(r.isEmpty())return;
        // A background can be attached before the activity takes window focus.
        // Consume the entrance only after the actual root has become visible.
        if(pending && showing()){
            pending=false;
            if(allowed()){
                phase=0;
                ((View)getCallback()).postOnAnimation(this);
            }
        }
        int state=c.save();
        c.clipRect(r);c.translate(r.left,r.top);
        p.setStyle(Paint.Style.FILL);color(paper,255);c.drawRect(0,0,r.width(),r.height(),p);
        float unit=Math.min(dp,r.width()/350f);
        c.scale(unit,unit);
        final float w=r.width()/unit,h=r.height()/unit,d=1-phase;
        // The middle of the heading and the text column stay clear.
        float x=-11-30*d,y=125+21*d;
        color(Mono.ALERT,29);c.drawCircle(x,y,68,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.9f);
        color(Mono.ALERT,102);c.drawArc(x-82,y-82,x+82,y+82,-62+20*d,119,false,p);
        p.setStyle(Paint.Style.FILL);color(Mono.ALERT,169);c.drawCircle(x+79.21f,y+21.22f,3.2f,p);
        int white=paper==Color.BLACK?Color.WHITE:0xff2f3133;
        color(white,22);
        int turn=c.save();c.translate(w-23+28*d,123-26*d);c.rotate(31-9*d);
        c.drawRoundRect(-13,-86,13,86,13,13,p);
        color(white,47);c.drawRoundRect(-26,-52,-24,44,1,1,p);c.restoreToCount(turn);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);
        color(0xff93979c,65);c.translate(w-9+26*d,h*.70f+30*d);c.rotate(34-14*d);
        c.drawRoundRect(-89,-89,89,89,14,14,p);
        color(0xff93979c,26);p.setStrokeWidth(9f);c.drawRoundRect(-74,-74,74,74,10,10,p);
        c.restoreToCount(state);
    }
    public void setAlpha(int a){opacity=a;invalidateSelf();}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
