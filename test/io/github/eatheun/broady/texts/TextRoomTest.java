package io.github.eatheun.broady.texts;

import static io.github.eatheun.broady.texts.Letters.BOLD;
import static io.github.eatheun.broady.texts.Letters.MEDIUM;
import static io.github.eatheun.broady.texts.Letters.REGULAR;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

import org.junit.Test;

import io.github.eatheun.broady.SettingsRoom;
import io.github.eatheun.broady.cards.PlayerRoom;
import io.github.eatheun.broady.cards.RouteRoom;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.TextFit;

/**
 * Every text of Broady's own that has a room of a fixed size fits it whole: in every language, those of the language
 * files too, on every screen, in the three layouts the app has and at both text sizes. A longer one would end in an
 * ellipsis, so it needs shorter words. The rooms, the sizes and the fonts are read from the layout code itself
 * ({@link LayoutCode}), but the rooms on the speed, drive and player cards come from the rules those cards use.
 * The widths are those of the letters in Android's own fonts ({@link Letters}).
 *
 * <p>Nothing is drawn here: this says that a text fits the room the code asks for. The words that find a place in the
 * code are in this class, so a layout that is only written in another way can fail this test. Look at it beside the
 * layout then, and correct the words.
 *
 * <p>At the large text size most texts are held back as far as they need, but never under the normal size
 * ({@link TextFit}); those the app puts on the screen without that have to fit at the large size too. A text that wraps
 * has to fit its box with all its lines. {@link #ELSEWHERE} names the texts with no such room, each with the reason.
 */
public class TextRoomTest {
    private static final float LARGE = LayoutCode.of("Choices").with("\"large\".equals(textSize(c))", true)
            .value("static float textScale(Context c) { return ");
    /** The screens, in pixels at a density of 1. */
    private static final int[][] SCREENS = {{1280, 720}, {1024, 600}, {1280, 672}, {1920, 1080}, {1920, 720}};
    private static final String[] LAYOUTS = {"solid", "dock", "column"};
    /** The size of the text in every part of the kit but its titles. */
    private static final float TEXT = 24;
    /** The least width and height of what a finger taps. */
    private static final float TOUCH = 76;

    private static final String[] CONDITIONS = {"weather_allow_location", "weather_clear", "weather_cloudy",
        "weather_drizzle", "weather_fog", "weather_none", "weather_partly", "weather_rain", "weather_rain_heavy",
        "weather_rain_light", "weather_rain_moderate", "weather_snow", "weather_thunder", "weather_waiting_gps"};
    /** What the speed card and the drive card show when the navigation app has written nothing. */
    private static final String[] ROUTE = {"nav_active_short", "nav_off_short", "nav_need_notif_short"};
    private static final String[] GAMES = {"match3", "breakout", "tubes"};

    /** The texts without a fixed room in the app's own layouts, by the reason; a * ends the beginning of a name. */
    private static final Map<String, String> ELSEWHERE = new LinkedHashMap<String, String>();
    static {
        ELSEWHERE.put("only read aloud", "nav_home nav_maps nav_music nav_apps nav_settings cd_* media_allow_notif "
                + "media_tap_to_show nav_active_footer nav_off_footer nav_need_notif shortcut_n volume brightness action_next");
        ELSEWHERE.put("in a question or a message, which breaks onto more lines", "toast_* homeswitch_* card_approve_title "
                + "card_approve_needs card_approve_internet card_approve_data_warning card_sys_warn_* card_perm_* "
                + "card_broken card_broken_hidden card_too_big card_too_big_hidden card_stopped lang_remove_ask");
        ELSEWHERE.put("in the unit report, which is copied and not shown", "report_* value_*");
        ELSEWHERE.put("arcade_carry stands in for one that is too long", "arcade_carry_score arcade_carry_pours");
        ELSEWHERE.put("the same in every language", "app_name");
    }

    /** What did not fit, by language and text, where it lacks most, and how much that is. */
    private final Map<String, String> wrong = new TreeMap<String, String>();
    private final Map<String, Float> lacks = new TreeMap<String, Float>();
    private final Set<String> checked = new TreeSet<String>();

    /** What is being checked: the file, its texts beside the English ones, the text size and the screen. */
    private String file, where;
    private Map<String, String> texts, english;
    /** What the languages call themselves. */
    private final Set<String> names = new TreeSet<String>();
    private float scale;

    /** A new text is checked too, or named here with the reason it cannot be. */
    @Test public void everyTextFitsItsRoom() throws Exception {
        everywhere();
        assertTrue("These texts need shorter words:\n" + String.join("\n", wrong.values()), wrong.isEmpty());

        Set<String> left = new TreeSet<String>(english.keySet());
        for (String names : ELSEWHERE.values()) {
            for (String name : names.split(" ")) {
                Set<String> named = new TreeSet<String>(english.keySet());
                named.removeIf(k -> name.endsWith("*") ? !k.startsWith(name.substring(0, name.length() - 1)) : !k.equals(name));
                assertTrue("there is no text " + name, !named.isEmpty());
                left.removeAll(named);
                named.retainAll(checked);
                assertTrue("checked, and named as one that cannot be: " + named, named.isEmpty());
            }
        }
        left.removeAll(checked);
        assertTrue("neither checked nor named with a reason: " + left, left.isEmpty());
    }

