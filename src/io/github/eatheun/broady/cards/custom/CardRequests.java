package io.github.eatheun.broady.cards.custom;

import java.util.List;
import java.util.Locale;

/**
 * What a card's web view may reach, as pure rules. Each card is served from its snapshot under a made-up https host
 * of its own, {@link #host}, so no two cards share an origin, or the storage that goes with it: IndexedDB, caches and
 * cookies. The app answers every request the engine asks it about: a file of the card's own is served, a site that
 * {@code card.json} lists is let through, and anything else is refused. The {@code .invalid} name never resolves, so
 * nothing for the card's own host can leave the unit. WebSockets do not pass through the app, so every file is also
 * served with {@link #contentPolicy}, which the engine enforces for them and for frames. WebRTC passes through
 * neither, so a page can still connect to a host the list does not name that way; the approval prompt says so.
 * Nothing here touches Android.
 */
public final class CardRequests {
    /** The domain every card's own host is under. */
    public static final String DOMAIN = "card.broady.invalid";

    private CardRequests() { }

    /** The host card {@code id} is served from, such as {@code hello.card.broady.invalid}. */
    public static String host(String id) {
        return id + "." + DOMAIN;
    }

    /** The address card {@code id} starts from: its {@code index.html}. */
    public static String entryUrl(String id) {
        return "https://" + host(id) + "/" + CardStore.ENTRY;
    }

    /** Whether a request with this scheme and host is for card {@code id}'s own files. */
    public static boolean isOwn(String id, String scheme, String host) {
        return "https".equals(lower(scheme)) && host(id).equals(lower(host));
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
     * Whether a card that lists {@code internet} may reach {@code host} over {@code scheme}: the host is one of the
     * listed names exactly. Only https is let through: the card's own origin is https, so the engine blocks plain
     * http from it anyway.
     */
    public static boolean allowsSite(List<String> internet, String scheme, String host) {
        if (internet == null || host == null || !"https".equals(lower(scheme))) return false;
        String h = lower(host);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        return internet.contains(h);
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
