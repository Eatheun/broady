package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.Test;

/**
 * The first check of a card's files. A broken script or page is refused before it is shown, so the last working
 * version stays and the message can name the line. This is a balance check, not a parser, so the tests stay with
 * what it promises: unterminated strings, unbalanced brackets and tags.
 */
public class CardCheckTest {
    @Test public void acceptsSoundJavaScript() {
        assertEquals(0, CardCheck.checkJs("function f() {\n  var s = \"} not a brace\";\n  return [1, 2];\n}"));
        assertEquals(0, CardCheck.checkJs("// a comment with ( a bracket\nvar t = `template ${x}`; /* block { */"));
        assertEquals(0, CardCheck.checkJs(""));
    }

    /** Regular expressions may hold quotes and brackets of their own; they are not strings or open brackets. */
    @Test public void acceptsRegularExpressions() {
        assertEquals(0, CardCheck.checkJs("var s = t.replace(/\"/g, \"&quot;\").replace(/'/g, \"&#39;\");"));
        assertEquals(0, CardCheck.checkJs("if (/[(]/.test(s)) {\n  x = /a\\/b[/\\]]/gi;\n}"));
        assertEquals(0, CardCheck.checkJs("function f(s) {\n  return /^[{]+$/.test(s);\n}"));
        // A slash after a value is a division, even with a quote further on the line.
        assertEquals(0, CardCheck.checkJs("var half = (a + b) / 2, q = \"/\";\nvar r = c / d / e;"));
        assertEquals(0, CardCheck.checkJs("i++ / 2;\nvar s = \"x\";"));
    }

    /** After {@code ++} and {@code --} a slash divides, also with another slash further on the line. */
    @Test public void aSlashAfterAnIncrementIsADivision() {
        assertEquals(0, CardCheck.checkJs("var x = i++ / 2 + (b / 3);"));
        assertEquals(0, CardCheck.checkJs("var x = (i-- / 2) + '/';"));
        assertEquals(0, CardCheck.checkJs("var x = a + +/[(]/.test(s);"));
    }

    /** After the brackets of an if or a loop a slash starts a regular expression; after other brackets it divides. */
    @Test public void aRegularExpressionMayFollowTheBracketsOfAStatement() {
        assertEquals(0, CardCheck.checkJs("if (ok(s)) /[\"(]/.test(s) && go();"));
        assertEquals(0, CardCheck.checkJs("while (n--) /'/.exec(s);"));
        assertEquals(0, CardCheck.checkJs("var x = f(a) / 2 + (b / 3);\nvar y = o.if(a) / 2 + (b / 3);"));
        assertEquals(2, CardCheck.checkJs("if (a) /x/.test(s);\nvar s = \"open;"));
    }

    /** The brackets of {@code for await} are those of a loop; those after any other {@code await} hold a value. */
    @Test public void aRegularExpressionMayFollowTheBracketsOfAForAwait() {
        assertEquals(0, CardCheck.checkJs("for await (const x of y) /[(]/.test(x);"));
        assertEquals(0, CardCheck.checkJs("for /* each */ await\n(const x of y) /[(]/.test(x);"));
        assertEquals(0, CardCheck.checkJs("var a = await (b) / 2 + (c / 3);"));
        assertEquals(0, CardCheck.checkJs("var a = o.for\nawait (b) / 2 + (c / 3);"));
    }

    @Test public void aModuleMayExportARegularExpression() {
        assertEquals(0, CardCheck.checkJs("export default /[\"(]/;"));
        assertEquals(0, CardCheck.checkJs("var a = o.default / 2 + (b / 3);"));
    }

    /** A private name may be a word of the language; it is still a value, so a slash after it divides. */
    @Test public void aSlashAfterAPrivateNameIsADivision() {
        assertEquals(0, CardCheck.checkJs("var a = this.#in / 2 + (b / 3);"));
        assertEquals(0, CardCheck.checkJs("var a = this.#if(b) / 2 + (c / 3);"));
        assertEquals(0, CardCheck.checkJs("var a = #in in /[(]/;"));
    }

    /** What comes before a slash is the code before it, not a comment, and a regular expression is a value itself. */
    @Test public void aCommentDoesNotHideWhatASlashIs() {
        assertEquals(0, CardCheck.checkJs("x = /* why */ /[(\"]/.test(s);"));
        assertEquals(0, CardCheck.checkJs("var a = b // half\n / 2 + (c / 3);"));
        assertEquals(0, CardCheck.checkJs("var a = /x+/ / 2 + (b / 3), c = d / /[(]/.exec(s);"));
        assertEquals(0, CardCheck.checkJs("var a = o.in / 2 + (b / 3);"));
    }

