package dev.dotsy.mod;

import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

/** Metadata of the bound video only. Never change strings, hyperlinks, colors or touch handlers. */
public final class FeedCopy implements Runnable {
    private static final int CARD=0x7e0c0758, LOCK=0x7e0c0f01;
    private static final WeakHashMap<View,Boolean> cards=new WeakHashMap<>();
    private final String nick,handle,desc;
    private final WeakReference<View> owner;
    private final int[] origin=new int[2], position=new int[2];
    private final Slot author=new Slot(), caption=new Slot();
    private long next;
    private int budget,misses;
    private FeedCopy(View anchor,String nick,String handle,String desc){
        owner=new WeakReference<>(anchor);
        this.nick=clean(nick);this.handle=clean(handle);this.desc=clean(desc);
    }
    private static String clean(CharSequence s){
        if(s==null)return "";
        String str=s.toString().trim().replace('\u00a0',' ').replace("\u200b","").replace("\u200e","").replace("\u200f","");
        return str.startsWith("@")?str.substring(1).trim():str;
    }
    static boolean matches(String text,String expected,boolean name){
        if(expected.isEmpty() || text.isEmpty())return false;
        if(text.equals(expected))return true;
        if(text.startsWith(expected)){
            char after=text.charAt(expected.length());
            return Character.isWhitespace(after) || after=='·' || after=='…' || after=='\ufffc';
        }
        int end=text.indexOf('…');
        if(end<0)end=text.indexOf("...");
        if(end>=0)text=text.substring(0,end).trim();
        return text.length()>=(name?3:8) && expected.startsWith(text);
    }
    private static final class Slot implements View.OnAttachStateChangeListener {
        WeakReference<TextView> ref=new WeakReference<>(null);
        Typeface original,applied;
        String stable;
        Slot(){}
        void bind(TextView t){
            if(ref.get()!=t){
                clear();
                if(t.getTag(LOCK)!=null)return;
                ref=new WeakReference<>(t);original=t.getTypeface();
                t.setTag(LOCK,this);t.addOnAttachStateChangeListener(this);
            }
            CharSequence value=t.getText();
            stable=value instanceof String?(String)value:null;
            applied=TypePair.feed(t.getContext(),value);
            if(t.getTypeface()!=applied)t.setTypeface(applied);
        }
        void clear(){
            TextView t=ref.get();ref.clear();stable=null;
            if(t==null)return;
            t.removeOnAttachStateChangeListener(this);
            if(t.getTag(LOCK)==this){
                t.setTag(LOCK,null);
                if(t.getTypeface()==applied && applied!=original)t.setTypeface(original);
            }
        }
        public void onViewAttachedToWindow(View v){}
        public void onViewDetachedFromWindow(View v){clear();}
    }
    private void reset(){author.clear();caption.clear();next=0;misses=0;}
    static void restoreAll(){
        for(View v:cards.keySet().toArray(new View[0])){
            if(v!=null && v.getTag(CARD) instanceof FeedCopy)((FeedCopy)v.getTag(CARD)).reset();
        }
    }
    public static void bind(View anchor,String nick,String handle,String desc){
        if(anchor==null)return;
        FeedCopy c=new FeedCopy(anchor,nick,handle,desc);
        Object old=anchor.getTag(CARD);
        if(old instanceof FeedCopy){
            FeedCopy prev=(FeedCopy)old;
            if(prev.nick.equals(c.nick) && prev.handle.equals(c.handle) && prev.desc.equals(c.desc)){
                prev.next=0;prev.misses=0;return;
            }
            prev.reset();
        }
        anchor.setTag(CARD,c);cards.put(anchor,true);
        // The rail's native list can be up to 500 ms behind a freshly bound video.
        anchor.postOnAnimation(c);
    }
    public void run(){
        View anchor=owner.get();
        try{
            if(anchor!=null && anchor.getTag(CARD)==this && cat.narezany.margyt.DotsyBridge.feedStyle())update(anchor);
        }catch(RuntimeException | LinkageError unavailable){}
    }
    // Stop at the page, before reaching another video, the tab bar or the activity.
    static View page(View anchor){
        View root=anchor.getRootView(),node=anchor,best=null;
        int w=root.getWidth(),h=root.getHeight();
        for(int i=0;i<24 && node.getParent() instanceof ViewGroup;i++){
            ViewGroup group=(ViewGroup)node.getParent();
            if(group==root || group.getId()==android.R.id.content)break;
            String name=group.getClass().getName();
            if(name.endsWith("ViewPager") || name.endsWith("ViewPager2") || name.endsWith("RecyclerView"))break;
            node=group;
            if(node.getWidth()>=w*.75f && node.getHeight()>=h*.48f)best=node;
        }
        return best;
    }
    private boolean rightText(TextView t,boolean name){
        String text=clean(t.getText());
        return name?matches(text,nick,true) || matches(text,handle,true):matches(text,desc,false);
    }
    private void valid(Slot slot,boolean name){
        TextView t=slot.ref.get();
        if(t==null)return;
        if(t.getTag(LOCK)!=slot || !t.isAttachedToWindow()){slot.clear();return;}
        if(slot.stable!=null && t.getText()==slot.stable && t.getTypeface()==slot.applied)return;
        if(!rightText(t,name)){slot.clear();return;}
        slot.bind(t);
    }
    private boolean complete(){
        return (author.ref.get()!=null || nick.isEmpty() && handle.isEmpty())
            && (caption.ref.get()!=null || desc.isEmpty());
    }
    private boolean inFooter(TextView t,View page){
        t.getLocationOnScreen(position);
        int x=position[0]-origin[0],y=position[1]-origin[1];
        // Ignore the right-hand counters and top tabs even for identical short strings.
        return x<page.getWidth()*.55f && y+t.getHeight()>page.getHeight()*.32f && y<page.getHeight();
    }
    private void visit(View page,View v,int depth){
        if(--budget<0 || depth>26 || v.getVisibility()!=View.VISIBLE || v instanceof EditText
                || v instanceof android.webkit.WebView || v.getId()==0x7f0a1965 || v.getId()==0x7f0a2ee4)return;
        if(v instanceof TextView){
            TextView t=(TextView)v;
            if(t.getTag(LOCK)!=null || t.getWidth()==0 || t.getHeight()==0)return;
            if(author.ref.get()==null && rightText(t,true) && inFooter(t,page))author.bind(t);
            else if(caption.ref.get()==null && rightText(t,false) && inFooter(t,page))caption.bind(t);
        }else if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount() && budget>0 && !complete();i++)visit(page,g.getChildAt(i),depth+1);
        }
    }
    static void update(View anchor){
        Object tag=anchor.getTag(CARD);
        if(!(tag instanceof FeedCopy))return;
        FeedCopy c=(FeedCopy)tag;
        long now=SystemClock.uptimeMillis();
        if(now<c.next || !anchor.isAttachedToWindow())return;
        c.next=now+250;
        boolean had=c.complete();
        c.valid(c.author,true);c.valid(c.caption,false);
        if(c.complete())return;
        if(had)c.misses=0;
        View page=page(anchor);
        if(page==null || !page.isShown())return;
        page.getLocationOnScreen(c.origin);
        c.budget=700;c.visit(page,page,0);
        if(!c.complete())c.next=now+(++c.misses<5?85:1500);
        else c.misses=0;
    }
}
