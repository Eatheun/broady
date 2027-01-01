package io.github.eatheun.broady.units;

import android.app.Activity;
import android.content.Context;

import java.util.List;

import io.github.eatheun.broady.HomeActivity;
import io.github.eatheun.broady.cards.SliderCard;

/**
 * What Broady needs to know about the head unit it runs on: how the unit is recognised, how its volume and
 * brightness are set, how it becomes the home screen, and the shell commands and repairs it offers. One
 * implementation per real head unit; {@link Units#get} picks the one that matches and keeps it for the process.
 */
public interface Unit {
    /** The short name of the unit, used in the unit report. */
    String name();

    /**
     * Whether this is the unit for this head unit. Called by {@link Units#get}: once per process, and again only when
     * an earlier call ran before the system properties were in.
     */
    boolean detect(Context c);

    /** The volume of this unit, as the 0..1 value the slider shows and sets. */
    SliderCard.Source volume(Context c);

    /** The screen brightness of this unit, as the 0..1 value the slider shows and sets. */
    SliderCard.Source brightness(Activity a);

    /** Whether Broady is the home screen of this unit now. */
    boolean isDefaultHome(Context c);

    /**
     * Make Broady the home screen. {@code done} runs on the UI thread when the attempt is finished; when Android's own
     * dialog asks instead, Broady reads the answer when it is resumed and {@code done} is not called. Once that dialog
     * has come back without Broady as the home screen, later calls in the process do not ask it again.
     */
    void makeDefaultHome(HomeActivity a, Runnable done);

    /** Go back to the unit's built-in launcher; Broady stays installed. The driver was asked before this. */
    void restoreHome(HomeActivity a, Runnable done);

    /**
     * A shell command through the unit's own ADB. Broady runs one to switch the home screen, and, with Advanced on,
     * an approved custom card can run one through its {@code broady} bridge, only with its own system-command approval
     * or while developer mode is on, with USB debugging on, and at most 256 characters long. No other app can start
     * one.
     */
    void systemCommand(Context c, String cmd, Runnable onAsk, LocalAdb.Result done);

    /** What this unit can repair, or an empty list. Settings shows one row for each; see {@link Repair}. */
    List<Repair> repairs();
}