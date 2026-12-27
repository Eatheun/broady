package io.github.eatheun.broady.core;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Whether a unit has the letters of a language, so that one it could only show as empty boxes is not offered. Some makers
 * leave the large fonts out to save space. Pure, with no Android, so it is tested without a device.
 */
final class LanguageLetters {
    /** Letters of a language that a font with those of its name may still lack. They are in the language's own texts. */
    static final Map<String, String> RARE = new HashMap<>();
    static {
        RARE.put("de", "ÖÜß");
        RARE.put("es", "¿Áñ");
        RARE.put("fr", "ÀÉçêô");
        RARE.put("it", "ìòù");
        RARE.put("ja", "粘薄湖暮ュ");
        RARE.put("pt-BR", "ãçêõ");
        RARE.put("ru", "Цщъё");
        RARE.put("ta", "ஃஊஞஷ");
        RARE.put("vi", "ẨỨằẽỷ");
        RARE.put("zh-CN", "媒樱蕨雾黏");
    }

    private LanguageLetters() { }

    /** @param drawn says whether the unit has a letter */
    static boolean all(String tag, String name, Predicate<String> drawn) {
        String rare = RARE.get(tag);
        return (name + (rare == null ? "" : rare)).codePoints().filter(c -> !Character.isWhitespace(c))
                .allMatch(c -> drawn.test(new String(Character.toChars(c))));
    }
}