    /** A template string may hold code, and that code more template strings, as deep as it likes. */
    @Test public void acceptsTemplateStringsInsideTemplateStrings() {
        assertEquals(0, CardCheck.checkJs("var s = `a ${b ? `(${c}` : '`'} d ${ {x: 1}.x } }`;\nvar t = [1];"));
        assertEquals(0, CardCheck.checkJs("`${`${`${1}`}`}` + `$` + `$${2}{` + `\\${`"));
        assertEquals(2, CardCheck.checkJs("var a = 1;\nvar s = `x ${a}\n y;"));
        assertEquals(1, CardCheck.checkJs("var s = `x ${a;\n"));
        assertEquals(3, CardCheck.checkJs("var s = `\n${a}\n${b)}`;\n"));
    }

    /** A line on which no regular expression ends is read once, not again from every slash. */
    @Test(timeout = 5000) public void aLongLineOfSlashesIsReadOnce() {
        for (String part : new String[] {",/[", ",/\\]", ",/[\\]", "=/(", "/", "for await(/[", "await (/[", "#in/["}) {
            StringBuilder s = new StringBuilder("a");
            while (s.length() < 1 << 20) s.append(part);
            CardCheck.checkJs(s.toString());
        }
        StringBuilder s = new StringBuilder("a = [1");
        for (int i = 0; i < 400000; i++) s.append(",/[");
        assertEquals(1, CardCheck.checkJs(s.toString()));
    }

    @Test public void reportsTheLineOfBrokenJavaScriptAfterARegularExpression() {
        assertEquals(2, CardCheck.checkJs("var r = /[)]/;\nvar s = \"open;"));
        assertEquals(3, CardCheck.checkJs("var r = /\"/g;\n\n}"));
    }

    @Test public void reportsTheLineOfBrokenJavaScript() {
        // Unterminated string on line 2.
        assertEquals(2, CardCheck.checkJs("var a = 1;\nvar b = \"oops;\nvar c = 2;"));
        // A closing bracket with nothing open on line 2.
        assertEquals(2, CardCheck.checkJs("var a = (1);\n}"));
        // An unclosed brace opened on line 1.
        assertEquals(1, CardCheck.checkJs("function f() {\n  return 1;"));
        // An unterminated block comment.
        assertEquals(1, CardCheck.checkJs("/* never ends\nvar a = 1;"));
    }

    @Test public void acceptsSoundHtmlAndCss() {
        assertEquals(0, CardCheck.checkHtml(
                "<!DOCTYPE html>\n<html><body><div class=\"x\"><br><img src=\"a.png\"></div>\n"
                        + "<script>var s = \"</notatag\";</script></body></html>"));
        assertEquals(0, CardCheck.checkHtml("<div/>"));
        assertEquals(0, CardCheck.checkCss(".a { color: red; }\n/* { */ .b { margin: 0; }"));
    }

    /** HTML lets a page leave out the end tag of li, p, td and the like; the end of the parent closes them. */
    @Test public void acceptsLeftOutEndTags() {
        assertEquals(0, CardCheck.checkHtml("<ul><li>a<li>b</ul>"));
        assertEquals(0, CardCheck.checkHtml("<p>one<p>two"));
        assertEquals(0, CardCheck.checkHtml("<table><tr><td>1<td>2<tr><td>3</table>"));
        assertEquals(0, CardCheck.checkHtml("<html><head><title>t</title><body><div>x</div>"));
        assertEquals(0, CardCheck.checkHtml("<div><p>x</div>"));
        // An element whose end tag is required still has to be closed.
        assertEquals(2, CardCheck.checkHtml("<ul><li><span>a\n</ul>"));
        assertEquals(1, CardCheck.checkHtml("<div><li>a"));
    }

    @Test public void reportsTheLineOfBrokenHtmlAndCss() {
        // The </div> on line 2 closes a span that is still open.
        assertEquals(2, CardCheck.checkHtml("<div><span>\n</div>"));
        // The div opened on line 1 is never closed.
        assertEquals(1, CardCheck.checkHtml("<div>\n<p>hi</p>"));
        assertEquals(1, CardCheck.checkHtml("<div"));
        assertEquals(2, CardCheck.checkCss(".a { color: red;\n} extra }"));
    }

