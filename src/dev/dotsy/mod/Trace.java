package dev.dotsy.mod;

/** One interval per process. Changes of Activity and background time do not count. */
final class Trace {
    static final int[] MINUTES={0,5,10,15,30,45};
    private int running;
    private long accrued,started;
    boolean shown;
    void start(long t){if(running++==0)started=t;}
    void stop(long t){if(running>0 && --running==0)accrued+=Math.max(0,t-started);}
    long time(long t){return accrued+(running>0?Math.max(0,t-started):0);}
    void reset(long t){accrued=0;started=t;shown=false;}
    boolean reached(long t,int minutes){
        if(minutes<=0 || shown || time(t)<minutes*60000L)return false;
        shown=true;return true;
    }
}
