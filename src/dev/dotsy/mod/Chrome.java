package dev.dotsy.mod;

import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import cat.narezany.margyt.DotsyBridge;
import java.util.Locale;
import java.util.ArrayList;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** Called by the existing Margy view recognizers on UI layout. No windows, touch hooks or new root views. */
public final class Chrome {
    private static final String[] NAV={"home","group","add","mail","user","","note"};
    private static final String[] RAIL={"heart","chat","save","arrow"};
    private static final WeakHashMap<View,Integer> plates=new WeakHashMap<>();
    private static final WeakHashMap<View,Long> sampled=new WeakHashMap<>();
    private static final WeakHashMap<View,WeakReference<ImageView>> railButtons=new WeakHashMap<>();
    // Originals belong to the view itself. The index never retains a screen or its recycled rows.
    private static final int PRIOR=0x7e0c0658, FONT_LOCK=0x7e0c0f01;
    private static final WeakHashMap<View,Integer> touched=new WeakHashMap<>();
    static int area;
    private static final class Prior {
        final Drawable background,foreground;
        final float elevation;
        final boolean clip;
        final ViewOutlineProvider outline;
        Typeface type;android.content.res.ColorStateList colors,tint;
        Drawable icon;ColorFilter filter;ImageView.ScaleType scale;
        Object fontTag;int lastColor,paintColor;boolean painted;
        Prior(View v){
            Drawable d=v.getBackground();
            background=d instanceof ColorDrawable?new ColorDrawable(((ColorDrawable)d).getColor()):d;
            foreground=v.getForeground();elevation=v.getElevation();clip=v.getClipToOutline();outline=v.getOutlineProvider();
            if(v instanceof TextView){TextView t=(TextView)v;type=t.getTypeface();colors=t.getTextColors();fontTag=t.getTag(FONT_LOCK);}
            if(v instanceof ImageView){ImageView i=(ImageView)v;icon=i.getDrawable();tint=i.getImageTintList();scale=i.getScaleType();filter=i.getColorFilter();}
        }
        void reset(View v){
            v.setBackground(background);
            if(v.getForeground() instanceof Under || v.getForeground() instanceof Host.Rule || v.getForeground() instanceof Host.TabMark)v.setForeground(foreground);
            v.setElevation(elevation);v.setClipToOutline(clip);v.setOutlineProvider(outline);
            if(v instanceof TextView){TextView t=(TextView)v;t.setTag(FONT_LOCK,fontTag);t.setTypeface(type);t.setTextColor(colors);}
            if(v instanceof ImageView){
                ImageView i=(ImageView)v;if(i.getDrawable() instanceof Ink || i.getDrawable() instanceof Host.Dots || i.getDrawable() instanceof Reactions.Heart){
                    i.setImageDrawable(icon);i.setImageTintList(tint);i.setScaleType(scale);i.setColorFilter(filter);
                }
            }
        }
    }
    static int originalText(TextView t){
        Object o=t.getTag(PRIOR);
        if(o instanceof Prior && ((Prior)o).colors!=null){
            Prior prior=(Prior)o;
            if(t.getCurrentTextColor()!=prior.lastColor && prior.lastColor!=0)prior.colors=t.getTextColors();
            return prior.colors.getColorForState(t.getDrawableState(),prior.colors.getDefaultColor());
        }
        return t.getCurrentTextColor();
    }
    static void contrast(TextView t,int color){
        if(t.getCurrentTextColor()!=color)t.setTextColor(color);
        Object o=t.getTag(PRIOR);if(o instanceof Prior)((Prior)o).lastColor=color;
    }
    static int originalSurface(View v){
        Object o=v.getTag(PRIOR);
        if(o instanceof Prior && ((Prior)o).painted && Host.solid(v.getBackground())==((Prior)o).paintColor)
            return Host.solid(((Prior)o).background);
        return Host.solid(v.getBackground());
    }
    static void dockRemember(View v){if(v.getTag(PRIOR)==null)touched.put(v,3);}
    static void remember(View v){
        if(v.getTag(PRIOR)==null){v.setTag(PRIOR,new Prior(v));touched.put(v,area);}
    }
    public static void reset(String key,boolean on){
        if(on || android.os.Looper.myLooper()!=android.os.Looper.getMainLooper())return;
        int target="md3_feed".equals(key)?1:"md3_profile".equals(key)?2:"nav_capsule".equals(key)?3:0;
        if("md3_inbox".equals(key))target=4;
        if(target==0)return;
        Halo.clear(target);
        if(target==4)InboxArt.clear();
        for(View v:touched.keySet().toArray(new View[0])){
            Integer which=touched.get(v);if(v==null || which==null || which!=target)continue;
            if(target==2){v.setTag(ProfileTone.KEY,null);v.setTag(Host.PASS,null);}
            Object old=v.getTag(PRIOR);touched.remove(v);plates.remove(v);sampled.remove(v);v.setTag(PRIOR,null);
            try{if(target==3)Dock.release(v);if(old instanceof Prior)((Prior)old).reset(v);}catch(RuntimeException ignored){}
        }
        if(target==1){Reactions.clear();FeedCopy.restoreAll();Timeline.restoreAll();sampled.clear();railButtons.clear();releaseLine();feedRoot.clear();tabs.clear();}
        if(target==3)navRoot.clear();
    }
    private static boolean usable(View v){return v!=null && v.getVisibility()==View.VISIBLE && android.os.Looper.myLooper()==android.os.Looper.getMainLooper();}
    static boolean styled(View v){return v.getTag(PRIOR) instanceof Prior;}
    static void plain(View v,int color){
        remember(v);Drawable d=v.getBackground();
        if(!(d instanceof ColorDrawable) || ((ColorDrawable)d).getColor()!=color)v.setBackgroundColor(color);
        Object o=v.getTag(PRIOR);if(o instanceof Prior){((Prior)o).painted=true;((Prior)o).paintColor=color;}
        if(v.getElevation()>0)v.setElevation(0);
    }
    static void outline(View v,Mono m){
        remember(v);Integer last=plates.get(v);
        if(last!=null && last==m.paper && v.getBackground() instanceof GradientDrawable)return;
        v.setBackground(m.box(false));v.setElevation(0);v.setClipToOutline(false);plates.put(v,m.paper);
    }
    private static void label(TextView t,Mono m,boolean dot,int color){
        if(t instanceof EditText || t.getText()==null || t.getText().length()==0 || t.getText().length()>70)return;
        remember(t);Typeface f=Mono.body;
        if(area==2 && color==m.ink && dot && Host.number(t.getText()) && t.getWidth()>=m.dp(17))f=Mono.matrix;
        else if(area==2 && dot && f==Mono.defaultBody)f=TypePair.feed(m.ctx,t.getText());
        if(t.getTypeface()!=f){DotsyBridge.keep(t);t.setTypeface(f);}
        if(area==2 && Host.lightOnLight(t,m))Host.shade(t,m);
        contrast(t,color);
    }
    static boolean picked(View v){
        for(int i=0;i<3 && v!=null;i++){
            if(v.isSelected() || v.isActivated())return true;
            v=v.getParent() instanceof View?(View)v.getParent():null;
        }return false;
    }
    private static final class Under extends Drawable {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int color;final boolean solid;final long born=Dock.motion()?android.os.SystemClock.uptimeMillis():0;
        Under(int color,boolean solid){this.color=color;this.solid=solid;pen.setColor(color);}
        public void draw(Canvas c){
            Rect r=getBounds();float step=Math.max(2,Math.min(r.height()/9f,r.width()/10f));float center=r.exactCenterX(),y=r.bottom-step*.65f;
            if(solid)c.drawRect(center-r.width()*.22f,y-step*.25f,center+r.width()*.22f,y+step*.25f,pen);
            else {
                int alpha=pen.getAlpha();float t=born==0?1:Math.min(1,(android.os.SystemClock.uptimeMillis()-born)/210f);
                for(int i=-2;i<=2;i++){
                    pen.setColor(i==0?Mono.ALERT:color);pen.setAlpha(Math.round(alpha*Math.min(1,Math.max(0,3*t-Math.abs(i)*.45f))));
                    c.drawCircle(center+step*i,y,step*(i==0?.44f:.35f),pen);
                }
                pen.setAlpha(alpha);if(t<1)invalidateSelf();
            }
        }
        public void setAlpha(int a){pen.setAlpha(a);}
        public void setColorFilter(ColorFilter f){pen.setColorFilter(f);}
        public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    static void underline(View v,boolean selected,int color,boolean solid){
        remember(v);Drawable d=v.getForeground();
        if(!selected){if(d instanceof Under)v.setForeground(null);return;}
        if(d==null || d instanceof Under && ((Under)d).color!=color)v.setForeground(new Under(color,solid));
    }
    static ImageView image(View v,int depth,int min,int max){
        if(!usable(v) || depth<0)return null;
        if(v instanceof ImageView){
            ImageView iv=(ImageView)v;float dp=v.getResources().getDisplayMetrics().density;
            float w=v.getWidth()/dp,h=v.getHeight()/dp;
            if(w>=min && h>=min && w<=max && h<=max && iv.getDrawable()!=null)return iv;
        }
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<Math.min(14,group.getChildCount());i++){
                ImageView found=image(group.getChildAt(i),depth-1,min,max);if(found!=null)return found;
            }
        }
        return null;
    }
    static void icon(View v,String name,Mono m,int color,int selected,int size){
        if(name.isEmpty())return;
        ImageView iv=image(v,5,14,64);if(iv==null)return;
        Drawable cur=iv.getDrawable();
        if(cur instanceof Animatable && ((Animatable)cur).isRunning())return;
        if(cur instanceof BitmapDrawable && (name.equals("user") || name.equals("live")))return;
        if(cur instanceof Ink){
            Ink old=(Ink)cur;if(old.name.equals(name)&&old.normal==color&&old.chosen==selected)return;
        }
        remember(iv);
        iv.setImageTintList(null);iv.clearColorFilter();
        iv.setImageDrawable(new Ink(name,color,selected,m.dp(size)));
    }
    private static final String[] FEED={"live","эфир","общество","подписки","рекомендации","друзья","для вас","following","friends","for you","stem","explore","nearby","найти","поиск","search"};
    private static boolean tab(String s){
        for(String name:FEED)if(s.equals(name))return true;
        return false;
    }
    private static void paint(View v,Mono m,int depth,int part){
        if(depth<0 || !usable(v) || v instanceof EditText || v instanceof android.webkit.WebView || v instanceof SurfaceView || v instanceof TextureView)return;
        if(v instanceof TextView){
            TextView t=(TextView)v;CharSequence text=t.getText();if(text==null || text.length()==0 || text.length()>55)return;
            String value=text.toString().trim().toLowerCase(Locale.ROOT);
            boolean on=picked(v);
            if(part==0){
                if(!tab(value))return;
                if(tracking)tabs.add(new WeakReference<>(t));
                label(t,m,true,on?Color.WHITE:0xffcbcbcb);underline(t,on,Color.WHITE,false);
            }else if(part==1){
                if(value.matches("[0-9]+[+]?")){plain(t,Mono.ALERT);label(t,m,false,Color.WHITE);}
                else if(value.length()<=19)label(t,m,false,on?m.ink:m.low);
            }else if(part==2){
                boolean edit=value.equals("изменить") || value.equals("изменить профиль") || value.equals("edit profile");
                boolean share=value.equals("поделиться") || value.equals("поделиться профилем") || value.equals("share profile");
                if(edit || share){
                    View action=v;for(int n=0;n<2 && !action.isClickable() && action.getParent() instanceof View;n++)action=(View)action.getParent();
                    if(action.isClickable() && action.getHeight()<=m.dp(78) && action.getWidth()<=m.dp(340)){
                        outline(action,m);icon(action,edit?"edit":"share",m,m.ink,m.ink,19);
                    }
                }
                boolean counter=Host.statLabel(value);
                if(counter)Host.text(t,m,m.low,false,false);
                else label(t,m,edit||share||value.length()<22&&!value.startsWith("@"),m.ink);
            }else if(part==3)label(t,m,true,Color.WHITE);
            else if(part==4)label(t,m,true,on?m.ink:m.low);
            return;
        }
        if(!(v instanceof ViewGroup))return;
        ViewGroup group=(ViewGroup)v;
        if(group.getChildCount()>36)return;
        for(int i=0;i<group.getChildCount();i++)paint(group.getChildAt(i),m,depth-1,part);
    }
    // The host updates selection during swipes without necessarily laying out the bar again.
    private static WeakReference<ViewGroup> feedRoot=new WeakReference<>(null),navRoot=new WeakReference<>(null);
    private static final ArrayList<WeakReference<TextView>> tabs=new ArrayList<>();
    private static boolean tracking;
    private static int feedMask;
    private static WeakReference<View> lineRoot=new WeakReference<>(null);
    private static WeakReference<Paint> line=new WeakReference<>(null);
    private static int lineAlpha;
    private static void releaseLine(){
        Paint p=line.get();View host=lineRoot.get();
        if(p!=null && p.getAlpha()==0){p.setAlpha(lineAlpha);if(host!=null)host.invalidate();}
        line.clear();lineRoot.clear();
    }
    private static int feedState(){
        int bits=0;
        for(int i=0;i<tabs.size() && i<30;i++){
            TextView t=tabs.get(i).get();
            if(t!=null && t.getVisibility()==View.VISIBLE && picked(t))bits|=1<<i;
        }
        return bits;
    }
    private static void syncLine(ViewGroup root){
        // Use the same optional Paint accessor as Md3.underline. Never hide the stock
        // line when a tab has an existing foreground or no active label was identified.
        TextView active=null;
        if(Integer.bitCount(feedMask)==1)active=tabs.get(Integer.numberOfTrailingZeros(feedMask)).get();
        if(active==null || !(active.getForeground() instanceof Under)){releaseLine();return;}
        Paint stock=line.get();
        if(stock==null && lineRoot.get()==null){
            View host=active;
            for(int i=0;host!=null && i<9;i++){
                if(host instanceof ViewGroup){
                    try{
                        Object paint=host.getClass().getMethod("getMSelectedIndicatorPaint").invoke(host);
                        if(paint instanceof Paint){
                            stock=(Paint)paint;lineAlpha=stock.getAlpha();
                            line=new WeakReference<>(stock);lineRoot=new WeakReference<>(host);break;
                        }
                    }catch(ReflectiveOperationException|RuntimeException ignored){}
                }
                if(host==root)break;
                host=host.getParent() instanceof View?(View)host.getParent():null;
            }
            if(stock==null)lineRoot=new WeakReference<View>(root);
        }
        if(stock!=null && stock.getAlpha()!=0){stock.setAlpha(0);root.invalidate();}
    }
    public static void refresh(){
        try{InboxArt.frame();}catch(RuntimeException|LinkageError unsupported){}
        try{Reactions.frame();}catch(RuntimeException|LinkageError unsupported){}
        try{
            ViewGroup top=feedRoot.get();
            if(top!=null && top.isAttachedToWindow() && top.isShown() && feedState()!=feedMask)top(top);
            ViewGroup bar=navRoot.get();
            if(bar!=null && bar.isAttachedToWindow() && bar.isShown()){
                Drawable strip=bar.getForeground();
                if(strip instanceof Dock.State && ((Dock.State)strip).matches(bar))((Dock.State)strip).update();
                else bottom(bar);
            }
        }catch(RuntimeException|LinkageError ignored){}
    }
    /** MusicTab.dress runs even after NavBar has finished. Respect the user's toggle here too. */
    public static boolean music(ViewGroup tab,ImageView iv){
        try{
            if(!DotsyBridge.navStyle() || !usable(tab) || !usable(iv))return false;
            if(tab.getParent() instanceof ViewGroup && ((ViewGroup)tab.getParent()).getForeground() instanceof Dock.State)return true;
            boolean selected=DotsyBridge.musicChosen(tab);
            Drawable current=iv.getDrawable();
            if(current instanceof Ink && "note".equals(((Ink)current).name)
                    && selected==(((Ink)current).normal==((Ink)current).chosen)
                    && iv.getImageTintList()==null && iv.getColorFilter()==null)return true;
            area=3;remember(iv);
            Mono m=new Mono(tab.getContext());
            iv.setImageTintList(null);iv.clearColorFilter();
            iv.setImageDrawable(new Ink("note",selected?m.ink:m.low,m.ink,m.dp(27)));
            return true;
        }catch(RuntimeException|LinkageError ignored){return false;}
    }
    public static boolean bottom(ViewGroup bar){
        if(!usable(bar))return false;
        try{
            DotsyBridge.syncMusic(bar);
            if(!DotsyBridge.navStyle()){Dock.release(bar);return true;}
            area=3;
            if(navRoot.get()!=bar)navRoot=new WeakReference<>(bar);
            return Dock.bind(bar,NAV);
        }catch(RuntimeException|LinkageError unsupported){Dock.release(bar);return false;}
    }
    public static void top(ViewGroup v){
        if(!DotsyBridge.feedStyle())return;
        area=1;
        if(!usable(v))return;
        try{
            Mono m=new Mono(v.getContext());
            if(feedRoot.get()!=v){releaseLine();feedRoot=new WeakReference<>(v);}
            tabs.clear();tracking=true;
            try{paint(v,m,7,0);}finally{tracking=false;}
            feedMask=feedState();syncLine(v);
            // Leave the feed behind the tabs visible, including during vertical swipes.
        }catch(RuntimeException|LinkageError ignored){}
    }
    public static void shortcut(View v,boolean search){
        if(!DotsyBridge.feedStyle())return;
        area=1;
        if(!usable(v))return;
        try{Mono m=new Mono(v.getContext());icon(v,search?"find":"live",m,m.ink,m.ink,24);paint(v,m,3,0);}
        catch(RuntimeException|LinkageError ignored){}
    }
    public static void stat(View v){
        if(!DotsyBridge.profileStyle())return;
        area=2;
        if(!usable(v))return;
        try{Mono m=ProfileTone.palette(v);if(v instanceof TextView)label((TextView)v,m,true,m.ink);else paint(v,m,2,2);}
        catch(RuntimeException|LinkageError ignored){}
    }
    public static void header(ViewGroup v){
        if(!DotsyBridge.profileStyle())return;
        area=2;
        if(!usable(v))return;
        try{Mono m=ProfileTone.palette(v);paint(v,m,9,2);Host.head(v,m);}
        catch(RuntimeException|LinkageError ignored){}
    }
    public static void column(ViewGroup v,boolean oldStyle,int head,int edit,int handle,int college,int tabs){
        if(!DotsyBridge.profileStyle())return;
        area=2;
        if(!usable(v))return;
        try{
            Mono m=ProfileTone.palette(v);
            for(int id:new int[]{head,edit,handle,college}){
                if(id<=0)continue;
                View part=v.findViewById(id);if(!usable(part))continue;
                if(id==edit)outline(part,m);paint(part,m,8,2);
            }
            ProfileTone.flat(v,m);
        }catch(RuntimeException|LinkageError ignored){}
    }
    public static void cell(View v){
        if(!DotsyBridge.profileStyle())return;
        area=2;
        if(!usable(v))return;
        try{
            remember(v);if(v.getClipToOutline())v.setClipToOutline(false);
            if(v.getOutlineProvider()!=ViewOutlineProvider.BACKGROUND)v.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            if(!plates.containsKey(v)){
                Mono m=Host.theme(v);paint(v,m,4,3);
                plates.put(v,m.paper);
            }
        }catch(RuntimeException|LinkageError ignored){}
    }
    public static void profileTabs(ViewGroup v){
        if(!DotsyBridge.profileStyle())return;
        area=2;
        if(!usable(v))return;
        try{
            Mono m=ProfileTone.palette(v);ProfileTone.strip(v,m);
            Host.strip(v,m,0);
        }catch(RuntimeException|LinkageError ignored){}
    }
    // Only search inside the four action roots already identified by FeedRail.bindNative.
    // Prefer TikTok's Tux icon to a nearby badge, including nested and oversized touch targets.
    private static ImageView railTarget(View v,int depth,boolean exact){
        if(depth<0 || !usable(v) || v.getAlpha()<=0f)return null;
        if(v instanceof ImageView){
            ImageView iv=(ImageView)v;Drawable d=iv.getDrawable();
            if(d==null || iv.getWidth()<=0 || iv.getHeight()<=0)return null;
            boolean known=d instanceof Ink || d.getClass().getName().equals("com.bytedance.tux.drawable.TuxIconDrawable");
            float dp=iv.getResources().getDisplayMetrics().density;
            float w=iv.getWidth()/dp,h=iv.getHeight()/dp;
            if(known && w>=14 && h>=14 && w<=100 && h<=100)return iv;
            if(!exact && w>=18 && h>=18 && w<=70 && h<=70
                    && !(d instanceof ColorDrawable) && !(d instanceof BitmapDrawable))return iv;
        }
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<Math.min(16,group.getChildCount());i++){
                ImageView child=railTarget(group.getChildAt(i),depth-1,exact);
                if(child!=null)return child;
            }
        }
        return null;
    }
    private static boolean railSelected(View root,View iv,int kind){
        if(kind!=0 && kind!=2)return false;
        for(int i=0;i<=6 && iv!=null;i++){
            if(iv.isSelected() || iv.isActivated() || (iv instanceof Checkable && ((Checkable)iv).isChecked()))return true;
            if(iv==root)break;
            iv=iv.getParent() instanceof View?(View)iv.getParent():null;
        }
        return false;
    }
    public static boolean rail(View v,int kind){
        if(!DotsyBridge.feedStyle())return true;
        area=1;
        if(kind==0 && v!=null){
            try{FeedCopy.update(v);Reactions.watch(v);}catch(RuntimeException | LinkageError ignored){}
        }
        if(kind<0||kind>=RAIL.length || !usable(v))return false;
        try{
            if(!v.isShown())return true;
            long now=android.os.SystemClock.uptimeMillis();Long prev=sampled.get(v);
            WeakReference<ImageView> ref=railButtons.get(v);
            ImageView iv=ref==null?null:ref.get();
            if(prev!=null && now-prev<240 && iv!=null && iv.isShown() && iv.getDrawable() instanceof Ink){
                Ink ink=(Ink)iv.getDrawable();
                if(ink.name.equals(RAIL[kind]) && (ink.normal==Mono.ALERT)==railSelected(v,iv,kind)
                    && iv.getImageTintList()==null && iv.getColorFilter()==null)return true;
            }
            if(prev!=null && now-prev<70 && iv==null)return true;
            sampled.put(v,now);
            iv=railTarget(v,6,true);
            if(iv==null)iv=railTarget(v,6,false);
            Mono m=new Mono(v.getContext());paint(v,m,6,3);
            if(iv==null){railButtons.remove(v);return true;}
            if(ref==null || ref.get()!=iv)railButtons.put(v,new WeakReference<>(iv));
            Drawable d=iv.getDrawable();
            // The original controls own the tap, long press, count, accessibility and animation.
            if(d instanceof Animatable && ((Animatable)d).isRunning())return true;
            int accent=kind==0||kind==2?Mono.ALERT:Color.WHITE;
            int normal=railSelected(v,iv,kind)?Mono.ALERT:Color.WHITE;
            remember(iv);
            if(!(d instanceof Ink)){
                // Recycled cells receive a fresh native drawable for the next video.
                Object original=iv.getTag(PRIOR);
                if(original instanceof Prior){
                    Prior old=(Prior)original;
                    old.icon=d;old.tint=iv.getImageTintList();old.filter=iv.getColorFilter();old.scale=iv.getScaleType();
                }
            }
            if(iv.getImageTintList()!=null)iv.setImageTintList(null);
            if(iv.getColorFilter()!=null)iv.clearColorFilter();
            if(!(d instanceof Ink) || !((Ink)d).name.equals(RAIL[kind]) || ((Ink)d).normal!=normal){
                iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                iv.setImageDrawable(new Ink(RAIL[kind],normal,accent,m.dp(30)));
            }
            return true;
        }catch(RuntimeException|LinkageError ignored){return false;}
    }
}
