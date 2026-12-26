package io.github.eatheun.broady.core;

import java.util.function.Predicate;

/**
 * Navigation notification text. Pure rules with no Android so they can be tested; NotifListener uses them.
 */
public final class NotifText {
    public static final String OSMAND = "net.osmand";

    /** What is between the parts of a trip text. */
    private static final String PARTS = "\\s*[·•\n]\\s*|\\s+[-|]\\s+";

    private NotifText() { }

    /**
     * True when the text starts with a distance, for example "300 m", "1,5 км", "300米". The units are the short and
     * narrow ones of Unicode CLDR 28 (Android 7) and 48, without the foot mark, which is also a minute. The Thai point is
     * needed: "5 ม.ค." is a day in January. No letter may follow a unit, so "5 мин" is no distance, but a Chinese or
     * Japanese one may: they write no spaces. The classes are spelled out because \d, \s and \b know every script on
     * Android and only ASCII on the desktop, where the tests run.
     */
    public static boolean isDistance(String s) {
        return s.matches("[\\s\\p{Z}\\p{Cf}\\p{Nd}.,\u066b\u066c]*\\p{Nd}[\\s\\p{Z}\\p{Cf}]{0,2}("
                + "k?m|mi|ft|yd|pi|pés?|milhas?|dặm"
                + "|к?м|ми(л[ьия])?|фу?т(а|ов)?|ярд(а|ов)?"
                + "|米|公里|英[里尺]|码(?!头)|マイル|ヤード"
                + "|ك?م|(متر|ميل|قدم)[اً]*|أ(متار|ميال|قدام)|يارد(ة|ات)"
                + "|(कि[.॰]?)?मी|मील|फ़ीट|यार्ड|गज"
                + "|ก?ม\\.|ไมล์|ฟุต|หลา"
                + "|(கி\\.)?மீ|மை|அடி|கெஜ"
                + ")(?!(?![\u2e80-\u9fff])[\\p{L}\\p{M}\\p{Nd}]).*");
    }

    /**
     * True when a navigation app's notice may be a turn. A notice of work going on, such as a map download or "Maps is
     * running", is not: it says so by its category or its progress bar. One that gives a distance, or that the app calls
     * navigation, always is, so a turn is never lost to how an app labels it. From OsmAnd only those two are: its turns
     * have both, and its trip recording has no label to tell it by.
     */
    public static boolean isTurn(String pkg, String category, boolean progressBar, String title, String text) {
        if ("navigation".equals(category)) return true;
        if (title != null && isDistance(title) || text != null && isDistance(text)) return true;
        return !OSMAND.equals(pkg) && !progressBar && !"progress".equals(category) && !"service".equals(category);
    }

    /** True when there is something to read: a player with no title may send none, an empty one or only spaces. */
    public static boolean shown(CharSequence s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isWhitespace(s.charAt(i)) && !Character.isSpaceChar(s.charAt(i))) return true;
        }
        return false;
    }

    /** True when two texts are the same, treating two missing texts as the same. */
    public static boolean same(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    /** True when the text has a time of day in it, for example "ETA 09:12", "10:42 AM", "Tiba 09.12". */
    private static boolean isClock(String s) {
        return s.matches(".*\\p{Nd}[:.]\\p{Nd}{2}.*") && !isDistance(s);
    }

    /**
     * As much of a navigation app's trip text, such as "12 min · 8.4 km · ETA 09:12", as {@code fits}: all of it, or
     * what is left when its parts are taken out one at a time, from the last, until it does. The arrival time stays. The
     * parts are split at a dot, or at a hyphen or a bar with a space on both sides, so "10:42-10:50" stays one part.
     */
    public static String trip(String text, Predicate<String> fits) {
        return trip(text, " · ", fits);
    }

    /** The same with each part on a line of its own, and no dots. */
    public static String tripLines(String text, Predicate<String> fits) {
        return trip(text.trim().replaceAll(PARTS, "\n"), "\n", fits);
    }

    private static String trip(String text, String between, Predicate<String> fits) {
        while (!fits.test(text)) {
            String[] parts = text.split(PARTS);
            if (parts.length < 2) break;
            int out = parts.length - 1;
            if (isClock(parts[out])) out--;
            StringBuilder rest = new StringBuilder();
            for (int i = 0; i < parts.length; i++) {
                if (i == out) continue;
                if (rest.length() > 0) rest.append(between);
                rest.append(parts[i]);
            }
            text = rest.toString();
        }
        return text;
    }
}