    /** A text that is too long is found, whatever file it is in, and said with the room it has. */
    @Test public void aTextTooLongForItsRoomIsFound() throws Exception {
        english = texts = Texts.all().get(Texts.ENGLISH);
        file = "languages/xx.properties";
        where = "any screen";
        scale = 1;
        texts.put("toggle_on", "Eingeschaltet");
        line(100, "toggle_on", "toggle_off");
        assertEquals(1, wrong.size());
        String said = wrong.values().iterator().next();
        assertTrue(said, said.startsWith("languages/xx.properties toggle_on \"Eingeschaltet\" is "));
    }

    private void everywhere() throws Exception {
        Map<String, Map<String, String>> all = Texts.all();
        english = all.get(Texts.ENGLISH);
        for (Map<String, String> one : all.values()) names.add(one.get("language_name"));
        for (String f : all.keySet()) {
            file = f;
            texts = all.get(f);
            for (float s : new float[] {1, LARGE}) {
                scale = s;
                onAnyScreen();
                for (int[] screen : SCREENS) {
                    for (String layout : LAYOUTS) on(layout, screen[0], screen[1]);
                }
            }
        }
    }

    // ---------- the screens ----------

    /** What has the same room on every screen. */
    private void onAnyScreen() {
        where = "any screen";
        firstRun();
        LayoutCode clock = LayoutCode.of("ClockCard");
        held(clock, "city = Stage.add(this, ", "w.city : getContext().getString(R.string.weather_city), ", "weather_city");
        held(clock, "cond = Stage.add(this, ", "Words.textIn(cond, condText(getContext()), ", CONDITIONS);
        // A shell down the side has no room for the conditions and leaves them out.
        held(LayoutCode.of("Shell"), "cond = Stage.add(this, ", "Words.textIn(cond, ClockCard.condText(c), ", CONDITIONS);
        for (String id : new String[] {"speed", "drive", "media", "shortcuts"}) {
            where = "the least " + id + " card";
            card(id, LayoutFile.min(id)[0], LayoutFile.min(id)[1]);
        }
        where = "a custom card as large as the least media card";
        float[] size = LayoutFile.min("media");
        LayoutCode custom = LayoutCode.of("CustomCard").with("width", size[0]).with("height", size[1]);
        custom = custom.with("w", custom.value("float w = ")).with("h", custom.value("Math.max(1f, width - 40), h = "));
        held(custom, "note = ", "Words.textIn(note, activity.getString(R.string.card_denied, loaded.card.title), ",
                "card_denied");
    }

    private void on(String layout, int width, int height) throws Exception {
        where = layout + " at " + width + "x" + height;
        float px = LayoutFile.scale(width, height, 1), w = width / px, h = height / px;
        LayoutFile f = LayoutFile.read(read("res/raw/" + layout + ".json"), width, height, px, LayoutFile.CARDS);
        assertNull(where + ": " + f.error, f.error);
        for (LayoutFile.Card c : f.cards()) card(c.id, c.w, c.h);

        LayoutCode home = LayoutCode.of("HomeActivity").with("grid", true).with("Stage.screenW", w).with("Stage.screenH", h)
                .with("s", LayoutCode.of("Stage").with("screenW", w).with("screenH", h).eval("scale()"))
                .with("wide", !LayoutFile.START.equals(f.shell.id)).with("f.shellDepth()", f.shellDepth())
                .with("Look.theme(this).contentEdge", 0);
        home = home.with("far", home.value("; far = "));
        float stageW = home.name("stageW"), far = home.name("far"), edge = home.name("contentEdge");
        languageStep(w, h);
        settings(f.area.w - 2 * LayoutFile.GAP);
        apps(LayoutCode.of("AppsScreen").with("w", stageW).with("edge", edge).with("far", far));
        arcade(f.area.w, f.area.h, w);
        popups(w);
    }

    private static String read(String file) throws Exception {
        return new String(Files.readAllBytes(Paths.get(file)), StandardCharsets.UTF_8);
    }

    /** A card of Home; the speed and drive cards with the speedometer, which leaves their texts the least room. */
    private void card(String id, float w, float h) {
        if (id.equals("speed")) {
            float[] route = RouteRoom.route(w, h, scale), hint = RouteRoom.hint(w, h, scale);
            for (String key : ROUTE) fit(key, MEDIUM, TEXT, route[0], route[1], true);
            fit("nav_hint", REGULAR, TEXT, hint[0], hint[1], true);
        } else if (id.equals("drive")) {
            float[] foot = RouteRoom.foot(w, h);
            for (String key : ROUTE) fit(key, MEDIUM, TEXT, foot[0], foot[1], true);
        } else if (id.equals("media")) {
            media(w, h);
        } else if (id.equals("shortcuts")) {
            LayoutCode c = LayoutCode.of("ShortcutsCard").with("w", w);
            held(c, "title = Stage.add(head, ", "Words.textIn(title, c.getString(R.string.shortcuts_title), ", "shortcuts_title",
                    "shortcuts_choose");
            held(c, "labels[i] = Stage.add(cell, ", "Words.textIn(labels[i], label, ", "shortcut_add");
        }
    }

