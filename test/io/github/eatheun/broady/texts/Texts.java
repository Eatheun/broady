package io.github.eatheun.broady.texts;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The texts of every language Broady has: those it ships, in res, and those of the language files beside them. */
public final class Texts {
    /** The file of the English texts, which every key is in. */
    public static final String ENGLISH = "res/values/strings.xml";

    private Texts() { }

    /** The texts of each file, by their names: English first, then the other files by name. */
    public static Map<String, Map<String, String>> all() throws Exception {
        Map<String, Map<String, String>> out = new LinkedHashMap<String, Map<String, String>>();
        out.put(ENGLISH, xml(new File(ENGLISH)));
        for (File dir : files("res")) {
            File f = new File(dir, "strings.xml");
            if (dir.getName().startsWith("values-") && f.isFile()) out.put(f.getPath(), xml(f));
        }
        int shipped = out.size();
        for (File f : files("languages")) {
            if (f.getName().endsWith(".properties")) out.put(f.getPath(), properties(f));
        }
        assertTrue("the language files are read too", shipped >= 2 && out.size() > shipped);
        for (String file : out.keySet()) {
            for (String key : out.get(ENGLISH).keySet()) {
                // A name that is the same in every language is only in the English file.
                if (key.equals("app_name")) out.get(file).put(key, out.get(ENGLISH).get(key));
                assertNotNull(file + " has no " + key, out.get(file).get(key));
            }
        }
        return out;
    }

    private static File[] files(String dir) {
        File[] files = new File(dir).listFiles();
        assertNotNull("run from the project folder", files);
        Arrays.sort(files);
        return files;
    }

    /** The strings of one strings.xml, as Android reads them: spaces folded and escapes undone. */
    private static Map<String, String> xml(File file) throws Exception {
        NodeList nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
                .getElementsByTagName("string");
        Map<String, String> out = new HashMap<String, String>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            out.put(e.getAttribute("name"), e.getTextContent().trim().replaceAll("\\s+", " ").replace("\\'", "'")
                    .replace("\\\"", "\"").replace("\\n", "\n"));
        }
        return out;
    }

    /** The texts of one language file: a line each, the key before the first =. */
    private static Map<String, String> properties(File file) throws Exception {
        Map<String, String> out = new HashMap<String, String>();
        for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            int at = line.indexOf('=');
            if (at > 0) out.put(line.substring(0, at), line.substring(at + 1).replace("\\n", "\n"));
        }
        return out;
    }
}
