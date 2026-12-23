package io.github.eatheun.broady.core;

/**
 * Navigation notification text. Pure rules with no Android so they can be tested; NotifListener uses them.
 */
public final class NotifText {
    private NotifText() { }

    /** True when the text is a distance, for example "300 m", "1.5 km", "12 mi". */
    public static boolean isDistance(String s) {
        return s.matches("^\\s*[\\d.,]+\\s?(m|km|mi|ft|yd)\\b.*");
    }

    /** True when two texts are the same, treating two missing texts as the same. */
    public static boolean same(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    /** True when a navigation instruction's three texts are unchanged, so a reposted notification needs no redraw. */
    public static boolean same(String p1, String s1, String f1, String p2, String s2, String f2) {
        return same(p1, p2) && same(s1, s2) && same(f1, f2);
    }
}
