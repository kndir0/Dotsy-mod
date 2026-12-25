package dev.dotsy.mod;

/** Implemented by the patched SettingsActivity. Calls its original router. */
public interface Navigator {
    String dotsyName(int group);
    void dotsyOpen(int group);
    void dotsySearch();
    void dotsyLink(int index);
    void dotsyTitle(android.widget.TextView label);
}
