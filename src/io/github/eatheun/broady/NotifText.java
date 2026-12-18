package io.github.eatheun.broady;

/**
 * Navigation notification text. Pure rules with no Android so they can be tested; {@link NotifListener} uses them.
 */
final class NotifText {
    private NotifText() { }

    /** True when the text is a distance, for example "300 m", "1.5 km", "12 mi". */
    static boolean isDistance(String s) {
        return s.matches("^\\s*[\\d.,]+\\s?(m|km|mi|ft|yd)\\b.*");
    }
}
