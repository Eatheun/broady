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
}
