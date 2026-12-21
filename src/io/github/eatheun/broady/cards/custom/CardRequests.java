package io.github.eatheun.broady.cards.custom;

import java.util.List;
import java.util.Locale;

/**
 * What a card's web view may reach, as pure rules. A card is served from its snapshot under one made-up https origin,
 * {@link #ORIGIN}, and the host answers every request itself: a file of the card's own is served, a site that
 * {@code card.json} lists is let through, and anything else is refused. The {@code .invalid} name never resolves, so
 * nothing for the card's origin can leave the unit. WebSockets do not pass through the host, so every file is also
 * served with {@link #contentPolicy}, which the engine enforces for them and for frames. Nothing here touches Android.
 */
public final class CardRequests {
    /** The host a card's own files are served from. */
    public static final String HOST = "card.broady.invalid";
    /** The origin a card's own files are served from. */
    public static final String ORIGIN = "https://" + HOST;

    private CardRequests() { }

    /** The address a card's entry file is loaded from. */
    public static String entryUrl(String entry) {
        return ORIGIN + "/" + entry;
    }

    /** Whether a request with this scheme and host is for the card's own files. */
    public static boolean isOwn(String scheme, String host) {
        return "https".equals(lower(scheme)) && HOST.equals(lower(host));
    }

    /**
     * The path inside the card's folder that a request path names, such as {@code js/app.js} for {@code /js/app.js},
     * or null when it is empty or would leave the folder.
     */
    public static String localPath(String urlPath) {
        if (urlPath == null || !urlPath.startsWith("/") || urlPath.length() == 1) return null;
        String path = urlPath.substring(1);
        if (path.indexOf('\\') >= 0 || path.indexOf('\0') >= 0) return null;
        for (String part : path.split("/", -1))
            if (part.isEmpty() || part.equals(".") || part.equals("..")) return null;
        return path;
    }

    /**
     * Whether a card that lists {@code internet} may reach {@code host} over {@code scheme}. Only https is let
     * through: the card's own origin is https, so the engine blocks plain http from it anyway. {@code *.example.org}
     * covers every site under example.org but not example.org itself.
     */
    public static boolean allowsSite(List<String> internet, String scheme, String host) {
        if (internet == null || host == null || !"https".equals(lower(scheme))) return false;
        String h = lower(host);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        for (String site : internet) {
            if (site.startsWith("*.") ? h.endsWith(site.substring(1)) : h.equals(site)) return true;
        }
        return false;
    }

    /**
     * The Content-Security-Policy every file of a card is served with. It allows the card's own files, inline
     * script and style, {@code data:} and {@code blob:}, and the listed sites over https and wss. Frames are the
     * card's own only, because every frame of the page would get the {@code broady} object; forms post only to the
     * card itself.
     */
    public static String contentPolicy(List<String> internet) {
        StringBuilder sites = new StringBuilder();
        for (String site : internet) sites.append(" https://").append(site).append(" wss://").append(site);
        return "default-src 'self' 'unsafe-inline' 'unsafe-eval' data: blob:" + sites
                + "; frame-src 'self' data: blob:; form-action 'self'; base-uri 'self'";
    }

    /** The MIME type a card's file is served as, by its name. */
    public static String mimeType(String path) {
        String name = lower(path);
        String ext = name.substring(name.lastIndexOf('.') + 1);
        switch (ext) {
            case "html": case "htm": return "text/html";
            case "js": case "mjs": return "text/javascript";
            case "css": return "text/css";
            case "json": return "application/json";
            case "txt": return "text/plain";
            case "svg": return "image/svg+xml";
            case "png": return "image/png";
            case "jpg": case "jpeg": return "image/jpeg";
            case "gif": return "image/gif";
            case "webp": return "image/webp";
            case "ico": return "image/x-icon";
            case "woff": return "font/woff";
            case "woff2": return "font/woff2";
            case "ttf": return "font/ttf";
            case "otf": return "font/otf";
            case "mp3": return "audio/mpeg";
            case "ogg": return "audio/ogg";
            case "wav": return "audio/wav";
            case "mp4": return "video/mp4";
            case "webm": return "video/webm";
            default: return "application/octet-stream";
        }
    }

    /** The text encoding a file of this MIME type is served with: UTF-8 for text, null for binary files. */
    public static String encoding(String mimeType) {
        return mimeType.startsWith("text/") || mimeType.equals("application/json") || mimeType.equals("image/svg+xml")
                ? "utf-8" : null;
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
