package io.github.eatheun.broady.units;

import java.util.regex.Pattern;

/**
 * The text of the unit report: the fields the collector is allowed to send, in the order they are collected, one per
 * line and nothing else. The maker, model and build names are free text from the firmware vendor, so an IPv4, MAC or
 * e-mail address inside any value is replaced with {@code [removed]} and the rest of the value is kept. Pure code with
 * no Android, so it is tested without a device; {@link UnitInfo} collects the values.
 */
public final class UnitReport {
    /** Android's default build number, {@code eng.<build user>.<date>.<time>}; the group is the date and time. */
    private static final Pattern ENG_BUILD = Pattern.compile(
            "(?<![A-Za-z0-9])eng\\.\\S*?((?:\\.\\d{8}(?:\\.\\d{6})?)?)(?=\\s|$)");

    /** One part of an IPv4 address: 0 to 255. */
    private static final String OCTET = "(?:25[0-5]|2[0-4]\\d|[01]?\\d?\\d)";
    /** An e-mail address, an IPv4 address or a MAC address. */
    private static final Pattern ADDRESS = Pattern.compile(
            "[\\w.%+-]+@[\\w-]+(?:\\.[\\w-]+)+"
                    + "|(?<!\\d)(?:" + OCTET + "(?:\\." + OCTET + "){3}"
                    + "|(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2})(?!\\d)");

    /** One line of the report: its label and the value collected for it. */
    public static final class Field {
        public final String label;
        public final String value;

        public Field(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    private UnitReport() { }

    /**
     * The report: every field that has a value, as {@code label: value} on its own line. A field with no label or no
     * value is left out, and an address inside a value is masked.
     */
    public static String text(Iterable<Field> fields) {
        StringBuilder b = new StringBuilder();
        for (Field f : fields) {
            if (f == null || f.label == null || f.value == null) continue;
            String label = f.label.trim(), value = f.value.trim();
            if (label.isEmpty() || value.isEmpty()) continue;
            if (b.length() > 0) b.append('\n');
            b.append(label).append(": ").append(ADDRESS.matcher(value).replaceAll("[removed]"));
        }
        return b.toString();
    }

    /** The build display without the name of the user who built it. */
    public static String display(String display) {
        return ENG_BUILD.matcher(display).replaceAll("eng$1");
    }
}