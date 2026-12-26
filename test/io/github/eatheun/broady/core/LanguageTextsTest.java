package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

/** What a language file gives in place of the English texts, where null leaves the English one. */
public class LanguageTextsTest {
    private static final String[] NAMES = {"apps", "cancel", "hidden", "saved"};
    private static final String[] ENGLISH = {"All\nApps", "Cancel", "Hidden (%1$d)", "%1$s saved as %2$d"};

    @Test public void theTextsOfTheFileAreInTheOrderOfTheNames() {
        assertArrayEquals(new String[] {"Все\nприложения", "Отмена", "Скрытые (%1$d)", "%2$d: %1$s"},
                read("saved=%2$d: %1$s\nhidden=Скрытые (%1$d)\napps=Все\\nприложения\ncancel=Отмена\n"));
    }

    @Test public void aMissingOrEmptyTextIsEnglish() {
        assertArrayEquals(new String[] {null, null, "(%1$d)", null}, read("hidden=(%1$d)\ncancel=\nunknown=x\n"));
        assertArrayEquals(new String[4], read(""));
    }

    @Test public void aTextWithOtherPlaceholdersIsEnglish() {
        for (String wrong : new String[] {"none", "%1$s", "%2$d", "%d", "%1$d %1$d", "%1$d %", "100 % %1$d", "%1$d%%", "%1$,d"}) {
            assertNull(wrong, read("hidden=" + wrong)[2]);
        }
        assertNull(read("saved=%1$s %2$s")[3]);
        assertNull(read("cancel=%s")[1]);
    }

    @Test public void onlyAWholeLineOfItsNameIsAText() {
        assertArrayEquals(new String[4], read("my_apps=x\ncancel\n cancel=x\nhidden\\n=x\ncancel_it=x\n"));
        assertEquals("a = b", read("apps=x\ncancel=a = b")[1]);
    }

    @Test public void aFileOfAnythingElseIsEnglish() {
        assertArrayEquals(new String[4], read("<!DOCTYPE html>\n<html lang=\"en\">\n<title>Not found</title>\n"));
    }

    /** Every text of every language file in the repository is shown: none of them falls back to English. */
    @Test public void theFilesInTheRepositoryAreShownWhole() throws Exception {
        List<String> names = new ArrayList<>(), english = new ArrayList<>();
        NodeList all = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File("res/values/strings.xml"))
                .getElementsByTagName("string");
        for (int i = 0; i < all.getLength(); i++) {
            Element e = (Element) all.item(i);
            if (e.getAttribute("translatable").equals("false")) continue;
            names.add(e.getAttribute("name"));
            english.add(e.getTextContent());
        }
        File[] files = new File("languages").listFiles();
        assertTrue("run from the project folder", files != null && files.length > 0);
        for (File f : files) {
            String[] texts = LanguageStore.texts(Files.readAllBytes(f.toPath()), names.toArray(new String[0]),
                    english.toArray(new String[0]));
            for (int i = 0; i < texts.length; i++) assertTrue(f + " " + names.get(i), texts[i] != null);
        }
    }

    @Test public void theIndonesianFileReadsAsWritten() throws Exception {
        String[] texts = LanguageStore.texts(Files.readAllBytes(new File("languages/in.properties").toPath()),
                new String[] {"language_name", "nav_apps"}, new String[] {"", ""});
        assertEquals("Bahasa Indonesia", texts[0]);
        assertEquals("Semua\nAplikasi", texts[1]);
    }

    private static String[] read(String file) {
        return LanguageStore.texts(file.getBytes(StandardCharsets.UTF_8), NAMES, ENGLISH);
    }
}
