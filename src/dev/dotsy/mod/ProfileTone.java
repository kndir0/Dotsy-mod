package dev.dotsy.mod;

import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import cat.narezany.margyt.DotsyBridge;

/** Decide once at the profile root, before decorating any children. Never sample the cover photo. */
final class ProfileTone {
    static final int KEY=0x7e0c0782;
    int light,dark,left=380;
    boolean night;
    static ProfileTone find(View v){
        for(int i=0;i<36 && v!=null;i++,v=Host.parent(v)){
            Object o=v.getTag(KEY);if(o instanceof ProfileTone)return (ProfileTone)o;
        }
        return null;
    }
    static Mono palette(View v){
        ProfileTone tone=find(v);
        if(tone!=null)return new Mono(v.getContext(),tone.night);
        // A tab strip, stat or pill is not a page surface.
        return new Mono(v.getContext(),!Host.bright(DotsyBridge.surface(v)));
    }
    static void apply(View root){
        ProfileTone prev=(ProfileTone)root.getTag(KEY);
        if(prev!=null && !Host.due(root,180))return;
        ProfileTone tone=new ProfileTone();
        tone.read(root,0,root.getWidth());
        int nativePage=Chrome.originalSurface(root);
        if(tone.light!=tone.dark)tone.night=tone.dark>tone.light;
        else if(Host.neutral(nativePage))tone.night=!Host.bright(nativePage);
        else tone.night=prev!=null?prev.night:!Host.bright(DotsyBridge.surface(root));
        root.setTag(KEY,tone);
        Chrome.remember(root);
        Mono m=new Mono(root.getContext(),tone.night);
        tone.left=380;tone.fix(root,0,m);
    }
    void vote(int color,int weight){
        if(!Host.neutral(color))return;
        if(Host.bright(color))light+=weight;else dark+=weight;
    }
    static boolean skip(View v){
        if(!Host.visible(v) || v instanceof EditText || v instanceof SurfaceView || v instanceof TextureView)return true;
        String cls=v.getClass().getName();
        return cls.endsWith("FixedRatioFrameLayout") || cls.endsWith("VerticalViewPager") ||
               cls.endsWith("RecyclerView") && v.getHeight()>v.getResources().getDisplayMetrics().density*180;
    }
    void read(View v,int depth,int width){
        if(depth>24 || --left<0 || (depth>0 && skip(v)))return;
        if(v instanceof TextView){
            TextView t=(TextView)v;CharSequence s=t.getText();if(s==null || s.length()==0 || s.length()>75)return;
            String name=s.toString().trim().toLowerCase(Locale.ROOT);
            if(name.equals("tiktok studio") || name.startsWith("в tiktok с ") || name.startsWith("joined tiktok")
                || Host.statLabel(name)){
                int c=Chrome.originalText(t);
                if(Color.alpha(c)>75 && Host.neutral(c|0xff000000)){
                    int weight=Host.statLabel(name)?2:5;
                    if(Host.bright(c))dark+=weight;else light+=weight;
                }
            }
            return;
        }
        if(v.getWidth()>=width*.73 && v.getHeight()>width*.18 && depth>0){
            Drawable d=v.getBackground();
            if(d instanceof GradientDrawable && Build.VERSION.SDK_INT>=24){
                int[] colors=((GradientDrawable)d).getColors();
                if(colors!=null && colors.length>=2){
                    for(int i=colors.length-1;i>=0;i--)if(Host.neutral(colors[i])){vote(colors[i],20);break;}
                }
            }
            int c=Chrome.originalSurface(v);
            // The very pale TikTok surface can be nested under the feed's black window.
            if(Host.neutral(c) && Host.bright(c))vote(c,4);
        }
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount() && left>0;i++)read(group.getChildAt(i),depth+1,width);
        }
    }
    static void flat(View v,Mono m){
        if(!(v instanceof ViewGroup) || v.getWidth()<m.dp(130))return;
        int c=Host.solid(v.getBackground());
        if(!Host.neutral(c) || Host.bright(c)==(m.paper==Color.WHITE))return;
        if(v.getBackground() instanceof ColorDrawable)Chrome.plain(v,m.paper);
        else if(v.getBackground() instanceof GradientDrawable)Chrome.outline(v,m);
    }
    void fix(View v,int depth,Mono m){
        if(depth>24 || --left<0 || (depth>0 && skip(v)))return;
        if(v instanceof ViewGroup){
            if(depth==0 || v.getWidth()>m.dp(220))flat(v,m);
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount() && left>0;i++)fix(group.getChildAt(i),depth+1,m);
        }else if(v instanceof TextView){
            TextView t=(TextView)v;CharSequence s=t.getText();if(s==null || s.length()==0 || s.length()>120)return;
            String name=s.toString().trim().toLowerCase(Locale.ROOT);
            if(name.equals("tiktok studio") || name.startsWith("в tiktok с ") || name.startsWith("joined tiktok"))
                Host.text(t,m,name.equals("tiktok studio")?m.ink:m.low,false,false);
        }
    }
    static void strip(View v,Mono m){
        if(find(v)!=null){
            for(View parent=Host.parent(v);parent!=null;parent=Host.parent(parent)){
                flat(parent,m);
                if(parent.getTag(KEY)!=null)break;
            }
        }
        Chrome.plain(v,m.paper);
    }
    // Only decorate the image itself. The outer avatar container also owns the plus and bubble.
    static View photo(View v,int depth,int width){
        if(!Host.visible(v) || depth>6)return null;
        if((v instanceof ImageView || v.getClass().getName().contains("Drawee")) &&
            v.getWidth()>=width*.55f && Math.abs(v.getHeight()-v.getWidth())<v.getWidth()*.08f)return v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<Math.min(14,g.getChildCount());i++){
                View found=photo(g.getChildAt(i),depth+1,width);if(found!=null)return found;
            }
        }
        return null;
    }
}
