package cat.narezany.margyt;
// Only for javac. The real implementations live in smali_classes58, these declarations NEVER go into DEX.
final class PlayerTools {
    static native Object manager();
    static native long duration(Object player);
    static native long position(Object player);
}
final class Ghost { static native boolean on(String key); }
final class Feed { public static native boolean isEnabled(); }
final class Download { public static native boolean isEnabled(); }
final class Fonts { public static native String name(); static native void choose(String font); static native void keep(android.widget.TextView t); }
interface SettingsActivity$Setting { void set(boolean value); }
final class Margy { public static native android.content.Context context(); }
final class SettingsCell { static native boolean drawn(); }
final class Md3 { static native int behind(android.view.View v); static native boolean isOn(String name); }
final class NavBar {
    static native boolean isEnabled();
    static native android.view.ViewGroup bar(android.view.View root);
    static native int dotsyKind(android.view.ViewGroup item,int index,int count);
}

final class MusicTab {
    static java.lang.ref.WeakReference<android.app.Activity> owner;
    static java.lang.ref.WeakReference<android.view.ViewGroup> barRef,tabRef;
    static java.lang.ref.WeakReference<android.view.View> underRef;
    static long openedAt;
    static native boolean on();
    static native void close();
    static native void click(android.view.View v);
    static native void dress(android.view.ViewGroup v);
    static native boolean inside(android.view.View v,android.view.MotionEvent e);
    static native boolean covered(android.view.View v,android.view.MotionEvent e);
    static native boolean showing(); static native boolean chosen(android.view.View v); }

final class NativeRead { static native Object item(Object component); static native Object get(Object instance,String getter); }
