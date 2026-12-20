package io.github.eatheun.broady.units;

/**
 * Which unit a head unit is, from the facts read off it. Pure rules with no Android, so they can be tested without a
 * device; {@link NwdUnit#detect} reads the properties and the volume value and asks here.
 */
public final class UnitChoice {
    private UnitChoice() { }

    /**
     * Whether the firmware property marks the unit: it either starts a launcher from that property, or the property
     * already names one.
     */
    public static boolean byProperty(String startByFw, String launcherProp) {
        return "true".equals(startByFw) || notEmpty(launcherProp);
    }

    /**
     * Whether this head unit is an NWD unit. The MCU volume value counts on its own: a unit can have that value
     * without the property, and its volume behaves the same way.
     */
    public static boolean isNwd(boolean byProperty, int mcuVolume) {
        return byProperty || mcuVolume >= 0;
    }

    private static boolean notEmpty(String s) {
        return s != null && !s.trim().isEmpty();
    }
}