    /** The texts of the player card, beside a like button, which leaves some of them the least room. */
    private void media(float w, float h) {
        float room = PlayerRoom.text(w, h, scale);
        for (String key : new String[] {"media_player", "media_nothing_playing", "media_now_playing", "media_paused",
            "media_tap_to_show_short", "media_tap_to_open"}) fit(key, REGULAR, TEXT, room, 0, true);
        for (String key : new String[] {"media_allow_notif_short", "media_no_music", "media_playing", "media_music"}) {
            fit(key, MEDIUM, TEXT, room, 0, true);
        }
        fit("media_music", REGULAR, TEXT, PlayerRoom.name(w, h, scale), 0, true);
    }

    private void miniPlayer(float w) {
        LayoutCode c = LayoutCode.of("MiniPlayer").with("w", w);
        String both = "Words.titled(title, m.has() ? MediaCard.track(c, m, app) : c.getString(R.string.media_nothing_playing), "
                + "artist, a != null ? a : m.has() ? \"\" : c.getString(R.string.media_tap_to_open), ";
        held(c, "title = Stage.add(this, ", both, "media_nothing_playing", "media_playing", "media_music");
        held(c, "artist = Stage.add(this, ", both, "media_tap_to_open");
    }

    private void firstRun() {
        LayoutCode c = LayoutCode.of("FirstRunCard");
        String button = "TextView b = Stage.add(parent, ";
        held(c, "TextView title = Stage.add(card, ", "Words.textIn(title, a.getString(R.string.firstrun_title), ", "firstrun_title");
        held(c, "TextView t = Stage.add(row, ", "Words.textIn(t, a.getString(TITLES[i]), ", keys(c, "TITLES = {"));
        held(c, button, "Words.textIn(b, getContext().getString(given ? GIVEN[i] : ASK[i]), ", keys(c, "ASK = {"));
        held(c, button, "Words.textIn(b, getContext().getString(given ? GIVEN[i] : ASK[i]), ", keys(c, "GIVEN = {"));
        held(c, button, "Words.textIn(done, a.getString(R.string.action_done), ", "action_done");
    }

    /** The names of the texts in a list of the source. */
    private static String[] keys(LayoutCode c, String list) {
        String[] keys = c.args(list).toArray(new String[0]);
        for (int i = 0; i < keys.length; i++) keys[i] = keys[i].replace("R.string.", "");
        return keys;
    }

    /** The pages of Settings, with cards {@code w} units wide. They scroll, so a line may break as often as it needs. */
    private void settings(float w) {
        LayoutCode first = LayoutCode.of("EverydayPage");
        float side = card(w, first);
        for (String row : new String[] {"theme", "textsize", "speedo"}) {
            choices(side, "settings_" + row + "_title", first.args("row(R.string.settings_" + row + "_title).end(choice("));
        }
        for (String row : new String[] {"contrast", "motion"}) row(side, SWITCH, "settings_" + row + "_title", null);
        opens(side, 0, "settings_lang_title", null, "lang_follow", "language_name");
        opens(side, 0, "settings_permissions_title", null, "status_allowed", "action_open");
        for (String layout : LAYOUTS) {
            opens(side, text(layout.substring(0, 1).toUpperCase(Locale.ROOT) + layout.substring(1), scale), "settings_layout_title", null);
        }
        LayoutCode picker = LayoutCode.of("PalettePicker").with("w", w), tile = LayoutCode.of("Tile"), swatch = LayoutCode.of("Swatch");
        String[] palettes = keys(picker, "TITLES = {");
        opens(w, 3 * swatch.name("SIZE") - 2 * swatch.name("OVER") + 12, "settings_colours_title", null, palettes);
        // The chosen tile has a tick beside its name, which goes out to the edge of the picture for a long one.
        float tileW = picker.value("float tileW = "), air = tile.name(tileW < tile.name("NARROW") ? "LEAST_SIDE" : "SIDE");
        line(tileW - air - tile.name("INSIDE") - tile.name("GAP") - LayoutCode.of("TickMark").name("SIZE"), palettes);
        opens(w, 0, "settings_advanced_title", "settings_advanced_desc", "toggle_on", "toggle_off");

        LayoutCode grants = LayoutCode.of("PermissionsPage");
        String[] titles = keys(grants, "TITLES = {"), lines = keys(grants, "LINES = {");
        boolean tight = new SettingsRoom(w, 0).tight();
        for (int i = 0; i < titles.length; i++) {
            row(w, faint(i == 0 ? "status_active" : "status_allowed", tight), titles[i], lines[i]);
            row(w, plain(i == 0 ? "action_make_default" : "action_allow"), titles[i], lines[i]);
        }
        row(w, plain("action_open"), "settings_android_title", "settings_android_desc");

        for (String row : new String[] {"custom_cards", "arcade", "devmode"}) {
            row(w, SWITCH, "settings_" + row + "_title", "settings_" + row + "_desc");
        }
        row(w, plain("action_open"), "settings_usb_title", "settings_usb_desc");
        row(w, plain("toggle_on"), "settings_usb_title", "settings_usb_warning");
        row(w, plain("action_copy"), "settings_report_title", "settings_report_desc");
        choices(w, "settings_menu_pos_title", LayoutCode.of("LayoutPage").args("row(R.string.settings_menu_pos_title).end(choice("));

        languages(card(w, LayoutCode.of("LanguagePage")));

        title(w, 16 + Letters.width("Broady 10.10.10", REGULAR, TEXT * scale), "settings_title");
        title(w, plain("action_go_back"), "settings_permissions_title", "settings_layout_title", "settings_colours_title",
                "settings_lang_title");
        title(w, plain("action_go_back") + SWITCH, "settings_advanced_title");
    }

