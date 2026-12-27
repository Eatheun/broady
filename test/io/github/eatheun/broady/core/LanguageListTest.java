package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;

/** Which lists of languages the app takes. */
public class LanguageListTest {
    private static final String HEAD = "7\n" + SignedLists.COMMIT + "\n";
    private static final String HASH = "0c8f95497c79c16eb31e32d204925051064291aa568a62fead265c49566a97d2";
    private static final String GERMAN = "de\tDeutsch\t" + HASH + "\n";

    private SignedLists signed;

    @Before public void key() throws Exception {
        signed = new SignedLists();
    }

    @Test public void aSignedListIsRead() throws Exception {
        LanguageList l = LanguageList.of(signed.sign(HEAD + GERMAN + "pt-BR\tPortuguês (Brasil)\t" + HASH + "\n"
                + "ta\tதமிழ்\t" + HASH.replace('0', 'f') + "\n"), signed.key);
        assertEquals(7, l.number);
        assertEquals(SignedLists.COMMIT, l.commit);
        assertEquals(Arrays.asList("de", "pt-BR", "ta"), new ArrayList<>(l.languages.keySet()));
        assertEquals("Português (Brasil)", l.languages.get("pt-BR").name);
        assertEquals("தமிழ்", l.languages.get("ta").name);
        assertEquals(HASH, l.languages.get("de").sha256);
    }

    /** The list this version of Broady comes with is read by the app, with the key in the app. */
    @Test public void theListInTheRepositoryIsRead() throws Exception {
        byte[] file = Files.readAllBytes(new File("languages.list").toPath());
        LanguageList l = LanguageList.of(file, LanguageDownloads.KEY);
        assertEquals("Bahasa Indonesia", l.languages.get("in").name);
    }

    @Test public void aListSignedWithAnotherKeyIsRefused() throws Exception {
        refused("wrong signature", new SignedLists().sign(HEAD + GERMAN));
    }

    @Test public void aListWithAnyByteChangedIsRefused() throws Exception {
        byte[] good = signed.sign(HEAD + GERMAN);
        for (int at = 0; at < good.length; at++) {
            byte[] bad = good.clone();
            bad[at] ^= 1;
            refused(null, bad);
        }
    }

    @Test public void aListThatIsCutOffOrHasMoreIsRefused() throws Exception {
        byte[] good = signed.sign(HEAD + GERMAN);
        for (int length = 0; length < good.length; length++) refused(null, Arrays.copyOf(good, length));
        refused("wrong signature", Arrays.copyOf(good, good.length + 1));
    }

    @Test public void aListWithNoSignatureIsRefused() {
        refused("no signature", (HEAD + GERMAN).getBytes(StandardCharsets.UTF_8));
        refused("no signature", ("\n" + HEAD + GERMAN).getBytes(StandardCharsets.UTF_8));
        refused("no signature", "<!DOCTYPE html>\n<title>Not found</title>\n".getBytes(StandardCharsets.UTF_8));
    }

    /** The right key signed it, but it is not as a list must be. */
    @Test public void anythingUnexpectedRefusesTheWholeList() throws Exception {
        for (String text : new String[] {
                "", "7", HEAD, GERMAN, HEAD.trim() + "\t\n" + GERMAN, HEAD + "\n" + GERMAN, HEAD + GERMAN + "\n",
                HEAD + GERMAN.trim(), HEAD + GERMAN.replace("\n", "\r\n"), HEAD + GERMAN + "more",
                "0" + HEAD + GERMAN, "-" + HEAD + GERMAN, "+" + HEAD + GERMAN, " " + HEAD + GERMAN, "0\n" + HEAD.substring(2) + GERMAN,
                "1234567890\n" + HEAD.substring(2) + GERMAN, "٧" + HEAD.substring(1) + GERMAN,
                "7\nmain\n" + GERMAN, "7\n" + SignedLists.COMMIT.substring(1) + "\n" + GERMAN, HEAD.toUpperCase() + GERMAN,
                HEAD + GERMAN.replace('\t', ' '), HEAD + GERMAN.replace("Deutsch", ""), HEAD + GERMAN.replace("Deutsch", "Deu\0tsch"),
                HEAD + GERMAN.replace("Deutsch", "Deutsch\tmore"), HEAD + GERMAN.replace("Deutsch", new String(new char[65]).replace('\0', 'x')),
                HEAD + GERMAN.replace("de\t", "\t"), HEAD + GERMAN.replace("de\t", "../de\t"), HEAD + GERMAN.replace("de\t", "de/x\t"),
                HEAD + GERMAN.replace("de\t", "DE\t"), HEAD + GERMAN.replace("de\t", "list\t"), HEAD + GERMAN.replace("de\t", "de.part\t"),
                HEAD + GERMAN.replace(HASH, HASH.substring(1)), HEAD + GERMAN.replace(HASH, HASH.toUpperCase()),
                HEAD + GERMAN.replace(HASH, HASH + "0")}) {
            refused("not a list", signed.sign(text));
        }
        refused("a language twice", signed.sign(HEAD + GERMAN + GERMAN.replace("Deutsch", "German")));
        byte[] notUtf8 = (HEAD + GERMAN.replace("Deutsch", "Fran\u00e7ais")).getBytes(StandardCharsets.ISO_8859_1);
        refused(null, signed.sign(notUtf8));
    }

    @Test public void aListThatIsTooLargeIsRefused() throws Exception {
        StringBuilder many = new StringBuilder(HEAD);
        while (many.length() <= LanguageList.MAX_BYTES) many.append("aa-").append(many.length()).append("\tname\t").append(HASH).append('\n');
        refused("too large", signed.sign(many.toString()));
        many.setLength(many.lastIndexOf("\n", many.length() - 200) + 1);
        assertTrue(LanguageList.of(signed.sign(many.toString()), signed.key).languages.size() > 300);
    }

    /** {@code why} is what is said, or null when that does not matter. */
    private void refused(String why, byte[] file) {
        String said;
        try {
            LanguageList.of(file, signed.key);
            said = null;
        } catch (Exception e) {
            said = LanguageStore.why(e);
        }
        if (said == null) fail("taken: " + new String(file, StandardCharsets.UTF_8));
        if (why != null) assertEquals(new String(file, StandardCharsets.UTF_8), why, said);
    }
}