    @Test public void dispatchesByFileName() {
        assertEquals(2, CardCheck.checkFile("app.js", "var a = 1;\n\"oops"));
        assertEquals(2, CardCheck.checkFile("lib/util.mjs", "export var a = 1;\n\"oops"));
        assertEquals(2, CardCheck.checkFile("index.html", "<div>\n</span>"));
        assertEquals(0, CardCheck.checkFile("logo.png", "\u0000\u0001"));
    }

    @Test public void findsOnlyLocalReferences() {
        String html = "<script src=\"app.js\"></script>\n"
                + "<link rel=\"stylesheet\" href=\"style.css\">\n"
                + "<script src=\"https://example.com/x.js\"></script>\n"
                + "<script src=\"//example.com/y.js\"></script>\n"
                + "<link href='data:text/css,body{}'>\n"
                + "<script src=\"app.js\"></script>";
        assertEquals(Arrays.asList("app.js", "style.css"), refs(html));
    }

    private static List<String> refs(String html) {
        return new ArrayList<String>(CardCheck.localRefs(html).keySet());
    }

    /** Only a link that loads its file into the page is a reference; a missing icon or manifest breaks nothing. */
    @Test public void onlyLinksThatLoadAFileAreReferences() {
        assertEquals(Arrays.asList("style.css", "lib/util.mjs", "alt.css"), refs(
                "<link rel=\"icon\" href=\"favicon.ico\">\n"
                        + "<link rel=\"manifest\" href=\"app.webmanifest\">\n"
                        + "<link rel=\"Stylesheet\" href=\"style.css\">\n"
                        + "<link rel=\"modulepreload\" href=\"lib/util.mjs\">\n"
                        + "<link rel=\" alternate  stylesheet\" href=\"alt.css\">\n"
                        + "<link href=\"nothing.css\">\n"
                        + "<link rel=\"preconnect stylesheets\" href=\"x.css\">"));
    }

    /**
     * Text does not move where tags are read. "\u0130" (capital I with a dot, as in \u0130stanbul) becomes two
     * characters when lower-cased, and a reference after it, in the page or in the same tag, is still found.
     */
    @Test public void textThatGrowsWhenLowerCasedHidesNoReference() {
        assertEquals(Arrays.asList("app.js"), refs("<p>\u0130stanbul</p>\n<script src=\"app.js\"></script>"));
        assertEquals(Arrays.asList("app.js"), refs("<script title=\"\u0130\" src=\"app.js\"></script>"));
        assertEquals(Arrays.asList("style.css"),
                refs("<link title=\"\u0130zmir\" rel=\"stylesheet\" href=\"style.css\">"));
    }

