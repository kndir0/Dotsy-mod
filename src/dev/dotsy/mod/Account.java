package dev.dotsy.mod;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** Host the existing Margy SettingsRow under an identifiable account row. No overlay. */
public final class Account {
    private static final int PLACED=0x7e0c0756;
    static final class Badge extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private static final String[] D={"1111100","1100110","1100011","1100011","1100011","1100110","1111100"};
        public void draw(Canvas c){
            Rect r=getBounds();float step=Math.min(r.width(),r.height())/9f;
            p.setColor(Color.BLACK);c.drawRect(r,p);
            for(int j=0;j<7;j++)for(int i=0;i<7;i++)if(D[j].charAt(i)=='1'){
                p.setColor((j==0 && i==0) || (j==3 && i==6)?Mono.ALERT:Color.WHITE);
                c.drawCircle(r.exactCenterX()+(i-3)*step,r.exactCenterY()+(j-3)*step,step*.39f,p);
            }
        }
        public void setAlpha(int a){}
        public void setColorFilter(ColorFilter f){}
        public int getOpacity(){return PixelFormat.OPAQUE;}
    }
    /** The stock shell and its click handler stay intact. Never reserve a slot above the title. */
    public static void footer(View shell){
        final int left=shell.getPaddingLeft(),right=shell.getPaddingRight();
        shell.setPadding(left,0,right,0);
        shell.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(left,0,right,insets.getSystemWindowInsetBottom());
            return insets;
        });
        shell.requestApplyInsets();
    }
    private static int match(TextView text){
        CharSequence value=text.getText();
        if(value==null || value.length()>55)return 0;
        String s=value.toString().replace('\u00a0',' ').replace('\u202f',' ').replace("\u200b","")
                .replace("\u200e","").replace("\u200f","").trim().toLowerCase(Locale.ROOT);
        switch(s){
            case "мой аккаунт":case "мой аккаунт tiktok":case "управление аккаунтом":
            case "мой профиль":case "мій акаунт":case "керування акаунтом":
            case "my account":case "manage my account":case "manage account":case "account information":return 1;
            case "аккаунт":case "account":case "акаунт":return 2;
            case "безопасность и разрешения":case "security & permissions":case "security and permissions":
            case "конфиденциальность":case "privacy":case "уведомления":case "notifications":
            case "предпочитаемый контент":case "content preferences":case "воспроизведение":case "playback":return 3;
            default:return 0;
        }
    }
    private static void find(View v,int depth,int[] budget,TextView[] hits){
        if(depth<0 || --budget[0]<0 || v.getVisibility()!=View.VISIBLE || hits[0]!=null)return;
        if(v instanceof TextView && !(v instanceof EditText)){
            TextView t=(TextView)v;int score=match(t);
            if(score>0 && hits[score-1]==null)hits[score-1]=t;
        }else if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount() && budget[0]>0 && hits[0]==null;i++)
                find(g.getChildAt(i),depth-1,budget,hits);
        }
    }
    private static boolean recycler(View v){
        for(Class<?> c=v.getClass();c!=null;c=c.getSuperclass()){
            if(c.getName().endsWith(".RecyclerView") || c.getName().endsWith(".AdapterView"))return true;
        }
        return false;
    }
    private static boolean belongs(View row,View root){
        for(int i=0;i<38 && row!=null;i++){
            if(row==root)return true;
            row=row.getParent() instanceof View?(View)row.getParent():null;
        }
        return false;
    }
    private static final int ANCHOR=0x7e0c0757;
    private static void align(LinearLayout cell,TextView label,View anchor,float dp){
        if(cell.getChildCount()!=3 || !(cell.getChildAt(1) instanceof TextView))return;
        TextView text=(TextView)cell.getChildAt(1);
        text.setTextColor(label.getTextColors());text.setTypeface(label.getTypeface());
        text.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,label.getTextSize());
        // Match the native label's left edge including nested padding, within sensible bounds.
        int offset=label.getCompoundPaddingLeft();
        View part=label;
        while(part!=anchor && part.getParent() instanceof View){
            offset+=part.getLeft();part=(View)part.getParent();
        }
        int gutter=Math.round(16*dp),gap=Math.round(12*dp),size=Math.round(20*dp);
        if(offset<40*dp || offset>96*dp)offset=gutter+gap+size;
        cell.setPadding(offset-gap-size,0,gutter,0);
        View icon=cell.getChildAt(0);
        icon.setLayoutParams(new LinearLayout.LayoutParams(size,size));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1f);
        params.leftMargin=gap;text.setLayoutParams(params);
        if(cell.getChildAt(2) instanceof TextView){
            TextView arrow=(TextView)cell.getChildAt(2);
            arrow.setTextColor(label.getCurrentTextColor());arrow.setAlpha(.5f);
        }
    }
    private static boolean insert(ViewGroup root,LinearLayout wrapper,TextView label,float dp){
        View anchor=label;
        int score=match(label);
        for(int n=0;n<12 && anchor!=root && anchor.getParent() instanceof ViewGroup;n++){
            ViewGroup parent=(ViewGroup)anchor.getParent();
            if(recycler(parent))break; // Never mutate an adapter's child set.
            if(parent instanceof LinearLayout && ((LinearLayout)parent).getOrientation()==LinearLayout.VERTICAL
                   && anchor.getWidth()>=root.getWidth()*.58f && anchor.getHeight()>=36*dp && anchor.getHeight()<=104*dp){
                // "Account" can also be the non-interactive group heading.
                if(score==2 && !anchor.isClickable() && !label.isClickable()) {anchor=parent;continue;}
                int pos=parent.indexOfChild(anchor);
                if(pos<0 || parent.isInLayout())return false;
                View row=wrapper.getChildAt(0);
                if(!(row instanceof LinearLayout))return false;
                ViewGroup.LayoutParams original=row.getLayoutParams();
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Math.max(Math.round(48*dp),Math.min(anchor.getHeight(),Math.round(68*dp))));
                if(anchor.getLayoutParams() instanceof LinearLayout.LayoutParams){
                    LinearLayout.LayoutParams peer=(LinearLayout.LayoutParams)anchor.getLayoutParams();
                    lp.leftMargin=peer.leftMargin;lp.rightMargin=peer.rightMargin;
                }
                align((LinearLayout)row,label,anchor,dp);
                wrapper.removeView(row);
                try{parent.addView(row,pos+1,lp);}
                catch(RuntimeException refused){
                    if(row.getParent()==null)wrapper.addView(row,original);
                    return false;
                }
                row.setVisibility(View.VISIBLE);
                wrapper.setTag(PLACED,row);wrapper.setTag(ANCHOR,label);wrapper.setVisibility(View.GONE);
                return true;
            }
            anchor=parent;
        }
        return false;
    }
    public static boolean place(ViewGroup root,View shell,boolean nativeDrawn){
        if(root==null || !(shell instanceof LinearLayout))return false;
        LinearLayout wrapper=(LinearLayout)shell;
        View row=(View)wrapper.getTag(PLACED);
        TextView previous=(TextView)wrapper.getTag(ANCHOR);
        if(row!=null && !nativeDrawn && previous!=null && match(previous)>0
                && belongs(row,root) && belongs(previous,root) && row.getParent() instanceof View
                && belongs(previous,(View)row.getParent()))return true;
        if(row!=null){
            if(row.getParent() instanceof LinearLayout)((LinearLayout)row.getParent()).removeView(row);
            if(row.getParent()==null)wrapper.addView(row,new LinearLayout.LayoutParams(-1,Math.round(54*root.getResources().getDisplayMetrics().density)));
            wrapper.setTag(PLACED,null);wrapper.setTag(ANCHOR,null);wrapper.setVisibility(View.VISIBLE);
        }
        if(nativeDrawn){
            if(wrapper.getVisibility()!=View.GONE)wrapper.setVisibility(View.GONE);
            return true;
        }
        if(wrapper.getChildCount()!=1 || root.getWidth()==0)return false;
        TextView[] hits=new TextView[3];find(root,40,new int[]{1900},hits);
        float dp=root.getResources().getDisplayMetrics().density;
        for(TextView label:hits)if(label!=null && insert(root,wrapper,label,dp))return true;
        return false;
    }
}
