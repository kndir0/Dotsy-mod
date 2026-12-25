package dev.dotsy.mod;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.util.*;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;

/** Local jog wheel. Drag only changes the selection. Resolve the video once on confirmation. */
final class Vinyl {
    final PanelPage panel;
    final Mono m;
    final ArrayList<Recent.Clip> clips;
    final TextView label,author,caption,clock,open,older,newer;
    final Record disc;
    int index;
    static void open(Activity a){
        Recent.loaded(a,()->{if(!a.isFinishing() && !a.isDestroyed())new Vinyl(a).panel.show();});
    }
    Vinyl(Activity a){
        panel=new PanelPage(a,"Time Machine",false);m=panel.m;
        clips=new ArrayList<>(Recent.items);
        LinearLayout row=panel.row();label=m.text("",20);Mono.display(label);
        row.addView(label,panel.weight());clock=m.label("",14,m.low);row.addView(clock);panel.add(row,1);
        disc=new Record(this);panel.record=disc;panel.add(disc,2);
        author=m.label("",19,m.ink);author.setSingleLine();author.setEllipsize(TextUtils.TruncateAt.END);
        author.setGravity(Gravity.CENTER);panel.add(author,2);
        caption=panel.tip("");caption.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        caption.setLines(2);caption.setEllipsize(TextUtils.TruncateAt.END);panel.add(caption,5);
        LinearLayout buttons=panel.row();
        newer=panel.key("‹",false,v->choose(index-1));newer.setTextSize(25);newer.setContentDescription("Новее");
        older=panel.key("›",false,v->choose(index+1));older.setTextSize(25);older.setContentDescription("Старее");
        open=panel.key("Открыть видео",true,v->play());buttons.addView(newer,m.dp(53),-2);
        LinearLayout.LayoutParams weight=panel.weight();weight.setMargins(m.dp(8),0,m.dp(8),0);buttons.addView(open,weight);
        buttons.addView(older,m.dp(53),-2);panel.add(buttons,12);
        TextView tip=panel.tip("Крути по часовой к старым видео, обратно — к новым. Нажми на центр диска для просмотра.");
        tip.setGravity(Gravity.CENTER);panel.add(tip,12);
        LinearLayout controls=panel.row();controls.setBackground(m.box(false));controls.setPadding(m.dp(13),m.dp(8),m.dp(10),m.dp(8));
        controls.setMinimumHeight(m.dp(60));controls.setFocusable(true);
        TextView status=m.text("",15);controls.addView(status,panel.weight());
        Matrix toggle=new Matrix(m,Matrix.SWITCH);toggle.on=Recent.enabled();controls.addView(toggle,m.dp(54),m.dp(30));
        Runnable update=()->{
            status.setText(toggle.on?"История включена":"История выключена");
            controls.setContentDescription(status.getText());show(index);
        };
        controls.setOnClickListener(v->{Recent.history(!toggle.on);toggle.switchTo(!toggle.on);update.run();});
        panel.add(controls,18);
        panel.add(panel.tip("Последние 30 роликов хранятся на устройстве для всех аккаунтов этой установки. Выключение остановит запись. Можно отдельно очистить список."),8);
        panel.add(panel.key("Очистить историю",false,v->{
            if(clips.isEmpty()){panel.toast("Список уже пуст");return;}
            new AlertDialog.Builder(a).setTitle("Очистить историю Dotsy?")
                .setMessage("Список роликов и сохранённые позиции будут удалены с этого устройства.")
                .setNegativeButton("Отмена",null).setPositiveButton("Очистить",(d,k)->{
                    Recent.clear();clips.clear();disc.reset();show(0);panel.scroller.scrollTo(0,0);
                }).show();
        }),10);
        update.run();
    }
    static String time(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);}
    void enable(TextView b,boolean on){b.setEnabled(on);b.setAlpha(on?1:.36f);}
    void show(int n){
        index=n;
        label.setText(String.format(Locale.ROOT,"%02d / %02d",clips.isEmpty()?0:n+1,clips.size()));
        enable(newer,n>0);enable(older,n+1<clips.size());enable(open,!clips.isEmpty());
        if(clips.isEmpty()){
            author.setText(Recent.enabled()?"Здесь пока тихо":"Запись на паузе");
            caption.setText(Recent.enabled()?"Посмотри несколько роликов в ленте и вернись.":"Включи историю ниже, чтобы запоминать ролики.");
            clock.setText("— : —");disc.setContentDescription("История пуста");
        }else{
            Recent.Clip x=clips.get(n);
            author.setTypeface(TypePair.feed(m.ctx,x.label()));author.setText(x.label());
            caption.setText(x.desc.isEmpty()?"Без описания":x.desc);
            clock.setText(x.duration>0?time(x.pos)+" / "+time(x.duration):"— : —");
            disc.setContentDescription("Открыть "+x.label()+", "+(n+1)+" из "+clips.size());
            open.setText(x.resumable()?"К видео · "+time(x.pos):"Открыть видео");
        }
        disc.invalidate();
    }
    void choose(int i){
        panel.finishIntro();
        if(i<0 || i>=clips.size())return;
        show(i);disc.snap(i);disc.announceForAccessibility(disc.getContentDescription());
    }
    void play(){
        panel.finishIntro();
        if(clips.isEmpty())return;
        Recent.Clip x=clips.get(index);
        Activity a=panel.a;
        if(Recent.jump(a,x)){panel.dialog.dismiss();return;}
        new AlertDialog.Builder(a).setTitle("Не удалось открыть ролик")
            .setMessage("Эта сборка не распознала ссылку. Скопировать её?")
            .setPositiveButton("Копировать",(d,k)->{
                ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("Видео",Recent.link(x)));panel.toast("Ссылка скопирована");
            }).setNegativeButton("Назад",null).show();
    }
    static float delta(float now,float before){
        float turn=now-before;return turn>180?turn-360:turn< -180?turn+360:turn;
    }
    static float scrub(float old,float deg,int size){return Math.max(0,Math.min(Math.max(0,size-1),old+deg/18f));}
    static final class Record extends View{
        final Vinyl host;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final float[] glyph=Symbols.points("play");
        final RectF rect=new RectF();final Path mask=new Path();
        final SweepGradient sheen=new SweepGradient(0,0,
           new int[]{0xff111113,0xff343436,0xff19191b,0xff0a0a0b,0xff2b2b2d,0xff111113},
           new float[]{0,.17f,.27f,.53f,.7f,1});
        float intro=1;
        float at,lastAngle,downX,downY;
        boolean moved,center,tracking;
        ValueAnimator settling;
        final int slop;
        Record(Vinyl v){
            super(v.panel.a);host=v;slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
            setFocusable(true);setClickable(true);setOnClickListener(b->host.play());
            mask.addCircle(0,0,50,Path.Direction.CW);
        }
        protected void onMeasure(int width,int height){
            int w=MeasureSpec.getSize(width);
            int cap=Math.min(host.m.dp(392),Math.max(host.m.dp(218),(int)(getResources().getDisplayMetrics().heightPixels*.44f)));
            setMeasuredDimension(w,Math.min(cap,w));
        }
        void cancel(){if(settling!=null){settling.cancel();settling=null;}}
        void reset(){cancel();at=0;invalidate();}
        void snap(float target){
            cancel();
            if(!Dock.motion() || Math.abs(target-at)<.01f){at=target;invalidate();return;}
            settling=ValueAnimator.ofFloat(at,target);settling.setDuration(145);
            settling.setInterpolator(new DecelerateInterpolator());
            settling.addUpdateListener(v->{at=(Float)v.getAnimatedValue();invalidate();});settling.start();
        }
        protected void onDetachedFromWindow(){cancel();super.onDetachedFromWindow();}
        public boolean onTouchEvent(MotionEvent e){
            if(host.clips.isEmpty())return false;
            float x=e.getX()-getWidth()/2f,y=e.getY()-getHeight()/2f,r=(float)Math.hypot(x,y);
            float angle=(float)Math.toDegrees(Math.atan2(y,x)),size=Math.min(getWidth(),getHeight())*.5f;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(r>size)return false;
                    host.panel.finishIntro();
                    cancel();moved=false;center=r<size*.34f;tracking=!center;downX=x;downY=y;lastAngle=angle;
                    getParent().requestDisallowInterceptTouchEvent(true);return true;
                case MotionEvent.ACTION_MOVE:
                    if(Math.hypot(x-downX,y-downY)>slop)moved=true;
                    if(r<size*.2f){tracking=false;return true;}
                    if(tracking && moved){
                        at=scrub(at,delta(angle,lastAngle),host.clips.size());int i=Math.round(at);
                        if(i!=host.index){
                            host.show(i);
                            if(Dock.motion())performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        }
                        invalidate();
                    }
                    tracking=true;lastAngle=angle;return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    getParent().requestDisallowInterceptTouchEvent(false);snap(host.index);
                    if(e.getActionMasked()==MotionEvent.ACTION_UP && center && !moved)performClick();
                    return true;
            }
            return true;
        }
        void ring(Canvas c,float r,float width,int color){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(color);c.drawCircle(0,0,r,p);p.setStyle(Paint.Style.FILL);
        }
        protected void onDraw(Canvas c){
            int save=c.save();float u=Math.min(getWidth(),getHeight())/322f;
            c.translate(getWidth()*.5f,getHeight()*.5f);c.scale(u,u);
            int n=host.clips.size();Recent.Clip x=n==0?null:host.clips.get(host.index);
            int accent=Mono.ALERT;
            for(int i=0;i<60;i++){
                p.setColor(i==0?accent:host.m.line);c.drawCircle(0,-153,i==0?3.5f:i%5==0?2:1,p);c.rotate(6);
            }
            p.setColor(0xff050506);c.drawCircle(0,0,144,p);
            p.setShader(sheen);c.drawCircle(0,0,141,p);p.setShader(null);
            ring(c,143,1,0xff535357);ring(c,139,1,0xff050505);
            for(int i=0;i<32;i++)ring(c,63+i*2.35f,i%7==0?1.9f:.85f,i%7==0?0xd9000000:0x85000000);
            // Decorative rotation never changes the selected clip or playback position.
            float rest=1-intro;
            int rotating=c.save();c.rotate(at*18-58*rest*rest);
            for(int i=0;i<20;i++){
                p.setColor(i==0?accent:0xbfeaeaea);c.drawCircle(0,-132,i==0?3:1.55f,p);c.rotate(18);
            }
            p.setColor(0x66ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);
            rect.set(-114,-114,114,114);c.drawArc(rect,-146,47,false,p);c.drawArc(rect,46,22,false,p);
            p.setStyle(Paint.Style.FILL);c.restoreToCount(rotating);
            p.setColor(0xff151517);c.drawCircle(0,0,59,p);ring(c,56,1.8f,0xff444447);
            if(x!=null && x.duration>0){
                p.setColor(accent);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.6f);rect.set(-56,-56,56,56);
                c.drawArc(rect,-90,360f*x.pos/x.duration,false,p);p.setStyle(Paint.Style.FILL);
            }
            if(x!=null && x.frame!=null){
                Bitmap frame=x.frame;int cut=c.save();c.clipPath(mask);float s=100f/Math.min(frame.getWidth(),frame.getHeight());
                float w=frame.getWidth()*s/2,h=frame.getHeight()*s/2;rect.set(-w,-h,w,h);p.setColor(Color.WHITE);
                c.drawBitmap(frame,null,rect,p);c.restoreToCount(cut);
            }else{
                int seed=x==null?0:x.id.hashCode();
                p.setColor(accent);c.drawCircle(0,0,50,p);p.setColor(0x99000000);
                for(int i=-7;i<=7;i++)for(int j=-7;j<=7;j++){
                    if(i*i+j*j<=56 && ((seed>>((i*i+j*3)&31))&1)==1)c.drawCircle(i*6,j*6,1.65f,p);
                }
            }
            p.setColor(0xcf080809);c.drawCircle(0,0,18,p);
            p.setColor(Color.WHITE);
            for(int i=0;i<glyph.length;i+=2)c.drawCircle(glyph[i]-11,glyph[i+1]-12,1.1f,p);
            // Swing the arm after the platter starts moving, then lock it to the groove.
            float arm=Math.min(1,rest/.72f);
            c.rotate(-21*arm*arm*(3-2*arm),130,-118);
            p.setStrokeCap(Paint.Cap.ROUND);p.setColor(0xff646467);p.setStrokeWidth(9);
            c.drawLine(130,-118,109,-40,p);c.drawLine(109,-40,87,-23,p);
            p.setColor(0xffeeeeee);p.setStrokeWidth(3.2f);c.drawLine(129,-118,108,-41,p);c.drawLine(108,-41,86,-24,p);
            p.setColor(0xff242426);c.drawCircle(130,-118,12,p);c.save();c.translate(130,-118);ring(c,11,1,0xff777779);c.restore();
            p.setColor(0xffc7c7c8);c.drawCircle(130,-118,4,p);
            p.setColor(accent);p.setStrokeWidth(8);c.drawLine(88,-24,83,-20,p);c.restoreToCount(save);
        }
    }
}
