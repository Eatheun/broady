package io.github.eatheun.broady.cards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import io.github.eatheun.broady.core.MapRules;
import io.github.eatheun.broady.core.NotifText;
import io.github.eatheun.broady.texts.Letters;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.TextFit;

/**
 * What is read while driving, the next turn and the trip, is 32 units in every curated layout on every screen, and shows
 * whole: a common instruction in its two lines, and of the trip as many parts as fit, always with the arrival time. At
 * the large text size, 1.2 times the normal one, a text is held back only as far as its box needs. The texts of Broady's
 * own in the same places are checked with all the others ({@link io.github.eatheun.broady.texts.TextRoomTest}).
 *
 * <p>The widths are those of Roboto Medium ({@link Letters}). Lines break at spaces, with as many words on a line as fit.
 */
public class SpeedPanelTextTest {
    /** The height of a line of size 1, and the part of it over the foot of the letters. */
    private static final float LINE = Letters.LINE, ABOVE = .9277f;

    static final float SIZE = 24, LARGE = 1.2f;

    private static final String TURN = "Turn right onto Example Street", TRIP = "12 min \u00b7 8.4 km \u00b7 ETA 09:12";
    private static final float TEXT = TurnBox.DRIVING;
    /** Every card a curated layout puts on these screens, and what is left of a drive card's map. */
    private static final int[][] SCREENS = {{1280, 720}, {1280, 672}, {1024, 600}, {1920, 1080}, {1920, 720}};

    @Test public void theSpeedCardShowsTheTripInDrivingSize() throws Exception {
        for (LayoutFile.Card c : curated("speed")) {
            float w = c.w - Dial.textX(c.w, c.h, 1) - 8;
            assertEquals(c.w + "x" + c.h, "12 min\n8.4 km\nETA 09:12", NotifText.tripLines(TRIP, t -> onLines(t, w, c.h - 24)));
            for (String part : TRIP.split(" \u00b7 ")) assertTrue(part + " in " + w, width(part, TEXT) <= w);
        }
    }

    @Test public void theDriveCardShowsTheArrivalTime() throws Exception {
        for (LayoutFile.Card c : curated("drive")) {
            String shown = tripOn(mapW(c.w, c.h));
            assertTrue(c.w + ": " + shown, shown.startsWith("12 min") && shown.endsWith("ETA 09:12"));
        }
        assertTrue("the least card", tripOn(mapW(518, 200)).endsWith("ETA 09:12"));
    }

    /** What of the trip a drive card's map shows in one line. */
    private static String tripOn(float mapW) {
        return NotifText.tripLine(TRIP, t -> {
            int rest = t.contains(NotifText.WIDE) ? t.indexOf(NotifText.WIDE) : t.length();
            return width(t.substring(0, rest), TEXT) + Letters.width(t.substring(rest), Letters.REGULAR, TEXT)
                    <= TurnBox.tripW(mapW);
        });
    }

    @Test public void theNextTurnIsInDrivingSizeAndWholeInEveryCuratedLayout() throws Exception {
        for (LayoutFile.Card c : curated("turn")) turnIsWhole(c.w + "x" + c.h, TurnBox.card(c.w, c.h));
        for (LayoutFile.Card c : curated("drive")) {
            turnIsWhole("on the map of " + c.w + "x" + c.h, TurnBox.onMap(mapW(c.w, c.h), c.h - 32));
        }
    }

    /** One of the ways to fill the box shows all of it, and all of the instruction when there is no distance. */
    private static void turnIsWhole(String where, TurnBox[] ways) {
        for (String far : new String[] {"300 m", "1.5 km", "in 300 m"}) {
            boolean whole = false;
            for (TurnBox b : ways) {
                whole |= width(far, TEXT) <= b.bigW && onLines(TURN, b.textW, b.under(TEXT * LINE));
            }
            assertTrue(where + " " + far, whole);
        }
        boolean alone = false;
        for (TurnBox b : ways) alone |= onLines(TURN, b.bigW, b.h);
        assertTrue(where + " with no distance", alone);
        for (TurnBox b : ways) inside(where, b);
    }

    /** What is in a box stays in it, one under or beside the other, for lines of Latin and of tall letters. */
    private static void inside(String where, TurnBox b) {
        assertTrue(where, b.side + b.plate < b.bigX && b.bigX + b.bigW <= b.w && b.textX + b.textW <= b.w);
        for (float line : new float[] {TEXT * LINE, TEXT * TALL, TurnBox.FAR * LINE}) {
            for (float text : new float[] {TEXT * LINE, b.under(line)}) {
                if (text > b.under(line)) continue;
                float[] y = b.tops(b.h, line, text);
                String what = where + ", a line of " + line + " over " + text;
                assertTrue(what + ": the plate", y[0] >= 0 && y[0] + b.plate <= b.h + 0.01f);
                assertTrue(what + ": the distance", y[1] >= 0 && y[1] + line <= y[2] + 0.01f);
                assertTrue(what + ": the instruction", y[2] + text <= b.h + 0.01f);
                assertTrue(what + ": it is under the plate", !b.over || y[0] + b.plate <= y[2] + 0.01f);
                assertTrue(what + ": the least height", y[3] <= b.h);
                float[] least = b.tops(y[3], line, text);
                assertTrue(what + ": in the least height", least[0] >= 0 && least[0] + b.plate <= y[3] + 0.01f
                        && least[2] + text <= y[3] + 0.01f);
            }
        }
    }