    /** The rows of the languages, each by its own name, with all that can stand under the names and at the ends. */
    private void languages(float card) {
        float remove = TOUCH + LayoutCode.of("Row").name("GAP"), used = 26 + 8 + quiet("lang_in_use");
        row(card, plain("action_use"), "lang_follow", "language_name");
        row(card, used, "lang_follow", "language_name");
        for (float end : new float[] {plain("action_download"), remove + plain("action_use"), remove + used, quiet("lang_chosen")}) {
            names(card - air() - end);
        }
        for (float end : new float[] {plain("action_try_again"), remove + plain("action_update"), quiet("lang_chosen")}) {
            names(card - air() - end);
            for (String under : new String[] {"lang_failed", "lang_update", "lang_loading"}) {
                fit(under, REGULAR, TEXT, card - air() - end, 1000, true);
            }
        }
    }

    /** The names of all languages in one line, whichever this one is. */
    private void names(float room) {
        for (String name : names) fit("language_name", name, MEDIUM, TEXT, room, 0, true);
    }

    /** How wide a quiet word at the end of a row is. */
    private float quiet(String key) {
        checked.add(key);
        return Letters.width(texts.get(key), REGULAR, TEXT * scale);
    }

    /** The first start's language step on a screen {@code w} by {@code h} units large. */
    private void languageStep(float w, float h) {
        LayoutCode room = LayoutCode.of("LanguageStepRoom").with("w", w).with("h", h).with("languages", 12)
                .with("NEXT_H", TOUCH).with("NEXT_W", 120);
        LayoutCode tile = LayoutCode.of("NameTile");
        names(room.name("tileW") - 2 * tile.name("SIDE") - tile.name("GAP") - LayoutCode.of("TickMark").name("SIZE"));
        float words = room.value("float words(float w) { return ");
        float high = TOUCH + 2 * room.name("WORDS_OVER");
        for (String key : new String[] {"lang_loading", "lang_later"}) fit(key, REGULAR, TEXT, words, high, false);
    }

    /** How wide a switch is in the kit. */
    private static final float SWITCH = LayoutCode.of("Switch").name("WIDTH");

    /** How wide a card of a page {@code w} units wide is, where two stand side by side if there is room for them. */
    private static float card(float w, LayoutCode page) {
        return new SettingsRoom(w, 0).two((int) page.name("CARD")) ? (w - SettingsRoom.GAP) / 2 : w;
    }

    /** Titles before something {@code end} units wide at the end of the title row. */
    private void title(float w, float end, String... keys) {
        for (String key : keys) fit(key, MEDIUM, 40, w - 8 - 24 - end, 0, true);
    }

    /** The air at the two sides of a row, and before what stands at its end. */
    private static float air() {
        LayoutCode row = LayoutCode.of("Row");
        return 2 * row.name("SIDE") + row.name("GAP");
    }

    /** A row of a card: a title, and a line under it or null, before something {@code end} units wide. */
    private void row(float card, float end, String title, String under) {
        line(card - air() - end, title);
        if (under != null) fit(under, REGULAR, TEXT, card - air() - end, 1000, true);
    }

    /** A row that opens something: what is there now, after a picture this wide, or none of the keys and all of that. */
    private void opens(float card, float before, String title, String under, String... now) {
        float arrow = 28 + 12 - 8;
        if (now.length == 0) row(card, before + arrow, title, under);
        for (String key : now) {
            row(card, before + Letters.width(shown(texts, key), REGULAR, TEXT * scale) + arrow, title, under);
            checked.add(key);
        }
    }

    /** A row with a joined bar, which gives way to the title. {@code args} are those of its call in the source. */
    private void choices(float card, String title, List<String> args) {
        String[] keys = args.stream().filter(a -> a.startsWith("R.string.")).map(a -> a.substring(9)).toArray(String[]::new);
        assertTrue(title + " has no options", keys.length > 1);
        float bar = 2 * LayoutCode.of("Choice").name("INSIDE");
        for (String key : keys) bar += option(key);
        float room = card - air() - Letters.width(shown(texts, title), MEDIUM, TEXT);
        choice(Math.min(bar, room), keys);
        line(card - air() - Math.min(bar, room), title);
    }

    /** How wide a button of the kit is, which is never less than a finger needs. */
    private float plain(String key) {
        checked.add(key);
        return Math.max(TOUCH, text(texts.get(key), scale) + sides(false));
    }

