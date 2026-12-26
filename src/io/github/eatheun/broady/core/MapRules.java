package io.github.eatheun.broady.core;

/**
 * The map's rules, pure with no Android so they are tested without a device: where the car is drawn, where a position
 * falls on the map, when it has moved far enough to draw again, how many tiles to keep in memory, when a fix is worth
 * saving for the next start, and the muted colours tiles are drawn in. {@code LiveMap} draws the map, and {@link Loc}
 * saves the fix.
 */
public final class MapRules {
    /**
     * The car's usual position in the box (a fraction of width/height, from the start edge): slightly low. While the
     * drive card shows a turn, {@code TurnBox.car} gives its place there.
     */
    public static final float CAR_X = 0.62f, CAR_Y = 0.56f;
    /** The radius of the car marker with its white edge, in units. */
    public static final float CAR_RADIUS = 14;
    /** A new fix is saved once it is this far from the saved one, and no sooner than this after the last save. */
    static final double SAVE_METRES = 50;
    static final long SAVE_MS = 30_000L;
    /** Web Mercator stops here, so the map is square. */
    private static final double MAX_LAT = 85.05112878;
    private static final double EARTH_METRES = 6_371_000;

    private MapRules() { }

    /** Web Mercator: how far a longitude is from the map's west edge, in tiles at this zoom. */
    public static double tileX(double lon, int zoom) {
        return (lon + 180.0) / 360.0 * (1 << zoom);
    }

    /** Web Mercator: how far a latitude is from the map's north edge, in tiles at this zoom. */
    public static double tileY(double lat, int zoom) {
        double rad = Math.toRadians(Math.max(-MAX_LAT, Math.min(MAX_LAT, lat)));
        return (1.0 - Math.log(Math.tan(rad) + 1.0 / Math.cos(rad)) / Math.PI) / 2.0 * (1 << zoom);
    }

    /**
     * Whether a position at ({@code x}, {@code y}) tiles lands at least a whole pixel away from the one drawn at
     * ({@code x0}, {@code y0}), with tiles {@code tilePx} pixels wide. Anything less would draw the same picture.
     */
    public static boolean moved(double x0, double y0, double x, double y, double tilePx) {
        return Math.abs(x - x0) * tilePx >= 1 || Math.abs(y - y0) * tilePx >= 1;
    }

    /**
     * How many tiles {@code tilePx} pixels wide to keep in memory for a map this large: the most it can draw wherever
     * the car is, and one more row or column, so going back over a tile's edge loads nothing.
     */
    public static int tilesHeld(int w, int h, double tilePx) {
        if (w <= 0 || h <= 0) return 0;
        int cols = (int) Math.ceil(w / tilePx) + 1, rows = (int) Math.ceil(h / tilePx) + 1;
        return cols * rows + Math.max(cols, rows);
    }

    /**
     * Whether a new fix is worth saving: at once when none was saved yet in this run ({@code savedAt} 0), and after
     * that once {@link #SAVE_MS} have passed since the last save and the fix is at least {@link #SAVE_METRES} from it.
     * A parked car writes nothing, and a moving one at most twice a minute. Times are in milliseconds.
     */
    public static boolean saveDue(double lat0, double lon0, long savedAt, double lat, double lon, long now) {
        return savedAt == 0 || (now - savedAt >= SAVE_MS && metres(lat0, lon0, lat, lon) >= SAVE_METRES);
    }

    /** The distance between two positions in metres, close enough over a few kilometres. */
    static double metres(double lat0, double lon0, double lat, double lon) {
        double x = Math.toRadians(lon - lon0) * Math.cos(Math.toRadians((lat + lat0) / 2));
        double y = Math.toRadians(lat - lat0);
        return Math.sqrt(x * x + y * y) * EARTH_METRES;
    }

    /**
     * The muted map, as the 4x5 colour matrix Android's ColorMatrix takes: a tile's light parts are drawn in
     * {@code map} and its dark parts in {@code ink}, by their brightness, so the tiles take the theme's colours in the
     * day and the night look alike. Both are #AARRGGBB colours from theme.css. The ink's alpha says how strongly:
     * opaque leaves nothing of the tiles' own colours, transparent leaves the tiles as they are, and between keeps
     * that share of them.
     */
    public static float[] muted(int map, int ink) {
        float strength = (ink >>> 24) / 255f;
        float[] m = new float[20];
        for (int c = 0; c < 3; c++) {
            int shift = 16 - 8 * c;
            float dark = (ink >> shift) & 0xFF, light = (map >> shift) & 0xFF;
            float k = strength * (light - dark) / 255f;
            m[c * 5] = k * 0.2126f;
            m[c * 5 + 1] = k * 0.7152f;
            m[c * 5 + 2] = k * 0.0722f;
            m[c * 5 + c] += 1 - strength;
            m[c * 5 + 4] = strength * dark;
        }
        m[18] = 1;
        return m;
    }
}
