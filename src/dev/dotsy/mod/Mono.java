package dev.dotsy.mod;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

final class Mono {
    static int ALERT=0xFFD71921;
    static Typeface matrix,body,defaultBody;
    final int paper,ink,low,line,card;
    final Context ctx;
    Mono(Context c){this(c,null);}
    Mono(Context c,Boolean nativeNight){
        ctx=c;Entry.init(c);
        int choice=Entry.prefs.getInt("mono",0);
        boolean night=(c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        boolean dark=nativeNight!=null?nativeNight:(choice==0 || choice==2 && night);
        paper=dark?Color.BLACK:Color.WHITE;
        ink=dark?Color.WHITE:Color.BLACK;
        card=dark?0xff0c0c0c:0xfff6f6f6;
        low=dark?0xffb5b5b5:0xff484848;
        line=dark?0xff353535:0xffc7c7c7;
        if(matrix==null)matrix=Details.face(c,"DotsyMatrix");
        if(defaultBody==null)defaultBody=Details.face(c,"dotsyUI");
        String selection=cat.narezany.margyt.DotsyBridge.font();
        Typeface choiceFace=Details.face(c,selection);
        body=choiceFace==null || choiceFace==matrix || "DotsyText".equals(selection)?defaultBody:choiceFace;
    }
    static Typeface load(Context c,String name){
        try{return Typeface.createFromAsset(c.getAssets(),"dotsy/"+name);}
        catch(RuntimeException missing){return Typeface.MONOSPACE;}
    }
    static void display(TextView t){t.setTypeface(matrix);t.setLetterSpacing(.035f);}
    int dp(float d){return Math.round(d*ctx.getResources().getDisplayMetrics().density);}
    GradientDrawable box(boolean invert){
        GradientDrawable g=new GradientDrawable();g.setColor(invert?ink:card);
        g.setCornerRadius(dp(Dna.radius()));g.setStroke(Math.max(1,dp(.65f)),invert?paper:line);return g;
    }
    TextView label(String value,int sp,int color){
        TextView t=new TextView(ctx);
        t.setTypeface(body);t.setTextColor(color);t.setTextSize(sp);t.setText(value);
        t.setGravity(Gravity.CENTER_VERTICAL);t.setIncludeFontPadding(true);t.setLineSpacing(dp(2),1);return t;
    }
    static void menuStyle(TextView t){
        t.setTag(0x7e0c0658,Boolean.TRUE);t.setTypeface(TypePair.menu(t.getContext()));
        cat.narezany.margyt.DotsyBridge.keep(t);
    }
    TextView title(String value,int size){TextView t=label(value,size,ink);menuStyle(t);return t;}
    TextView text(String value,int size){return label(value,size,ink);}
    TextView key(String title,boolean inverse){
        TextView t=label(title,16,inverse?paper:ink);t.setGravity(Gravity.CENTER);
        t.setPadding(dp(13),dp(10),dp(13),dp(10));t.setMinHeight(dp(50));t.setBackground(box(inverse));t.setFocusable(true);
        return t;
    }
}