    private float faint(String key, boolean tight) {
        LayoutCode c = button(FAINT).with("tight", tight);
        checked.add(key);
        return Math.max(TOUCH, text(texts.get(key), scale) + c.value("private int before() { return style.px(")
                + c.value("return kind == Kind.FAINT ? style.px(") + c.value("private int iconSize() { return style.px(")
                + c.value("? 0 : iconSize() + style.px("));
    }

    private void apps(LayoutCode c) {
        // The Manage button is as wide as its label needs, up to a limit; the title and the search field make way.
        List<String> manage = c.args("TextView aturText = Words.text(");
        int weight = weight(manage.get(2));
        float size = c.eval(manage.get(1));
        c = c.with("Words.width(aturText)", Letters.width(texts.get("apps_manage"), weight, size * scale));
        c.has("aturText.setText(c.getString(R.string.apps_manage))");
        fit("apps_manage", weight, size, c.eval(c.args("Stage.add(atur, aturText, ").get(2)), 0, false);
        put(c, "TextView title = Stage.add(this, ", "title.setText(c.getString(R.string.apps_title))", "apps_title");
        put(c, "TextView t = Stage.add(tabBar, ", "t.setText(tabNames[i])", "tab_all", "tab_nav", "tab_media", "tab_system");

        List<String> edges = c.args("search.setPaddingRelative(");
        float hint = c.eval(c.args("Stage.add(box, search, ").get(2)) - units(c, edges.get(0)) - units(c, edges.get(2));
        for (String key : new String[] {"apps_search_hint", "apps_search_parked"}) {
            fit(key, weight(c.args("search.setTypeface(").get(0)),
                    c.value("search.setTextSize(TypedValue.COMPLEX_UNIT_PX, Env.pxf("), hint, 0, false);
        }
        // It is as wide as the list it stands in.
        List<String> empty = c.args("empty = Words.text(");
        c.has("empty.setText(c.getString(R.string.apps_empty))");
        fit("apps_empty", weight(empty.get(2)), c.eval(empty.get(1)),
                c.eval(c.args("FrameLayout list = Stage.add(this, new FrameLayout(c), ").get(2)), 0, false);
        held(LayoutCode.of("AppGrid").with("pageWidth", c.eval(c.args("new AppGrid(c, ").get(0))), "TextView t = Stage.add(f, ",
                "Words.textIn(t, a.label, ", "nav_arcade");
        miniPlayer(c.eval(c.args("new MiniPlayer(c, ").get(0)));
    }

    /** The units in a length the code turns into pixels. */
    private static float units(LayoutCode c, String pixels) {
        assertTrue("not in units: " + pixels, pixels.startsWith("Env.px(") && pixels.endsWith(")"));
        return c.eval(pixels.substring("Env.px(".length(), pixels.length() - 1));
    }

    /** The arcade on {@code w} by {@code h} units beside the shell of a screen {@code screenW} wide. */
    private void arcade(float w, float h, float screenW) {
        LayoutCode list = LayoutCode.of("GameList").with("w", w);
        put(list, "TextView title = Stage.add(this, ", "title.setText(c.getString(R.string.nav_arcade))", "nav_arcade");
        miniPlayer(list.eval(list.args("Stage.add(this, new MiniPlayer(c, ").get(0)));
        list = list.with("w", list.name("cardW"));
        held(list, "Words.textIn(Stage.add(card, ", "24, y + 48, room, 32), c.getString(e.line), ", of(GAMES, "_line"));
        held(list, "TextView last = Stage.add(card, ", "Words.textIn(last, said, ", "arcade_best", "arcade_solved", "arcade_carry");
        name(list, "name(Stage.add(card, Words.text(", list.args("24, y, room, 42), e, "));

        LayoutCode host = LayoutCode.of("ArcadeHost").with("w", w).with("h", h)
                .with("side", LayoutCode.of("GamePanel").with("Stage.screenW", screenW).eval("width()"));
        panel(LayoutCode.of("GamePanel").with("w", host.name("side")).with("h", host.name("tall")));

        LayoutCode view = LayoutCode.of("GameView"), wall = LayoutCode.of("BreakoutView").with("w", host.name("wide"));
        drawn(view, "pen.text(c, getContext().getString(title), ", "breakout_over", "tubes_done");
        drawn(view, "pen.text(c, getContext().getString(next), ", "arcade_again");
        drawn(wall, "pen.text(c, getContext().getString(R.string.breakout_slide), ", "breakout_slide");
    }

    private static String[] of(String[] games, String text) {
        String[] keys = games.clone();
        for (int i = 0; i < keys.length; i++) keys[i] += text;
        return keys;
    }

    /** The names of the games at a size and in a room, or at the smaller size a long one gets where it has little room. */
    private void name(LayoutCode c, String font, List<String> sizeAndRoom) {
        int weight = weight(c.args(font).get(2));
        float size = c.eval(sizeAndRoom.get(0)), room = c.eval(sizeAndRoom.get(1));
        for (String key : of(GAMES, "_name")) {
            boolean fits = Letters.width(shown(texts, key), weight, size) <= room;
            fit(key, weight, fits ? size : LayoutCode.of("GameList").value(" ? size : "), room, 0, true);
        }
    }

