package io.github.eatheun.broady.core;

import android.content.res.Resources;

import io.github.eatheun.broady.Languages;

/**
 * Broady's resources with the texts of a language file in front. Every text on screen, in a dialog, a message or a spoken
 * label is asked for by its number, and all those ways end in {@link #getText(int)}. A text the file does not have, or
 * has with other placeholders, comes from the app itself. No language file is loaded yet, so all of them do.
 */
public final class Texts extends Resources {
    /** The loaded file's texts, by number from {@link Languages#FIRST_TEXT} on; null while no file is loaded. */
    private static volatile String[] loaded;

    private final String[] texts;

    /** The one way there is to make resources with another getText; Android marks it deprecated, not removed. */
    @SuppressWarnings("deprecation")
    private Texts(Resources own, String[] texts) {
        super(own.getAssets(), own.getDisplayMetrics(), own.getConfiguration());
        this.texts = texts;
    }

    /** These resources of Broady's with the loaded texts in front, or the very same ones while no file is loaded. */
    public static Resources over(Resources own) {
        String[] t = loaded;
        return t == null ? own : new Texts(own, t);
    }

    @Override public CharSequence getText(int id) {
        int i = id - Languages.FIRST_TEXT;
        return i >= 0 && i < texts.length && texts[i] != null ? texts[i] : super.getText(id);
    }

    /**
     * Load a language file, or none for null, as {@link LanguageStore#read} gives for a missing or damaged one:
     * {@link #over} has its texts from then on. Off the main thread. {@code own} are the app's own resources.
     */
    static void load(Resources own, byte[] file) {
        if (file == null) {
            loaded = null;
            return;
        }
        String[] names = Languages.TEXTS.split(" "), english = new String[names.length];
        for (int i = 0; i < names.length; i++) english[i] = own.getString(Languages.FIRST_TEXT + i);
        loaded = LanguageStore.texts(file, names, english);
    }
}
