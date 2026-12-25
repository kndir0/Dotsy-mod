package dev.dotsy.mod;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import android.widget.TextView;
import java.util.WeakHashMap;

/** Drawing hooks for the original settings. No changes to the underlying actions. */
public final class Grid {
    private static final WeakHashMap<Path,float[]> points=new WeakHashMap<>();
    public static boolean allowMotion(){return Dock.motion();}
    private static android.animation.ObjectAnimator scale(View v,float amount,long time){
        android.animation.ObjectAnimator animator=android.animation.ObjectAnimator.ofPropertyValuesHolder(v,
            android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X,amount),
            android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y,amount));
        animator.setDuration(time);animator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f));return animator;
    }
    static void action(View v){
        if(!Dock.motion() || v.getStateListAnimator()!=null || !v.isClickable()
            || v instanceof android.widget.EditText || v instanceof android.widget.SeekBar)return;
        if(!(v instanceof android.widget.LinearLayout || v instanceof TextView || v instanceof android.widget.ImageView))return;
        android.animation.StateListAnimator state=new android.animation.StateListAnimator();
        state.addState(new int[]{android.R.attr.state_enabled,android.R.attr.state_pressed},scale(v,.977f,85));
        state.addState(new int[0],scale(v,1,145));
        v.setStateListAnimator(state);
    }
    public static boolean dark(Context c){Entry.init(c);return new Mono(c).paper==Color.BLACK;}
    public static void rowTitle(TextView v){
        cat.narezany.margyt.DotsyBridge.keep(v);
        if(Mono.body==null)new Mono(v.getContext());
        v.setTextSize(16);v.setTypeface(Mono.body);
        v.setMaxLines(2);v.setBackground(null);
    }
    public static void rowBadge(android.widget.ImageView v){
        v.setClipToOutline(false);v.setBackgroundColor(Color.BLACK);
        v.setImageDrawable(new Account.Badge());
        v.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    public static void font(TextView t){
        if(!Entry.active() || t==null || Boolean.TRUE.equals(t.getTag(0x7e0c0656)))return;
        if(Mono.body==null)new Mono(t.getContext());
        Typeface face=t.getTypeface();
        if(Boolean.TRUE.equals(t.getTag(0x7e0c0658))){
            Typeface header=TypePair.menu(t.getContext());
            if(face!=header)t.setTypeface(header);
            return;
        }
        if(face==Mono.matrix || face==Mono.body || face==Typeface.MONOSPACE)return;
        t.setTypeface(Mono.body);
    }
    public static void bind(android.app.Activity a,View root){
        if(root==null || !(a instanceof Navigator))return;
        Mono m=new Mono(a);
        android.view.ViewTreeObserver observer=root.getViewTreeObserver();
        WeakHashMap<View,Boolean> seen=new WeakHashMap<>();
        observer.addOnGlobalLayoutListener(()->{
            if(!a.isDestroyed() && !a.isFinishing())style(root,m,seen,0);
        });
    }
    static void style(View v,Mono m,WeakHashMap<View,Boolean> seen,int depth){
        if(depth>32 || v==null)return;
        if(v instanceof TextView)font((TextView)v);
        if(seen.put(v,true)==null){
            action(v);
            if(v instanceof TextView){
                TextView t=(TextView)v;cat.narezany.margyt.DotsyBridge.keep(t);
                float sp=t.getTextSize()/t.getResources().getDisplayMetrics().scaledDensity;
                if(sp>=12 && sp<18 && !Boolean.TRUE.equals(t.getTag(0x7e0c0656)) && t.getTag(0x7e0c0657)==null){
                    t.setTag(0x7e0c0657,Boolean.TRUE);t.setTextSize(sp+1);
                }
            }
            if(v.getElevation()>0)v.setElevation(0);
            Drawable bg=v.getBackground();
            if(bg instanceof GradientDrawable){
                GradientDrawable g=(GradientDrawable)bg.mutate();
                g.setCornerRadius(m.dp(Dna.radius()));
                if(android.os.Build.VERSION.SDK_INT>=24 && g.getColors()!=null)g.setColor(m.card);
            }
            if(v.getClipToOutline())v.setClipToOutline(false);
        }
        if(v instanceof android.view.ViewGroup){
            android.view.ViewGroup g=(android.view.ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++)style(g.getChildAt(i),m,seen,depth+1);
        }
    }
    public static void background(View view){
        if(!Entry.active() || view==null)return;
        Mono m=new Mono(view.getContext());
        Geometry.install(view,m);
    }
    public static Drawable plate(int color){
        int c=Color.red(color)*30+Color.green(color)*59+Color.blue(color)*11;
        int y=c/100;
        int ink=Color.argb(Color.alpha(color),y,y,y);
        GradientDrawable g=new GradientDrawable();g.setColor(ink);g.setCornerRadius(7*android.content.res.Resources.getSystem().getDisplayMetrics().density);
        if(Color.alpha(color)>80)g.setStroke(1,y>127?0x55000000:0x55ffffff);
        return g;
    }
    private static final Paint togglePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    public static void toggle(View v,Canvas c,Paint p,float position,int surface){
        float pitch=Math.min(v.getWidth()/7.6f,v.getHeight()/3.7f);
        boolean light=Color.red(surface)*30+Color.green(surface)*59+Color.blue(surface)*11>12750;
        if(Color.alpha(surface)==0)light=!dark(v.getContext());
        Paint dots=togglePaint;
        boolean moving=position>0 && position<1 && Matrix.motion();
        float centre=1+4*Math.max(0,Math.min(1,position));
        for(int y=0;y<3;y++)for(int x=0;x<7;x++){
            float power=Math.min(1,Math.max(0,2-Math.abs(x-centre)));
            boolean wave=moving && Math.abs(x-6*position)<1;
            boolean hot=position>.55f && x>=5 && y<2;
            dots.setColor(hot || wave?Mono.ALERT:light?Color.BLACK:Color.WHITE);
            dots.setAlpha(wave?255:hot?(y==0?255:158):52+(int)(203*power));
            c.drawCircle(v.getWidth()*.5f+(x-3)*pitch,v.getHeight()*.5f+(y-1)*pitch,pitch*.34f,dots);
        }
    }
    public static void glyph(Canvas c,Path path,Paint original){
        if(!Entry.active()){c.drawPath(path,original);return;}
        float[] xy=points.get(path);
        if(xy==null){
            Path scaled=new Path();android.graphics.Matrix matrix=new android.graphics.Matrix();matrix.setScale(4,4);
            path.transform(matrix,scaled);Region mask=new Region();mask.setPath(scaled,new Region(0,0,96,96));
            float[] buf=new float[512];int n=0;
            for(int y=4;y<96;y+=8)for(int x=4;x<96;x+=8){
                if(mask.contains(x,y)||mask.contains(x-1,y)||mask.contains(x+1,y)){
                    buf[n++]=x*.25f;buf[n++]=y*.25f;
                }
            }
            xy=java.util.Arrays.copyOf(buf,n);points.put(path,xy);
        }
        if(xy.length<8){c.drawPath(path,original);return;}
        Paint p=new Paint(original);p.setStyle(Paint.Style.FILL);p.setShader(null);
        int color=original.getColor(),level=(Color.red(color)*30+Color.green(color)*59+Color.blue(color)*11)/100;
        p.setColor(Color.argb(original.getAlpha(),level,level,level));
        for(int i=0;i<xy.length;i+=2)c.drawCircle(xy[i],xy[i+1],.78f,p);
    }
}
