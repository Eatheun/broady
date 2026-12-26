package io.github.eatheun.broady.cards.custom;

import java.util.List;

/**
 * The guard rails, as pure rules: given what a card asked for, what the user approved and what the unit is doing
 * right now, may a {@code broady} call run, and may the card load at all? The bridge checks {@link #check} on
 * every single call - never once at load - so a card whose files change, or that was approved for something
 * narrower, cannot reach further later. Nothing here touches Android, so every combination is a unit test.
 */
public final class BridgeRules {
    private BridgeRules() { }

    /** What a call is allowed to do, and why not when it is not. */
    public enum Decision {
        /** The call may run. */
        ALLOW,
        /** Recovery mode is on: all custom files are off. */
        DENY_RECOVERY,
        /** The files on disk no longer match the approval, so it is asked again. */
        DENY_CHANGED,
        /** The card never asked for this permission. */
        DENY_NO_PERMISSION,
        /** The card asked, but the user has not approved it yet. */
        DENY_NOT_APPROVED,
        /** System commands were not separately approved. */
        DENY_SYSTEM_UNAPPROVED,
        /** System commands need USB debugging on, and it is off. */
        DENY_USB_OFF
    }

    /** What loading a card may do: load it, ask the user first, or do not load it at all. */
    public enum LoadGate {
        /** Approved for these exact files, or developer mode is on. */
        LOAD,
        /** Not approved yet, or the files changed since the approval. Ask first. */
        ASK,
        /** Recovery mode is on: custom files are off. */
        BLOCKED
    }

    /** The facts a decision is made from, gathered fresh for each call. */
    public static final class State {
        /** The permissions the card lists in {@code card.json}. */
        public final List<String> permissions;
        /** The user approved these exact files. */
        public final boolean approved;
        /** System commands were separately approved for these exact files. */
        public final boolean systemApproved;
        /** Developer mode is on for this run only: approvals are skipped while editing. */
        public final boolean developerMode;
        /** The card was approved, but for other files than the version it runs now. */
        public final boolean changed;
        /** USB debugging is on, so the unit's own ADB can run a shell command. */
        public final boolean debuggingOn;
        /** Recovery mode: all custom files are off. */
        public final boolean recovery;

        public State(List<String> permissions, boolean approved, boolean systemApproved, boolean developerMode,
                     boolean changed, boolean debuggingOn, boolean recovery) {
            this.permissions = permissions;
            this.approved = approved;
            this.systemApproved = systemApproved;
            this.developerMode = developerMode;
            this.changed = changed;
            this.debuggingOn = debuggingOn;
            this.recovery = recovery;
        }
    }

    /**
     * The state for a card that runs the version with {@code fingerprint}. {@code approvedFingerprint} and
     * {@code systemApprovedFingerprint} are the fingerprints the user approved, and "" when there is none: an
     * approval for other files means the card's files changed since, so it is asked again.
     */
    public static State forVersion(List<String> permissions, String fingerprint, String approvedFingerprint,
                                   String systemApprovedFingerprint, boolean developerMode, boolean debuggingOn,
                                   boolean recovery) {
        boolean approved = fingerprint.equals(approvedFingerprint);
        boolean changed = !approved && approvedFingerprint != null && !approvedFingerprint.isEmpty();
        return new State(permissions, approved, fingerprint.equals(systemApprovedFingerprint), developerMode, changed,
                debuggingOn, recovery);
    }

    /** Whether a card may load at all, and whether the user is asked first. */
    public static LoadGate loadGate(State s) {
        if (s.recovery) return LoadGate.BLOCKED;
        if (s.developerMode) return LoadGate.LOAD;
        return s.approved && !s.changed ? LoadGate.LOAD : LoadGate.ASK;
    }

    /**
     * The volume or brightness a page asks for, held between 0 and 1, or -1 when it is not a number. The web engine turns
     * {@code undefined} and a word into 0 for a method that takes a number, which would mute the sound, so the bridge
     * takes the value as text, in which each still reads as what it was.
     */
    public static float level(String value) {
        try {
            float v = Float.parseFloat(value);
            return Float.isNaN(v) || Float.isInfinite(v) ? -1 : Math.max(0f, Math.min(1f, v));
        } catch (NumberFormatException | NullPointerException e) {
            return -1;
        }
    }

    /** The decision for one call of permission {@code perm}, checked fresh on every call. */
    public static Decision check(State s, String perm) {
        if (s.recovery) return Decision.DENY_RECOVERY;
        if (s.changed && !s.developerMode) return Decision.DENY_CHANGED;
        if (!CardPermissions.has(s.permissions, perm)) return Decision.DENY_NO_PERMISSION;
        if (!s.developerMode && !s.approved) return Decision.DENY_NOT_APPROVED;
        if (CardPermissions.SYSTEM_COMMANDS.equals(perm)) {
            if (!s.developerMode && !s.systemApproved) return Decision.DENY_SYSTEM_UNAPPROVED;
            if (!s.debuggingOn) return Decision.DENY_USB_OFF;
        }
        return Decision.ALLOW;
    }
}
