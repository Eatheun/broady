package io.github.eatheun.broady.units;

/**
 * Volume steps. On an NWD head unit the Android volume is locked at maximum and the real volume lives in the MCU, so
 * the slider imitates the knob: up or down one step at a time until it reaches the target value. Two methods are tried
 * (the volume keys, then adjustStreamVolume); the method proven to change the MCU volume is remembered, and the MCU
 * upper limit is learned when the volume stops rising. Pure rules with no Android so they can be tested; NwdUnit
 * runs their effects (AudioManager, SharedPreferences, Toast).
 */
public final class VolumeSteps {
    /** How to change the MCU volume: not known yet, the volume keys through AudioManager, or adjustStreamVolume. */
    public static final int VIA_UNKNOWN = 0, VIA_KEY = 1, VIA_ADJUST = 2;

    /** The default MCU upper limit before it has ever been learned. */
    public static final int DEFAULT_MAX = 40;
    /** The minimum MCU value while the upper limit may still be learned. */
    public static final int LEARN_MIN = 10;

    /** The decision for one step. */
    public enum Action {
        /** No step: the target is finished, gone, or already reached. */
        DONE,
        /** A known method but the volume does not move: it is at the limit. */
        AT_LIMIT,
        /** No method worked at all. */
        GIVE_UP,
        /** Send one step towards the target. */
        SEND
    }

    /** The MCU value the slider uses: the stored maximum, but never lower than the current MCU value. */
    public static int mcuMax(int stored, int current) {
        return Math.max(stored, Math.max(1, current));
    }

    private int target = -1, before, sentVia, tryVia = VIA_KEY;
    private boolean waiting;

    // The result of the last step, only meaningful after step().
    public Action action;
    public boolean up;
    /** The method used to send the step (only when action == SEND). */
    public int via;
    /** The method proven to change the MCU and not recorded yet (VIA_UNKNOWN when there is none). */
    public int rememberVia = VIA_UNKNOWN;
    /** The newly learned MCU upper limit (-1 when there is none). */
    public int learnMax = -1;

    /** Waiting for the result of the previous step. */
    public boolean waiting() {
        return waiting;
    }

    /** The MCU value to show and to step from: the target while there is one, else {@code cur}, the value read now. */
    public int level(int cur) {
        return target >= 0 ? target : cur;
    }

    /** Set the target MCU value. */
    public void setTarget(int t) {
        target = t;
    }

    /** Cancel the step that is running. */
    public void reset() {
        waiting = false;
        target = -1;
    }

    /**
     * One step with the current MCU value {@code cur} and the recorded method {@code knownVia}. It checks the result of
     * the previous step first, then decides the next step.
     */
    public void step(int cur, int knownVia) {
        rememberVia = VIA_UNKNOWN;
        learnMax = -1;
        if (waiting) {
            waiting = false;
            if (cur != before) {
                // The previous step worked: remember the method used.
                if (knownVia == VIA_UNKNOWN) rememberVia = sentVia;
            } else if (knownVia == VIA_UNKNOWN && sentVia == VIA_KEY) {
                // The volume keys did not change the MCU: try adjustStreamVolume next.
                tryVia = VIA_ADJUST;
            } else if (knownVia == VIA_UNKNOWN) {
                // Neither one changes the MCU: this head unit cannot be controlled from here yet.
                target = -1;
                tryVia = VIA_KEY;
                action = Action.GIVE_UP;
                return;
            } else {
                // The method is known but the volume does not move: it is at the limit.
                if (target > cur && cur >= LEARN_MIN) learnMax = cur;
                target = -1;
                action = Action.AT_LIMIT;
                return;
            }
        }
        if (target < 0 || cur < 0 || cur == target) {
            target = -1;
            action = Action.DONE;
            return;
        }
        up = target > cur;
        sentVia = knownVia != VIA_UNKNOWN ? knownVia : tryVia;
        via = sentVia;
        before = cur;
        waiting = true;
        action = Action.SEND;
    }
}