    /** A card at its least size keeps the whole instruction, in smaller text. */
    @Test public void theLeastCardsShowTheWholeInstruction() {
        for (TurnBox[] ways : new TurnBox[][] {TurnBox.card(264, 100), TurnBox.onMap(mapW(518, 200), 200 - 32)}) {
            TurnBox b = ways[ways.length - 1];
            String where = b.w + "x" + b.h;
            assertTrue(where, width("in 300 m", TEXT) <= b.bigW);
            assertTrue(where, onLines(TURN, TurnBox.OTHER, b.textW, b.under(TEXT * LINE)));
            for (TurnBox way : ways) inside(where, way);
        }
    }

    /** A line of size 1 in Android's font for Chinese, where each letter is one em wide. */
    private static final float TALL = Letters.TALL;

    /** Whatever the height of the box, a distance in tall letters is whole and leaves a whole line under it. */
    @Test public void aDistanceInTallLettersIsWholeOverTheInstruction() {
        for (float h = 100; h <= 200; h++) for (TurnBox b : TurnBox.card(264, h)) {
            assertTrue(h + ": the instruction is cut", b.under(TEXT * TALL) >= TurnBox.OTHER * TALL);
            inside(h + " high", b);
        }
    }

    /** Dock at 1024x600: a street of seven letters is too wide to stand beside the arrow, and whole under it. */
    @Test public void aStreetInTallLettersIsWholeUnderItsDistanceInDock() {
        TurnBox[] ways = TurnBox.onMap(mapW(572, 224), 224 - 32);
        TurnBox beside = ways[0], under = ways[1];
        assertTrue("beside the arrow", 7 * TEXT > beside.textW && 3 * TEXT <= beside.bigW);
        assertTrue("under it", 7 * TEXT <= under.textW && TEXT * TALL <= under.under(TEXT * TALL));
    }

    /** The box ends clear of the trip line under it when its texts leave the height for that. */
    @Test public void theTurnStaysClearOfTheTripWhereThereIsRoom() throws Exception {
        for (LayoutFile.Card c : curated("drive")) {
            float mapH = c.h - 32;
            TurnBox[] ways = TurnBox.onMap(mapW(c.w, c.h), mapH);
            for (TurnBox b : ways) {
                float text = Math.min(2 * TEXT * LINE, b.under(TEXT * LINE)), end = TurnBox.AT + b.tops(b.h, TEXT * LINE, text)[3];
                float spare = b.under(TEXT * LINE) - text, clear = TurnBox.tripY(mapH) - end;
                assertTrue(c.w + "x" + c.h + ": " + clear, clear >= (spare > 20 ? 5 : 2));
            }
        }
    }

    /** The trip's box holds a line of tall letters on every map, and ends over the strip for the provider's credit. */
    @Test public void theTripBoxHoldsALineOfTallLetters() {
        for (float h = 168; h <= 400; h++) {
            assertTrue("tall on " + h, TurnBox.tripH(h) >= TEXT * TALL);
            assertEquals("the strip under it", TurnBox.FOOT, h - TurnBox.tripY(h) - TurnBox.tripH(h), 0.001f);
        }
    }

    @Test public void theCarIsClearOfTheTurnAndTheTripOnTheCardsMap() throws Exception {
        for (LayoutFile.Card c : curated("drive")) carIsClear(mapW(c.w, c.h), c.h - 32);
        carIsClear(mapW(518, 200), 200 - 32);
        carIsClear(518 - 32, 200 - 32);
    }

    private static void carIsClear(float w, float h) {
        float r = MapRules.CAR_RADIUS;
        for (boolean turn : new boolean[] {false, true}) {
            float[] car = TurnBox.car(w, h, turn);
            String where = w + "x" + h + ": " + car[0] + ", " + car[1];
            assertTrue(where, car[0] - r >= 0 && car[0] + r <= w && car[1] - r >= 0 && car[1] + r <= TurnBox.tripY(h));
            if (!turn) continue;
            for (TurnBox b : TurnBox.onMap(w, h)) {
                assertTrue(where + " is under the turn", car[0] - r >= TurnBox.AT + b.w);
                assertTrue(where + ": the turn is over the trip", TurnBox.AT + b.h <= TurnBox.tripY(h));
            }
        }
    }

    @Test public void aTurnIsHeldBackAtTheLargeSizeOnlyAsFarAsNeeded() {
        TurnBox b = TurnBox.card(290, 147)[1];
        float room = b.under(TEXT * LARGE * LINE);
        assertEquals("a distance", TEXT * LARGE, TextFit.size(TEXT, LARGE, s -> onLines("300 m", s, b.bigW, b.plate)), 0);
        float size = TextFit.size(TEXT, LARGE, s -> onLines(TURN, s, b.textW, room));
        assertTrue("held back to " + size, size > TEXT && size < TEXT * LARGE);
        assertEquals("never under normal", TEXT,
                TextFit.size(TEXT, LARGE, s -> onLines(TURN + " " + TURN, s, b.textW, room)), 0);
    }

