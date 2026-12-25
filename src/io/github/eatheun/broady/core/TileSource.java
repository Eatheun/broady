package io.github.eatheun.broady.core;

import java.util.Map;

import io.github.eatheun.broady.ui.Json;

/**
 * Where the map's tiles come from: a provider the owner chooses, named in {@code tiles.json} in Broady's folder on the
 * unit. Broady ships none, so with no file, or one that does not read, the map is a plain backdrop with the position.
 * Pure, with no Android, so it is tested without a device; {@link Tiles} fetches the tiles.
 *
 * <pre>{"url": "https://tiles.example.com/{z}/{x}/{y}.png?key={key}", "key": "...", "attribution": "..."}</pre>
 *
 * <p>{@code url} is an https address with {@code {z}}, {@code {x}} and {@code {y}} in it, or the path of tiles kept
 * in Broady's folder, such as {@code tiles/{z}/{x}/{y}.png}. A {@code {key}} in it becomes {@code key}, which keeps the
 * key in one place and out of the log. {@code attribution} is drawn on the map, as most providers ask.
 */
public final class TileSource {
    /** The text drawn on the map for the provider, or empty. */
    public final String attribution;
    /** True for tiles kept in Broady's folder, read from there; false for tiles downloaded over https. */
    public final boolean local;
    /** A short name for this address, so tiles from another one are never taken for its own. */
    public final String id;
    private final String url, key;

    private TileSource(String url, String key, String attribution, boolean local) {
        this.url = url;
        this.key = key;
        this.attribution = attribution;
        this.local = local;
        id = Integer.toHexString(url.hashCode());
    }

    /**
     * The source this text names, or null when it names none: not a JSON object, no url, a url without {z}, {x} and
     * {y}, or with any other {name} in it, such as the {s} or {r} of some providers' examples, which nothing fills in, a
     * url that is neither https nor a path inside Broady's folder, or a {key} with no key to put there.
     */
    public static TileSource parse(String text) {
        Object root = Json.parse(text);
        if (!(root instanceof Map)) return null;
        Map<?, ?> file = (Map<?, ?>) root;
        String url = text(file.get("url")), key = text(file.get("key"));
        if (!url.contains("{z}") || !url.contains("{x}") || !url.contains("{y}")) return null;
        if (url.replace("{z}", "").replace("{x}", "").replace("{y}", "").replace("{key}", "").contains("{")) return null;
        boolean web = url.startsWith("https://");
        if (!web && (url.contains(":") || url.startsWith("/") || url.contains(".."))) return null;
        if (url.contains("{key}") && key.isEmpty()) return null;
        return new TileSource(url, key, text(file.get("attribution")), !web);
    }

    /** The address, or the path in Broady's folder, of one tile by its {@link TilesCache#key}. */
    String tile(long key) {
        return tile((int) (key >> 48), (int) (key >> 24 & 0xFFFFFF), (int) (key & 0xFFFFFF));
    }

    /** The address, or the path in Broady's folder, of one tile. */
    public String tile(int z, int x, int y) {
        return url.replace("{z}", Integer.toString(z)).replace("{x}", Integer.toString(x))
                .replace("{y}", Integer.toString(y)).replace("{key}", key);
    }

    /** Whether this is the same address with the same key, so what was learned from its server still holds. */
    boolean same(TileSource s) {
        return s != null && url.equals(s.url) && key.equals(s.key);
    }

    private static String text(Object v) {
        return v instanceof String ? ((String) v).trim() : "";
    }
}
