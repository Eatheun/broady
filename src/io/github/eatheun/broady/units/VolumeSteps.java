package io.github.eatheun.broady.units;

/**
 * Volume steps. On an NWD head unit the Android volume is locked at maximum and the firmware's setting service keeps
 * the real one, so the slider asks that service for a level: always one up or one down from the stored level, until it
 * reaches the target, so the sound can never jump. A change made elsewhere on the way, such as a turn of the knob,
 * ends the target. When the firmware names no upper limit, it is learned when the volume stops rising. Pure rules with
 * no Android so they can be tested; NwdUnit runs their effects (the broadcast, SharedPreferences, Toast).
 */
public final class VolumeSteps {
    /**
     * Whether the firmware's own volume request is known to work here. 1 and 2 were the volume keys and
     * adjustStreamVolume, which this firmware ignores; a stored one counts as unknown.
     */
    public static final int VIA_UNKNOWN = 0, VIA_REQUEST = 3;

    /** The default upper limit before it has ever been learned. */
    public static final int DEFAULT_MAX = 40;
    /** The minimum level while the upper limit may still be learned. */
    public static final int LEARN_MIN = 10;

    /** The decision for one step. */
    public enum Action {
        /** No step: the target is finished, gone, or already reached. */
        DONE,
        /** The request is known to work but the volume does not move: it is at the limit. */
        AT_LIMIT,
        /** The request has never worked here. */
        GIVE_UP,
        /** Ask for {@link #request}, one level towards the target. */
        SEND
    }

    /** The maximum the slider uses: the one given, but never lower than the current level. */
    public static int mcuMax(int stored, int current) {
        return Math.max(stored, Math.max(1, current));
    }

    /** Whether this {@code key_bt_state} is a call. A request then sets a separate call volume. */
    public static boolean inCall(int btState) {
        return btState >= 3 && btState <= 5;
    }

    /** Whether this {@code mcu_state} is the ignition being off. The firmware then ignores a request. */
    public static boolean ignitionOff(int mcuState) {
        return mcuState == 0 || mcuState == 3;
    }

    private int target = -1, before, last;
    private boolean waiting, arrived, mayLearn;

    // The result of the last step, only meaningful after step().
    public Action action;
    /** The level to ask for (only when action == SEND). */
    public int request;
    /** VIA_REQUEST when the request has just been proven to work and that is not recorded yet, else VIA_UNKNOWN. */
    public int rememberVia = VIA_UNKNOWN;
    /** The newly learned upper limit (-1 when there is none). */
    public int learnMax = -1;

    /** Waiting for the result of the previous step. */
    public boolean waiting() {
        return waiting;
    }

    /** The level to show and to step from: the target while there is one, else {@code cur}, the level read now. */
    public int level(int cur) {
        return target >= 0 ? target : cur;
    }

    /** Whether a target is still to be reached from {@code cur}. */
    public boolean pending(int cur) {
        return target >= 0 && target != cur;
    }

    /** Set the target level. */
    public void setTarget(int t) {
        target = t;
    }

    /** Cancel the step that is running. */
    public void reset() {
        waiting = false;
        target = -1;
    }

    /**
     * The stored level is now {@code cur} (-1 when it is gone). The first arrival at the level asked for is the
     * request's own work; any other change was made elsewhere, so the target ends and the real level stands.
     */
    public void saw(int cur) {
        if (!waiting || cur == last) return;
        last = cur;
        if (cur == request && !arrived) arrived = true;
        else target = -1;
    }

    /**
     * One step with the current level {@code cur}, the recorded method {@code knownVia} and the maximum {@code max}.
     * It checks the result of the previous step first, then decides the next step. The upper limit is learned only
     * when {@code learn} was true both when the request was sent and now.
     */
    public void step(int cur, int knownVia, int max, boolean learn) {
        rememberVia = VIA_UNKNOWN;
        learnMax = -1;
        if (waiting) {
            saw(cur);
            waiting = false;
            if (arrived) {
                if (knownVia != VIA_REQUEST) rememberVia = VIA_REQUEST;
            } else if (last == before) {
                // Nothing moved the volume: the request was ignored.
                target = -1;
                if (knownVia != VIA_REQUEST) {
                    action = Action.GIVE_UP;
                    return;
                }
                if (request > before && cur >= LEARN_MIN && mayLearn && learn) learnMax = cur;
                action = Action.AT_LIMIT;
                return;
            }
        }
        int goal = Math.min(target, max);
        if (goal < 0 || cur < 0 || cur == goal) {
            target = -1;
            action = Action.DONE;
            return;
        }
        request = goal > cur ? cur + 1 : cur - 1;
        before = last = cur;
        arrived = false;
        mayLearn = learn;
        waiting = true;
        action = Action.SEND;
    }
}
