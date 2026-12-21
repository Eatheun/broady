package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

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
        // After ++ a slash is a division; the check reads it as one when no expression closes on that line.
        assertEquals(0, CardCheck.checkJs("i++ / 2;\nvar s = \"x\";"));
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
        assertEquals(2, CardCheck.checkFile("index.html", "<div>\n</span>"));
        assertEquals(0, CardCheck.checkFile("logo.png", "\u0000\u0001"));
    }

    @Test public void findsOnlyLocalReferences() {
        String html = "<script src=\"app.js\"></script>\n"
                + "<link rel=\"stylesheet\" href=\"style.css\">\n"
                + "<script src=\"https://example.com/x.js\"></script>\n"
                + "<script src=\"../escape.js\"></script>\n"
                + "<link href='data:text/css,body{}'>\n"
                + "<script src=\"app.js\"></script>";
        assertEquals(Arrays.asList("app.js", "style.css"), CardCheck.localRefs(html));
    }

    /** A query or fragment names no part of the file: {@code app.js?v=2} is the file {@code app.js}. */
    @Test public void aReferenceIsTheFileWithoutItsQuery() {
        assertEquals(Arrays.asList("app.js", "style.css"), CardCheck.localRefs(
                "<script src=\"app.js?v=2\"></script><link rel=\"stylesheet\" href=\"style.css#x\">"));
    }

    /** As in HTML, a {@code <} before a space or a digit is text, not a tag. */
    @Test public void aLessThanSignInTextIsNotATag() {
        assertEquals(0, CardCheck.checkHtml("<html><body>\n<p>Speed < 50</p>\n<p>3 <4</p>\n</body></html>"));
        assertEquals(0, CardCheck.checkHtml("<p>1 < 2 > 0</p>"));
        assertEquals(3, CardCheck.checkHtml("<div>\n<p>Speed < 50</p>\n</span>"));
        assertEquals(Arrays.asList("app.js"), CardCheck.localRefs(
                "<p>a < b</p><script src=\"app.js\"></script>"));
    }

    /** An attribute is matched by its whole name: {@code hreflang} is not {@code href}, {@code data-src} not {@code src}. */
    @Test public void anAttributeIsMatchedByItsWholeName() {
        assertEquals(Arrays.asList("style.css", "app.js"), CardCheck.localRefs(
                "<link hreflang=\"en\" href=\"style.css\" rel=\"stylesheet\">\n"
                        + "<script data-src=\"x\" src=\"app.js\"></script>"));
        assertEquals(Arrays.asList("app.js"), CardCheck.localRefs("<script\n  src = 'app.js'></script>"));
        assertEquals(Arrays.asList(), CardCheck.localRefs("<script data-src=\"x\"></script>"));
    }

    /** A tag in a comment, or written by a script, is not one the page loads, so its file need not exist. */
    @Test public void tagsInCommentsAndScriptsAreNotReferences() {
        assertEquals(Arrays.asList("app.js"), CardCheck.localRefs(
                "<!-- <script src=\"old.js\"></script> -->\n"
                        + "<script>document.write('<script src=\"later.js\"><\\/script>');</script>\n"
                        + "<script src=\"app.js\"></script>"));
    }
}