    /** The panel beside a game. */
    private void panel(LayoutCode c) {
        c = c.with("y", c.value("float size = thin ? 32 : 40, y = "));
        name(c, "name = Stage.add(this, Words.text(", c.args("GameList.name(name, e, "));

        // The line on how to play is left out where it does not fit; it has to fit wherever the English one does.
        List<String> how = c.args("if (fits) Words.textIn(how, c.getString(e.how), ");
        c = c.with("space", c.value("float space = "));
        int weight = weight(c.args("how = Words.text(").get(2));
        for (String key : of(GAMES, "_how")) {
            float size = c.eval(how.get(0)), w = c.eval(how.get(1)), h = c.eval(how.get(2));
            if (h > 0 && fits(shown(english, key), weight, w, h).test(size)) fit(key, weight, size, w, h, true);
            checked.add(key);
        }
        held(c, "; Words.textIn(Stage.add(numbers, ", "c.getString(e.value), ", "arcade_score", "arcade_pours");
        held(c, "best = Stage.add(numbers, ", "Words.textIn(best, getContext().getString(entry.record, scores.number(record())), ",
                "arcade_best", "arcade_solved");

        String button = "TextView b = Stage.add(this, ", label = "Words.textIn(b, getContext().getString(label), ";
        boolean thin = c.name("thin") != 0;
        float whole = c.eval(c.args("button(R.string.arcade_all, 0, buttons + BUTTON + GAP, ").get(0));
        held(c.with("w", whole), button, label, "arcade_all");
        String fresh = "button(thin && own > 0 ? R.string.arcade_new_short : R.string.arcade_new, own, buttons, ";
        held(c.with("w", c.with("own", 0).value(fresh)), button, label, "arcade_new");
        float own = c.with("game.action()", 1).value("float own = ");
        held(c.with("w", own), button, label, "arcade_undo");
        held(c.with("w", c.with("own", own + c.value("own += ")).value(fresh)), button, label,
                thin ? "arcade_new_short" : "arcade_new");
        if (!thin) {
            held(c.with("all", LayoutCode.of("BreakoutRules").name("BALLS")), "if (!thin) { Words.textIn(Stage.add(numbers, ",
                    "32), c.getString(R.string.arcade_balls), ", "arcade_balls");
        }
    }

    /** What opens over a screen {@code w} wide. */
    private void popups(float w) {
        LayoutCode apps = LayoutCode.of("AppsScreen");
        float list = popup("Popup", w), question = popup("Question", w), row = 2 * LayoutCode.of("Row").name("SIDE");
        float menu = apps.value("new Popup(c, Theme.style, a.label).wide(");
        line(menu - row, "menu_add_shortcut", "menu_app_info", "menu_hide");
        line(list - row, "replace_which", "untick_to_show");
        // The rows of the shortcuts have a number in front, and the last ones the name of an app.
        line(list - row - text("5. ", 1), "shortcut_empty", "shortcut_not_on_card");
        LayoutCode end = LayoutCode.of("Row");
        line(list - row - 2 * end.name("GAP") - text("999", scale) - end.value("new Mark(Mark.NEXT, style.quiet).sized(style.px("),
                "hidden_apps");
        choice(list - 2 * apps.eval(apps.argsAfter("p.add(new Choice(").get(0)), "sort_az", "sort_most_used");

        answers(list, "action_cancel", "action_save");
        answers(question, "action_cancel", "action_go_back");
        answers(question, "action_cancel", "action_remove");
        answers(question, "action_close", "action_dev_options");
        answers(question, "card_deny_button", "card_approve_button");
        answers(question, "card_deny_button", "card_sys_allow");
        // Beside the picture and the name of the app a shortcut has, which gives way.
        line(popup("Picker", w) / 3, "action_clear");
        LayoutCode message = LayoutCode.of("Message");
        float most = Math.min(message.name("WIDTH"), w - 2 * message.name("EDGE")) - 2 * message.name("SIDE");
        fit("level_hint", MEDIUM, TEXT, most, 0, false);
    }

    /** How wide the card of a popup is on a screen {@code w} wide. */
    private static float popup(String part, float w) {
        LayoutCode c = LayoutCode.of(part), all = LayoutCode.of("Popup");
        float side = part.equals("Picker") ? c.name("SIDE_ROOM") : all.name("ROOM");
        return Math.min(c.name("WIDTH"), w - 2 * side);
    }

    /** How wide a text is in the kit's strong font at a text size setting. */
    private static float text(String text, float scale) {
        return Letters.width(text, MEDIUM, TEXT * scale);
    }

    /** Names in one line of the kit, which holds back a larger text size. */
    private void line(float room, String... keys) {
        for (String key : keys) fit(key, MEDIUM, TEXT, room, 0, true);
    }

    /** Two answers beside each other at the foot of a card. The longer one gives way more when both have too little room. */
    private void answers(float card, String safe, String strong) {
        LayoutCode popup = LayoutCode.of("Popup");
        float room = card - 2 * popup.eval(popup.args("; add(both, ").get(0)) - popup.eval(popup.args("answer(yes, ").get(0));
        float wide = 0;
        for (String key : new String[] {safe, strong}) wide += text(texts.get(key), scale) + sides(false);
        for (String key : new String[] {safe, strong}) {
            line((text(texts.get(key), scale) + sides(false)) * Math.min(1, room / wide) - least(false), key);
        }
    }