    /**
     * HTML reads tag and attribute names without regard to ASCII case, whatever the unit's language. In Turkish,
     * "I" lower-cases to a dotless "\u0131", so {@code SCRIPT} must not become another name there.
     */
    @Test public void tagNamesReadTheSameInEveryLanguage() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        try {
            assertEquals(0, CardCheck.checkHtml("<HTML><BODY>\n<SCRIPT>if (a<b) { }</SCRIPT>\n</BODY></HTML>"));
            assertEquals(Arrays.asList("app.js", "style.css"),
                    refs("<SCRIPT SRC=\"app.js\"></SCRIPT>\n<LINK REL=\"STYLESHEET\" HREF=\"style.css\">"));
        } finally {
            Locale.setDefault(before);
        }
    }

    /** Each reference comes with the line of the page that first names it, so a missing file can be pointed at. */
    @Test public void eachReferenceHasTheLineThatNamesIt() {
        Map<String, Integer> refs = CardCheck.localRefs("<!DOCTYPE html>\n<html><head>\n"
                + "<link rel=\"stylesheet\"\n  href=\"style.css\">\n</head><body>\n<!-- a\ncomment -->\n"
                + "<script src=\"app.js\"></script>\n<script src=\"./app.js\"></script>\n</body></html>");
        assertEquals(2, refs.size());
        assertEquals(Integer.valueOf(3), refs.get("style.css"));
        assertEquals(Integer.valueOf(8), refs.get("app.js"));
    }

    /**
     * A reference is the file the page loads, resolved against {@code https://<id>.card.broady.invalid/index.html} as a
     * browser resolves it (the URL Standard): {@code ./} and a leading {@code /} name the top of the folder, and
     * {@code ..} cannot climb above it.
     */
    @Test public void aReferenceIsTheFileThePageLoads() {
        String html = "<script src=\"./app.js\"></script>\n"
                + "<script type=\"module\" src=\"/lib/util.mjs\"></script>\n"
                + "<link rel=\"stylesheet\" href=\"css/./../css/style.css\">\n"
                + "<script src=\"../../top.js\"></script>\n"
                + "<script src=app.js></script>\n"
                + "<link rel=stylesheet href=/css/style.css>";
        assertEquals(Arrays.asList("app.js", "lib/util.mjs", "css/style.css", "top.js"), refs(html));
        assertEquals(Arrays.asList(),
                refs("<script src=\"./\"></script><script src=\"js/..\"></script>"));
    }

    /** A query or fragment names no part of the file: {@code app.js?v=2} is the file {@code app.js}. */
    @Test public void aReferenceIsTheFileWithoutItsQuery() {
        assertEquals(Arrays.asList("app.js", "style.css"), refs(
                "<script src=\"app.js?v=2\"></script><link rel=\"stylesheet\" href=\"style.css#x\">"));
    }

    /** As in HTML, a {@code <} before a space or a digit is text, not a tag. */
    @Test public void aLessThanSignInTextIsNotATag() {
        assertEquals(0, CardCheck.checkHtml("<html><body>\n<p>Speed < 50</p>\n<p>3 <4</p>\n</body></html>"));
        assertEquals(0, CardCheck.checkHtml("<p>1 < 2 > 0</p>"));
        assertEquals(3, CardCheck.checkHtml("<div>\n<p>Speed < 50</p>\n</span>"));
        assertEquals(Arrays.asList("app.js"), refs(
                "<p>a < b</p><script src=\"app.js\"></script>"));
    }

    /** An attribute is matched by its whole name: {@code hreflang} is not {@code href}, {@code data-src} not {@code src}. */
    @Test public void anAttributeIsMatchedByItsWholeName() {
        assertEquals(Arrays.asList("style.css", "app.js"), refs(
                "<link hreflang=\"en\" href=\"style.css\" rel=\"stylesheet\">\n"
                        + "<script data-src=\"x\" src=\"app.js\"></script>"));
        assertEquals(Arrays.asList("app.js"), refs("<script\n  src = 'app.js'></script>"));
        assertEquals(Arrays.asList(), refs("<script data-src=\"x\"></script>"));
    }

    /** A tag in a comment, or written by a script, is not one the page loads, so its file need not exist. */
    @Test public void tagsInCommentsAndScriptsAreNotReferences() {
        assertEquals(Arrays.asList("app.js"), refs(
                "<!-- <script src=\"old.js\"></script> -->\n"
                        + "<script>document.write('<script src=\"later.js\"><\\/script>');</script>\n"
                        + "<script src=\"app.js\"></script>"));
    }

    /** The scripts and styles written inside a page are code it runs, so they are checked, at the page's own lines. */
    @Test public void inlineScriptsAndStylesAreChecked() {
        assertEquals(5, CardCheck.checkHtml(
                "<html>\n<body>\n<script>\nvar a = 1;\nvar s = 'open;\n</script>\n</body>"));
        assertEquals(4, CardCheck.checkHtml("<html><head>\n<style>\n.a { color: red; }\n}\n</style>\n</head></html>"));
        assertEquals(2, CardCheck.checkHtml(
                "<p>x</p>\n<script type=\"module\">import a from './a.js'; var s = \"open;</script>"));
        assertEquals(0, CardCheck.checkHtml("<script>\nvar re = /'/g;\n</script>\n<style>a { color: red; }</style>"));
    }

    /** A script with its own file does not run what is written inside it, and a data block is not code at all. */
    @Test public void inlineTextThatIsNotRunIsNotChecked() {
        assertEquals(0, CardCheck.checkHtml("<script src=\"app.js\">var s = 'open;</script>"));
        assertEquals(0, CardCheck.checkHtml("<script type=\"text/template\"><p>don't</p></script>"));
        assertEquals(0, CardCheck.checkHtml("<script type=application/json>{\"a\": [1, 2}</script>"));
        assertEquals(0, CardCheck.checkHtml("<style type=\"text/x-other\">{</style>"));
    }
}
