package io.github.eatheun.broady.units;

import java.util.regex.Pattern;

/**
 * The text of the unit report: the fields the collector is allowed to send, in the order they are collected, one per
 * line and nothing else. A value that holds an address is left out, so a field that turns out to carry one cannot
 * reach the clipboard. Pure code with no Android, so it is tested without a device; {@link UnitInfo} collects the
 * values.
 */
public final class UnitReport {
    /** An IPv4 address, a MAC address or an e-mail address. */
    private static final Pattern ADDRESS = Pattern.compile(
            "\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b"
                    + "|\\b(?:[0-9A-Fa-f]{2}[:\\-]){5}[0-9A-Fa-f]{2}\\b"
                    + "|\\b[\\w.+-]+@[\\w-]+\\.[\\w.]+\\b");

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
     * value is left out, and so is one whose value holds an address.
     */
    public static String text(Iterable<Field> fields) {
        StringBuilder b = new StringBuilder();
        for (Field f : fields) {
            if (f == null || f.label == null || f.value == null) continue;
            String label = f.label.trim(), value = f.value.trim();
            if (label.isEmpty() || value.isEmpty() || ADDRESS.matcher(value).find()) continue;
            if (b.length() > 0) b.append('\n');
            b.append(label).append(": ").append(value);
        }
        return b.toString();
    }
}