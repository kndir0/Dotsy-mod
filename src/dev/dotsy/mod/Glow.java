package dev.dotsy.mod;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/** Small transparent bitmap of just the first rows of diodes. No timer while idle. */
final class Glow extends Drawable {
    static final int PANEL=0,EDGE=1,DOCK=2;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final Drawable base;
    final int mode;
    final float dp;
    final Rect target=new Rect();
    private Bitmap map;
    private boolean lit,held;
    private int opacity=255;
    private float from,level,to;
    private long started;
    Glow(Mono m,int mode,boolean on){
        dp=m.ctx.getResources().getDisplayMetrics().density;
        base=m.box(false);this.mode=mode;lit=on;
        level=to=on?.8f:0;
        if(on && Dock.motion()){from=level=0;started=SystemClock.uptimeMillis();}
    }
    static Bitmap pattern(int width,int height,float dp,int mode){
        int w=Math.min(width,1080),h=Math.min(height,Math.max(1,Math.round(dp*(mode==DOCK?22:mode==EDGE?40:69))));
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);pen.setColor(Mono.ALERT);
        float pitch=dp*(mode==DOCK?5f:9.5f);
        int cols=Math.max(1,(int)((w-6*dp)/pitch));
        float dx=(w-(cols-1)*pitch)/2;
        for(int i=0;i<cols;i++){
            float x=dx+i*pitch;
            float envelope=mode==EDGE?Math.max(0,1-x/(w*.68f)):1;
            float depth=h*(.62f+.27f*(float)Math.sin(.41f*i)+.1f*(float)Math.sin(i*1.72f));
            for(float y=mode==DOCK?1.8f*dp:3.1f*dp;y<h;y+=pitch){
                if(y<5*dp && (x<5*dp || w-x<5*dp))continue;
                float mix=(float)Math.exp(-3.55f*y/Math.max(1,depth))*envelope;
                if(mix<.022f)continue;
                float radius=pitch*(.12f+.104f*mix);
                pen.setAlpha((int)(24*mix));c.drawCircle(x,y,radius*2.35f,pen);
                pen.setAlpha((int)(54*mix));c.drawCircle(x,y,radius*1.54f,pen);
                pen.setAlpha(Math.min(255,(int)(322*mix)));c.drawCircle(x,y,radius,pen);
            }
        }
        return b;
    }
    protected void onBoundsChange(Rect b){
        base.setBounds(b);map=null;
    }
    public boolean isStateful(){return true;}
    protected boolean onStateChange(int[] states){
        boolean pressed=false;
        for(int v:states)if(v==android.R.attr.state_pressed || v==android.R.attr.state_focused)pressed=true;
        if(pressed==held)return false;
        held=pressed;update();return true;
    }
    void light(boolean value){lit=value;update();}
    void flash(){if(!Dock.motion())return;level=.32f;update();}
    void update(){
        to=held?1:lit?.8f:0;
        from=level;started=Dock.motion() && Math.abs(from-to)>.001f?SystemClock.uptimeMillis():0;
        if(started==0)level=to;
        invalidateSelf();
    }
    public void draw(Canvas c){
        base.draw(c);Rect b=getBounds();if(b.isEmpty())return;
        if(started!=0){
            float t=Math.min(1,(SystemClock.uptimeMillis()-started)/(held?95f:195f));
            level=from+(to-from)*t*t*(3-2*t);
            if(t<1)invalidateSelf();else started=0;
        }
        if(level<=0)return;
        if(map==null)map=pattern(b.width(),b.height(),dp,mode);
        target.set(b.left,b.top,b.right,b.top+map.getHeight());
        ink.setAlpha(Math.round(level*opacity));c.drawBitmap(map,null,target,ink);
    }
    public void setAlpha(int a){opacity=a;base.setAlpha(a);invalidateSelf();}
    public void setColorFilter(ColorFilter f){base.setColorFilter(f);invalidateSelf();}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
