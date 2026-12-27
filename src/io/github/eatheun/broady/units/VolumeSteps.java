package io.github.eatheun.broady.units;

/**
 * Volume steps. On an NWD head unit the Android volume is locked at maximum and the firmware's setting service keeps
 * the real one, so the slider asks that service for a level: always one up or one down from the stored level, until it
 * reaches the target, so the sound can never jump. A change made elsewhere on the way, such as a turn of the knob,
 * ends the target, and so does a request the firmware has not answered by the check; the next target tries again. Pure
 * rules with no Android so they can be tested; NwdUnit runs their effects (the broadcast, SharedPreferences, the message).
 */
public final class VolumeSteps {
    /**
     * Whether the firmware's own volume request is known to work here. 1 and 2 were the volume keys and
     * adjustStreamVolume, which this firmware ignores; a stored one counts as unknown.
     */
    public static final int VIA_UNKNOWN = 0, VIA_REQUEST = 3;

    /** The highest level the firmware's volume request takes. */
    public static final int MAX = 40;

    /** The {@code key_bt_state} values that are a call, by the firmware's names, read from its volume slider code. */
    public static final int CALL_INCOMING = 3, CALL_OUTGOING = 4, CALL_ACTIVE = 5;

    /** The decision for one step. */
    public enum Action {
        /** No step: the target is finished, gone, already reached, or its last request was not answered. */
        DONE,
        /** The last request was not answered, and none has ever worked here. */
        GIVE_UP,
        /** Ask for {@link #request}, one level towards the target. */
        SEND
    }

    /**
     * The maximum the slider uses: the one the firmware names when it is 1 to {@link #MAX}, else {@link #MAX}, but
     * never lower than the current level.
     */
    public static int mcuMax(int named, int current) {
        return Math.max(named >= 1 && named <= MAX ? named : MAX, current);
    }

    /** Whether this {@code key_bt_state} is a call. A request then sets a separate call volume. */
    public static boolean inCall(int btState) {
        return btState == CALL_INCOMING || btState == CALL_OUTGOING || btState == CALL_ACTIVE;
    }

    private int target = -1, before, last;
    private boolean waiting, arrived;

    // The result of the last step, only meaningful after step().
    public Action action;
    /** The level to ask for (only when action == SEND). */
    public int request;
    /** VIA_REQUEST when the request has just been proven to work and that is not recorded yet, else VIA_UNKNOWN. */
    public int rememberVia = VIA_UNKNOWN;

    /** Waiting for the result of the previous step. */
    public boolean waiting() {
        return waiting;
    }

    /** The level to show and to step from: the target while there is one, else {@code cur}, the level read now. */
    public int level(int cur) {
        return target >= 0 ? target : cur;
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
     * It checks the result of the previous step first, then decides the next step.
     */
    public void step(int cur, int knownVia, int max) {
        rememberVia = VIA_UNKNOWN;
        if (waiting) {
            saw(cur);
            waiting = false;
            if (arrived) {
                if (knownVia != VIA_REQUEST) rememberVia = VIA_REQUEST;
            } else if (last == before) {
                // Nothing moved the volume: the request was not answered.
                target = -1;
                action = knownVia == VIA_REQUEST ? Action.DONE : Action.GIVE_UP;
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
        waiting = true;
        action = Action.SEND;
    }
}