    /** The kinds of the kit's buttons whose air differs, as numbers for the reader of its code. */
    private static final int PLAIN = 0, OPTION = 1, FAINT = 2, ROUND = 3;

    private static LayoutCode button(int kind) {
        return LayoutCode.of("Button").with("kind", kind).with("Kind.OPTION", OPTION).with("Kind.FAINT", FAINT)
                .with("Kind.ROUND", ROUND);
    }

    /** What a button of the kit has beside its words, at both ends together. */
    private static float sides(boolean option) {
        return 2 * button(option ? OPTION : PLAIN).value("private int before() { return style.px(");
    }

    /** What of that stays when a button has too little room. */
    private static float least(boolean option) {
        return 2 * button(option ? OPTION : PLAIN).value("Math.min(before() + after(), 2 * style.px(");
    }

    /** The options of a joined bar, which share what is left, or what is lacking, evenly. */
    private void choice(float bar, String... keys) {
        float share = bar - 2 * LayoutCode.of("Choice").name("INSIDE");
        for (String key : keys) share -= option(key);
        for (String key : keys) line(option(key) + share / keys.length - least(true), key);
    }

    /** How wide an option of a joined bar is when nothing holds it back. */
    private float option(String key) {
        return Math.max(TOUCH, text(texts.get(key), scale) + sides(true));
    }

    // ---------- one text ----------

    /** Texts the app holds back at the large size: {@code view} is in front of their font, {@code call} of size and room. */
    private void held(LayoutCode c, String view, String call, String... keys) {
        in(c, view + "Words.text(", call, true, keys);
    }

    /** Texts by the font and the size and room the code has for them; {@code held} when the large size may be held back. */
    private void in(LayoutCode c, String font, String call, boolean held, String... keys) {
        List<String> room = c.args(call);
        int weight = weight(c.args(font).get(2));
        float h = room.size() > 2 ? c.eval(room.get(2)) : 0;
        for (String key : keys) fit(key, weight, c.eval(room.get(0)), c.eval(room.get(1)), h, held);
    }

    /** Texts the app just sets, as {@code call} does, so the large size is not held back; the box is after the font. */
    private void put(LayoutCode c, String view, String call, String... keys) {
        c.has(call);
        List<String> font = c.args(view + "Words.text("), box = c.argsAfter(view + "Words.text(");
        for (String key : keys) fit(key, weight(font.get(2)), c.eval(font.get(1)), c.eval(box.get(2)), 0, false);
    }

    /** Texts a game draws, which are held back too: after its place, a call has the size, the font, the colour and the room. */
    private void drawn(LayoutCode c, String call, String... keys) {
        List<String> args = c.args(call);
        for (String key : keys) fit(key, weight(args.get(3)), c.eval(args.get(2)), c.eval(args.get(5)), 0, true);
    }

    private static int weight(String font) {
        int weight = Arrays.asList("Words.regular", "Words.medium", "Words.bold").indexOf(font);
        assertTrue("this is no font: " + font, weight >= 0);
        return weight;
    }

    /** Check one text, of one line in a room {@code w} wide, or of as many as are in a height {@code h} that is not 0. */
    private void fit(String key, int weight, float size, float w, float h, boolean held) {
        fit(key, shown(texts, key), weight, size, w, h, held);
    }

    private void fit(String key, String text, int weight, float size, float w, float h, boolean held) {
        Predicate<Float> fits = fits(text, weight, w, h);
        float at = held ? TextFit.size(size, scale, fits) : size * scale;
        checked.add(key);
        if (fits.test(at)) return;
        float needs = Letters.width(text, weight, at), lack = h == 0 ? needs / w : needs / w * at / h;
        String name = file + " " + key;
        if (lacks.containsKey(name) && lacks.get(name) >= lack) return;
        lacks.put(name, lack);
        wrong.put(name, String.format(Locale.ROOT, "%s \"%s\" is %.1f wide and has %.1f%s, at %s text (%s)", name, text,
                needs, w, h == 0 ? "" : String.format(Locale.ROOT, " by %.1f to wrap in", h), scale > 1 ? "large" : "normal", where));
    }

    private static Predicate<Float> fits(String text, int weight, float w, float h) {
        return size -> {
            if (h == 0) return Letters.width(text, weight, size) <= w;
            List<String> lines = Letters.wrap(text, weight, size, w);
            return lines != null && lines.size() * size * Letters.line(text) <= h;
        };
    }

    /** The text with something in its placeholder: the title of a card, or a number as its language writes it. */
    private String shown(Map<String, String> from, String key) {
        String text = from.get(key);
        assertNotNull(file + " has no " + key, text);
        String tag = file.replaceAll(".*(?:values-|languages/)|/strings.xml|\\.properties", "").replace("-r", "-");
        String value = key.equals("card_denied") ? "Fuel prices"
                : String.format(tag.startsWith("res") ? Locale.ENGLISH : Locale.forLanguageTag(tag), "%,d", 99999);
        return text.replace("%1$s", value);
    }

    // ---------- the widths and the reader themselves ----------