    /**
     * On a low map the distance has 42 units of height, which hold a line of up to 35.9 units in whole pixels, one of the
     * quarter steps down from 38.4. Each new distance is measured to find it, but not at every size on the way.
     */
    @Test public void aNewDistanceIsNotMeasuredSizeBySize() {
        for (String far : new String[] {"300 m", "250 m", "1.5 km", "in 300 m"}) {
            int[] measured = {0};
            assertEquals(far, 35.9f, TextFit.size(TEXT, LARGE, s -> {
                measured[0]++;
                return onLines(far, s, 210, 42);
            }), 0.001f);
            assertTrue(far + " was measured " + measured[0] + " times", measured[0] <= 6);
        }
    }

    /** Solid at 1280x720: at the large text size this title is held back, and the artist, which would fit, with it. */
    @Test public void anArtistIsNeverLargerThanTheTitleOverIt() {
        String title = "Long Drive Home", artist = "The Example Band";
        float w = 191;
        for (String[] track : new String[][] {{title, "Short"}, {"Short", title + artist}, {title, artist}, {"A", "B"}}) {
            float[] size = TextFit.titled(SIZE, LARGE, s -> width(track[0], s) <= w, s -> width(track[1], s) <= w);
            assertTrue(track[0] + " at " + size[0] + " over " + track[1] + " at " + size[1], size[0] >= size[1]);
            assertTrue("under normal", size[1] >= SIZE);
        }
        float[] both = TextFit.titled(SIZE, LARGE, s -> width(title, s) <= w, s -> true);
        assertTrue("the title is held back to " + both[0], both[0] < SIZE * LARGE);
        assertEquals("the artist is as large as the title", both[0], both[1], 0);
        assertEquals("a short title is not held back by the artist", SIZE * LARGE,
                TextFit.titled(SIZE, LARGE, s -> true, s -> false)[0], 0);
    }

    /** Whatever the room, the size is the largest quarter step that fits, or the normal one. */
    @Test public void theLargeSizeIsHeldBackToTheFirstStepThatFits() {
        for (float room = 30; room <= 40; room += 0.1f) {
            float most = room;
            float size = TextFit.size(TEXT, LARGE, s -> s <= most);
            String where = size + " in " + room;
            assertEquals(where + ": a step", 0, size == TEXT ? 0 : (TEXT * LARGE - size) % 0.25f, 0);
            assertTrue(where + ": fits", size <= most || size == TEXT);
            assertTrue(where + ": the next step fits too", size == TEXT * LARGE || size + 0.25f > most);
        }
    }

    /** The cards of this name in the curated layouts, on every screen. */
    private static List<LayoutFile.Card> curated(String id) throws Exception {
        List<LayoutFile.Card> out = new ArrayList<LayoutFile.Card>();
        for (String layout : new String[] {"solid", "dock", "column"}) {
            String text = new String(Files.readAllBytes(Paths.get("res/raw/" + layout + ".json")), StandardCharsets.UTF_8);
            for (int[] s : SCREENS) {
                for (LayoutFile.Card c : LayoutFile.read(text, s[0], s[1], 1, LayoutFile.CARDS).cards()) {
                    if (id.equals(c.id)) out.add(c);
                }
            }
        }
        assertTrue("no curated layout has " + id, out.size() >= SCREENS.length);
        return out;
    }

    /** The width of the map on a drive card, with the speedometer shown. */
    private static float mapW(float w, float h) {
        return w - 48 - Dial.onDriveCard(w, h);
    }

    /** Whether a text of driving size, its own line breaks kept, fits a box of this size. */
    private static boolean onLines(String text, float width, float height) {
        return onLines(text, TEXT, width, height);
    }

    private static boolean onLines(String text, float size, float width, float height) {
        int n = 0;
        for (String line : text.split("\n")) n += wrap(line, width * SIZE / size).size();
        // Android rounds what a line has over its letters' foot, and what it has under it, to whole pixels.
        return n * (Math.round(size * ABOVE) + Math.round(size * (LINE - ABOVE))) <= height;
    }

    /** The lines a text breaks into at spaces. A word wider than the box fails the test. */
    private static List<String> wrap(String text, float width) {
        List<String> lines = new ArrayList<String>();
        String line = "";
        for (String word : text.split(" ")) {
            assertTrue("\"" + word + "\" is wider than the box", width(word) <= width);
            String longer = line.isEmpty() ? word : line + " " + word;
            if (width(longer) <= width) {
                line = longer;
            } else {
                lines.add(line);
                line = word;
            }
        }
        lines.add(line);
        return lines;
    }

    private static float width(String s, float size) {
        return width(s) * size / SIZE;
    }

    /** The width of a text of 24 units in Roboto Medium, in design units. */
    static float width(String s) {
        return Letters.width(s, Letters.MEDIUM, SIZE);
    }
}
