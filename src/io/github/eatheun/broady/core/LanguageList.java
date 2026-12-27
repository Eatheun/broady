package io.github.eatheun.broady.core;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The languages there are to download, as the project publishes them in {@code languages.list}. Its first line is the
 * signature of all the bytes after it. Then come the number of the list, which goes up with every new one, the commit
 * of the project that has the files, and a line for each language: its tag, its own name and the SHA-256 of its file,
 * with a tab between. ci/language_list.py makes it. Pure, with no Android, so it is tested without a device.
 */
final class LanguageList {
    /** Room for some hundreds of languages. */
    static final int MAX_BYTES = 32 << 10;

    /** A signature in its usual form (DER), in hex. */
    private static final Pattern SIGNATURE = Pattern.compile("30(?:[0-9a-f]{2}){1,71}");
    private static final Pattern HEAD = Pattern.compile("([1-9][0-9]{0,8})\n([0-9a-f]{40})\n");
    /** A tag is also the name of a file, here and in the project, so it can hold no other letters. */
    static final String TAG = "[a-z]{2,3}(?:-[A-Za-z0-9]{2,8})*";
    private static final Pattern LANGUAGE = Pattern.compile("(" + TAG + ")\t([^\\x00-\\x1f\\x7f]{1,64})\t([0-9a-f]{64})\n");

    static final class Language {
        final String tag, name, sha256;

        Language(String tag, String name, String sha256) {
            this.tag = tag;
            this.name = name;
            this.sha256 = sha256;
        }
    }

    final int number;
    final String commit;
    /** By tag, in the order of the list. */
    final Map<String, Language> languages = new LinkedHashMap<>();

    private LanguageList(String text) throws IOException {
        Matcher head = HEAD.matcher(text), m = LANGUAGE.matcher(text);
        if (!head.lookingAt()) throw new Fetch.Failed("not a list", 0, 0);
        number = Integer.parseInt(head.group(1));
        commit = head.group(2);
        int at = head.end();
        do {
            if (!m.region(at, text.length()).lookingAt()) throw new Fetch.Failed("not a list", 0, 0);
            Language l = new Language(m.group(1), m.group(2), m.group(3));
            if (languages.put(l.tag, l) != null) throw new Fetch.Failed("a language twice", 0, 0);
            at = m.end();
        } while (at < text.length());
    }

    /**
     * The list in {@code file}, signed with the private half of {@code key}, a public key (X.509) in hex. Nothing after
     * the signature is read before it is found good, and anything unexpected refuses the whole list.
     */
    static LanguageList of(byte[] file, String key) throws IOException, GeneralSecurityException {
        if (file.length > MAX_BYTES) throw new Fetch.Failed("too large", 0, 0);
        int end = 0;
        while (end < file.length && file[end] != '\n') end++;
        String signature = new String(file, 0, end, StandardCharsets.US_ASCII);
        if (end == file.length || !SIGNATURE.matcher(signature).matches()) throw new Fetch.Failed("no signature", 0, 0);
        int start = end + 1, length = file.length - start;
        Signature s = Signature.getInstance("SHA256withECDSA");
        s.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(bytes(key))));
        s.update(file, start, length);
        if (!s.verify(bytes(signature))) throw new Fetch.Failed("wrong signature", 0, 0);
        return new LanguageList(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file, start, length)).toString());
    }

    /** What the hex says. A key and a signature both begin with 30, so no zero in front is lost. */
    private static byte[] bytes(String hex) {
        return new BigInteger(hex, 16).toByteArray();
    }
}