    /** The letters of the languages Broady is to have in Latin, Cyrillic and Vietnamese script. */
    @Test public void theFontDataHasTheLettersOfTheLanguagesInRoboto() {
        for (int weight : new int[] {REGULAR, MEDIUM, BOLD}) {
            for (String letters : new String[] {"ÄÖÜẞäöüß„“‚‘\u2013", "ÁÉÍÑÓÚÜáéíñóúü¿¡ªº«»", "ÀÂÆÇÈÉÊËÎÏÔŒÙÛÜŸàâæçèéêëîïôœùûüÿ’«»\u00a0\u202f",
                "ÀÈÉÌÒÙàèéìòù", "ÃÂÁÀÇÉÊÍÓÔÕÚãâáàçéêíóôõú", "ĂÂĐÊÔƠƯăâđêôơưẠẢẤẦẨẪẬẮẰẲẴẶẸẺẼẾỀỂỄỆỈỊỌỎỐỒỔỖỘỚỜỞỠỢỤỦỨỪỬỮỰỲỴỶỸ"
                + "ạảấầẩẫậắằẳẵặẹẻẽếềểễệỉịọỏốồổỗộớờởỡợụủứừửữựỳỵỷỹ", "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя№"}) {
                assertTrue(Letters.width(letters, weight, 1) > letters.length() / 5f);
            }
        }
        assertEquals("Roboto Medium's e", 1099 / 2048f, Letters.width("e", MEDIUM, 1), 0);
    }

    @Test public void aLetterWithoutAWidthFails() {
        for (String text : new String[] {"\u0be7", "கெ\u0bbe", "a\u0301", "\uac00", "ab\u200bc", "→"}) {
            boolean failed = false;
            try {
                Letters.width(text, REGULAR, 24);
            } catch (AssertionError e) {
                failed = e.getMessage().startsWith("no width for ");
            }
            if (!failed) fail(text + " has a width");
        }
    }

    @Test public void aTamilTextIsAsWideAsItsSyllables() {
        assertEquals(1690 / 2048f, Letters.width("க", REGULAR, 1), 0);
        assertEquals("two letters drawn as one, not as two", 3791 / 2048f, Letters.width("க்ஷ", REGULAR, 1), 0);
        assertEquals("as Android draws the whole text", 15926, Letters.width("கேம் முடிந்தது!", MEDIUM, 2048), 5);
        assertTrue("its line is higher", Letters.line("அமை") > Letters.line("Einstellungen"));
    }

    @Test public void aHanLetterIsOneEmAndMayEndALine() {
        assertEquals(96, Letters.width("设置。ア", MEDIUM, 24), 0);
        assertEquals(Arrays.asList("打开设置。", "Broady"), Letters.wrap("打开设置。Broady", REGULAR, 24, 120));
        assertEquals("a full stop begins no line", Arrays.asList("打开设", "置。"), Letters.wrap("打开设置。", REGULAR, 24, 96));
        assertTrue("its line is higher", Letters.line("设置") > Letters.line("Einstellungen"));
        assertNull("a word too wide for its room", Letters.wrap("Alle Einstellungen", REGULAR, 24, 100));
        assertEquals(Arrays.asList("Alle", "Einstellungen"), Letters.wrap("Alle Einstellungen", REGULAR, 24, 150));
    }

    /** The reader of the layout code, with a layout of its own whose numbers can be worked out by hand. */
    @Test public void theLayoutCodeIsWorkedOut() {
        LayoutCode c = LayoutCode.in("Sample", "class Sample { static final float PAD = 10, GAP = 2.5f; "
                + "static float half(float all, float less) { return (all - less) / 2; } "
                + "Sample(Context c, float w, float far) { float rowW = w - far, textW = half(rowW, 2 * PAD) - GAP; "
                + "TextView t = Stage.add(this, Words.text(c, 24, Words.medium, Theme.INK), PAD, 0, textW, 32); "
                + "Words.textIn(t, c.getString(R.string.name), 24, textW - 6); } }").with("w", 120).with("far", 20);
        assertEquals(100, c.name("rowW"), 0);
        assertEquals("(100 - 20) / 2 - 2.5", 37.5, c.name("textW"), 0);
        assertEquals(Arrays.asList("c", "24", "Words.medium", "Theme.INK"), c.args("TextView t = Stage.add(this, Words.text("));
        assertEquals(Arrays.asList("PAD", "0", "textW", "32"), c.argsAfter("TextView t = Stage.add(this, Words.text("));
        assertEquals(31.5, c.eval(c.args("Words.textIn(t, c.getString(R.string.name), ").get(1)), 0);
        assertEquals("a value that is said comes first", 1.5, c.with("rowW", 28).name("textW"), 0);
        assertEquals(7, c.eval("w > 100 && !(w >= far * 7) ? w == 1 ? 5 : Math.max(3, 7) : 9"), 0);
        for (Runnable wrong : new Runnable[] {() -> c.value("float nothing = "), () -> c.value("PAD"), () -> c.name("nothing"),
            () -> c.eval("w +"), () -> c.eval("new Thing()")}) {
            boolean failed = false;
            try {
                wrong.run();
            } catch (AssertionError e) {
                failed = true;
            }
            assertTrue("what is not in the source has no value", failed);
        }
    }
}
