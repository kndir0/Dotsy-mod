package dev.dotsy.mod;

import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.os.SystemClock;
import cat.narezany.margyt.DotsyBridge;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.regex.*;

/** Decorations of existing inbox controls. The app owns all input, counts and visibility. */
public final class InboxArt extends Drawable implements View.OnAttachStateChangeListener {
    static final int MARK=0x7e0c0781, FILTER=1, CHAT=2, ONLINE=3;
    static final int RED=0xffe11b27;
    static final Pattern LABEL=Pattern.compile("^(основные|запросы|не ?прочитано|непрочитанные|primary|main|requests|unread|message requests|новый чат|new chat|new message)(?:[ ,·(]*([0-9]{1,5}\\+?)\\)?)?$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    static final WeakHashMap<View,Boolean> installed=new WeakHashMap<>();
    static WeakReference<ViewGroup> list=new WeakReference<>(null);
    static long next;
    static final Rect visibleRect=new Rect();
    static final float[] PEN=Symbols.points("edit");
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final float dp;
    final int kind;
    int paper,ink,low,line;
    boolean active,nativeState;
    String title="",count="";
    final WeakReference<View> anchor;
    InboxArt(View v,int type){anchor=new WeakReference<>(v);kind=type;dp=v.getResources().getDisplayMetrics().density;}
    static InboxArt get(View v){Object o=v.getTag(MARK);return o instanceof InboxArt?(InboxArt)o:null;}
    static void remove(View v){
        InboxArt a=get(v);if(a==null)return;
        v.getOverlay().remove(a);v.removeOnAttachStateChangeListener(a);v.setTag(MARK,null);installed.remove(v);
    }
    static void clear(){
        for(View v:installed.keySet().toArray(new View[0]))if(v!=null)remove(v);
        list.clear();next=0;
    }
    public void onViewAttachedToWindow(View v){}
    public void onViewDetachedFromWindow(View v){remove(v);}
    static void show(View v,int type,Mono m,String title,String count,Boolean picked){
        InboxArt a=get(v);
        if(a!=null && type!=a.kind){remove(v);a=null;}
        if(a==null){
            a=new InboxArt(v,type);v.setTag(MARK,a);installed.put(v,true);v.addOnAttachStateChangeListener(a);
            a.setBounds(0,0,v.getWidth(),v.getHeight());v.getOverlay().add(a);
        }
        boolean on=picked!=null?picked:a.nativeState?a.active:Chrome.picked(v) || (v instanceof Checkable && ((Checkable)v).isChecked());
        if(picked!=null)a.nativeState=true;
        boolean resized=a.getBounds().width()!=v.getWidth() || a.getBounds().height()!=v.getHeight();
        if(resized || a.paper!=m.paper || a.active!=on || !a.title.equals(title) || !a.count.equals(count)){
            a.setBounds(0,0,v.getWidth(),v.getHeight());a.title=title;a.count=count;a.active=on;
            a.paper=m.paper;a.ink=m.ink;a.low=m.low;a.line=m.line;a.invalidateSelf();
        }
    }
    static String words(View v){
        CharSequence s=v instanceof TextView?((TextView)v).getText():v.getContentDescription();
        return s==null || s.length()>54?"":s.toString().replace('\u00a0',' ').replace('\u202f',' ').trim();
    }
    static final class Label {
        String title="",count="";int left=36;
        void read(View v,int depth){
            if(depth>5 || --left<0 || v.getVisibility()!=View.VISIBLE)return;
            String s=words(v);
            if(!s.isEmpty()){
                Matcher m=LABEL.matcher(s);
                if(m.matches()){title=m.group(1);if(m.group(2)!=null)count=m.group(2);}
                else if(Host.BADGE.matcher(s).matches())count=s;
            }
            if(v instanceof ViewGroup){
                ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount() && left>0;i++)read(g.getChildAt(i),depth+1);
            }
        }
        boolean chat(){
            return title.equalsIgnoreCase("новый чат")||title.equalsIgnoreCase("new chat")||title.equalsIgnoreCase("new message");
        }
    }
    // Called at the end of the host's folder update, with its actual active flag.
    public static void folder(View v,boolean selected){
        try{
            if(v==null || !DotsyBridge.inboxStyle())return;
            Label label=new Label();label.read(v,0);
            if(label.title.isEmpty() || label.chat()){remove(v);return;}
            show(v,FILTER,Host.theme(Host.parent(v)==null?v:Host.parent(v)),label.title,label.count,selected);
        }catch(RuntimeException|LinkageError unsupported){}
    }
    static boolean button(View v,Mono m){
        String s=words(v);if(s.isEmpty() || !LABEL.matcher(s).matches())return false;
        Label l=new Label();l.read(v,0);boolean chat=l.chat();
        View box=null;
        for(View w=v;w!=null;w=Host.parent(w)){
            if(w.getWidth()>m.dp(chat?260:215) || w.getHeight()>m.dp(chat?82:55))break;
            if(get(w)!=null && get(w).nativeState){box=w;break;}
            if(w.getWidth()<m.dp(chat?81:53) || w.getHeight()<m.dp(chat?34:22))continue;
            if(w.isClickable() || w.getBackground()!=null || w instanceof Checkable){
                box=w;if(w.isClickable())break;
            }
        }
        if(box==null)return false;
        Label all=new Label();all.read(box,0);
        if(!all.title.equalsIgnoreCase(l.title))return false;
        show(box,chat?CHAT:FILTER,m,l.title,all.count,null);return true;
    }
    static boolean avatar(View v,Mono m){
        if(!Host.visible(v) || v.getWidth()<m.dp(34) || v.getWidth()>m.dp(94) || Math.abs(v.getWidth()-v.getHeight())>m.dp(7))return false;
        String cls=v.getClass().getName().toLowerCase(Locale.ROOT);
        return v instanceof ImageView || cls.contains("avatar") || cls.contains("drawee");
    }
    static boolean corner(View dot,View face,int[] xy,int[] loc){
        face.getLocationInWindow(loc);
        float x=(xy[0]+dot.getWidth()*.5f-loc[0])/face.getWidth(),y=(xy[1]+dot.getHeight()*.5f-loc[1])/face.getHeight();
        return (x>.62f && x<1.12f || x>-.12f && x<.38f) && y>.60f && y<1.14f;
    }
    static boolean byAvatar(View dot,Mono m){
        int[] xy=new int[2],loc=new int[2];dot.getLocationInWindow(xy);
        View branch=dot;
        for(int i=0;i<5;i++){
            View parent=Host.parent(branch);
            if(!(parent instanceof ViewGroup) || parent.getHeight()>m.dp(140))break;
            if(avatar(parent,m) && corner(dot,parent,xy,loc))return true;
            ViewGroup g=(ViewGroup)parent;
            for(int j=0;j<Math.min(16,g.getChildCount());j++){
                View a=g.getChildAt(j);if(a==branch)continue;
                if(avatar(a,m) && corner(dot,a,xy,loc))return true;
                if(a instanceof ViewGroup && a.getWidth()<=m.dp(105)){
                    ViewGroup wrap=(ViewGroup)a;
                    for(int k=0;k<Math.min(8,wrap.getChildCount());k++){
                        View b=wrap.getChildAt(k);if(avatar(b,m) && corner(dot,b,xy,loc))return true;
                    }
                }
            }
            branch=parent;
        }
        return false;
    }
    static boolean status(View v,Mono m){
        if(v instanceof TextView || v.getWidth()<m.dp(6) || v.getWidth()>m.dp(23) ||
           Math.abs(v.getHeight()-v.getWidth())>m.dp(3) || v.getAlpha()<.1f)return false;
        String desc=words(v).toLowerCase(Locale.ROOT);
        if(desc.contains("offline") || desc.contains("не в сети") || desc.contains("live") ||
           desc.contains("эфир") || desc.contains("создать") || desc.contains("добав") || desc.contains("+"))return false;
        String cls=v.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        boolean known=desc.equals("в сети")||desc.equals("онлайн")||desc.equals("online")||desc.equals("active now")
            || cls.contains("onlinedot")||cls.contains("activestatus")||cls.contains("presence")||cls.contains("onlineindicator");
        if(!known){
            if(v.isClickable() || !desc.isEmpty() || v instanceof ViewGroup && ((ViewGroup)v).getChildCount()>0)return false;
            Drawable art=v instanceof ImageView?((ImageView)v).getDrawable():null;
            if(art instanceof BitmapDrawable || art instanceof Ink || art instanceof Host.Dots || art instanceof Animatable)return false;
            int c=Host.solid(art);if(c==0)c=Host.solid(v.getBackground());
            if(v.getBackgroundTintList()!=null)c=v.getBackgroundTintList().getDefaultColor();
            if(v instanceof ImageView && ((ImageView)v).getImageTintList()!=null)c=((ImageView)v).getImageTintList().getDefaultColor();
            boolean tint=Color.alpha(c)>150 && (Color.green(c)>Color.red(c)+23 || Color.blue(c)>Color.red(c)+18);
            boolean shape=art instanceof GradientDrawable || art instanceof ColorDrawable;
            if(v.getWidth()>m.dp(18) || art!=null && !shape || !tint)return false;
        }
        return byAvatar(v,m);
    }
    static void presence(View v,Mono m){
        InboxArt old=get(v);
        if(status(v,m))show(v,ONLINE,m,"","",null);
        else if(old!=null && old.kind==ONLINE)remove(v);
    }
    // The floating compose action may be a sibling of the list or outside its pager.
    static void actions(View start,Mono m){
        View scope=start;
        for(int i=0;i<14;i++){
            View up=Host.parent(scope);if(up==null || up==start.getRootView())break;
            scope=up;
            if(up.getId()==android.R.id.content || up.getClass().getName().endsWith("VerticalViewPager"))break;
        }
        search(scope,m,new int[]{500},0);
    }
    static void search(View v,Mono m,int[] budget,int depth){
        if(!Host.visible(v) || depth>32 || --budget[0]<0 || v instanceof EditText || v.getAlpha()<=0)return;
        String cls=v.getClass().getName();
        if(cls.endsWith("MultiSelectConstraintLayout") || cls.endsWith("FixedRatioFrameLayout") ||
            v instanceof SurfaceView || v instanceof TextureView || v instanceof android.webkit.WebView)return;
        InboxArt prev=get(v);
        if(prev!=null && prev.kind!=ONLINE){
            Label check=new Label();check.read(v,0);
            if(check.title.isEmpty() || (prev.kind==CHAT)!=check.chat())remove(v);
            else {show(v,prev.kind,m,check.title,check.count,null);return;}
        }
        if(v.getWidth()<=m.dp(260) && v.getHeight()<=m.dp(85) && button(v,m))return;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=g.getChildCount()-1;i>=0 && budget[0]>0;i--)search(g.getChildAt(i),m,budget,depth+1);
        }
    }
    static void watch(ViewGroup v){
        if(list.get()!=v){list=new WeakReference<>(v);next=0;}
    }
    static void frame(){
        ViewGroup g=list.get();if(g==null || !g.isAttachedToWindow() || !g.isShown())return;
        long now=SystemClock.uptimeMillis();if(now<next)return;next=now+230;
        if(g.getGlobalVisibleRect(visibleRect) && DotsyBridge.inboxStyle())Host.inbox(g,true);
    }
    void centre(Canvas c,String s,float x,float y,float max,float size,Typeface face,int color){
        p.setColor(color);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(face);p.setTextSize(size);p.setTextScaleX(1);
        float width=p.measureText(s);if(width>max && max>0)p.setTextScaleX(max/width);
        c.drawText(s,x,y-(p.descent()+p.ascent())/2,p);p.setTextScaleX(1);
    }
    public void draw(Canvas c){
        View v=anchor.get();if(v==null || v.getVisibility()!=View.VISIBLE)return;
        float w=getBounds().width(),h=getBounds().height(),u=dp,y=h*.5f;
        if(w<=0 || h<=0)return;
        p.setStyle(Paint.Style.FILL);
        if(kind==ONLINE){
            float r=Math.min(w,h)*.5f,x=w*.5f;
            p.setColor(paper);c.drawCircle(x,y,r,p);p.setColor(ink);c.drawCircle(x,y,.88f*r,p);
            p.setColor(paper);
            for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawCircle(x+(float)Math.cos(a)*r*.60f,y+(float)Math.sin(a)*r*.60f,.10f*r,p);}
            p.setColor(RED);c.drawCircle(x,y,.34f*r,p);return;
        }
        boolean chat=kind==CHAT,fill=chat || active;
        int bg=fill?ink:paper,fg=fill?paper:ink;
        float radius=chat?Math.min(y,15*u):Math.min(y,9*u);
        if(!chat){p.setColor(paper);c.drawRect(0,0,w,h,p);}
        p.setColor(v.isPressed()?(bg==Color.BLACK?0xff313132:0xffe4e4e5):bg);
        c.drawRoundRect(0,0,w,h,radius,radius,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,.7f*u));p.setColor(line);
        c.drawRoundRect(.5f*u,.5f*u,w-.5f*u,h-.5f*u,radius,radius,p);p.setStyle(Paint.Style.FILL);
        if(chat){
            float f=Math.min(h*.45f,23*u)/24;
            p.setColor(fg);for(int i=0;i<PEN.length;i+=2)c.drawCircle(23*u+(PEN[i]-12)*f,y+(PEN[i+1]-12)*f,1.04f*f,p);
            p.setColor(RED);for(int i=0;i<3;i++)c.drawCircle(w-13*u,y+(i-1)*4*u,1.15f*u,p);
            centre(c,title,w/2+7*u,y,w-62*u,Math.min(h*.34f,15*u),Mono.body,fg);return;
        }
        float left=active?16*u:7*u,right=w-7*u;
        if(active){p.setColor(RED);c.drawCircle(9*u,y,2.4f*u,p);}
        if(!count.isEmpty()){
            float cw=Math.min(w*.33f,Math.max(17,7+count.length()*6)*u),ch=Math.min(17*u,h*.69f);
            p.setColor(active?RED:ink);c.drawRoundRect(right-cw,y-ch/2,right,y+ch/2,ch/2,ch/2,p);
            centre(c,count,right-cw/2,y,cw-5*u,Math.min(11.5f*u,ch*.74f),Mono.matrix,active?Color.WHITE:paper);
            right-=cw+4*u;
        }
        centre(c,title,(left+right)*.5f,y,right-left,Math.min(13*u,h*.49f),Mono.body,fg);
    }
    public void setAlpha(int a){} public void setColorFilter(ColorFilter f){} public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
