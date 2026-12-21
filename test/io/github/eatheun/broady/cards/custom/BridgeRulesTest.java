package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * The guard rails. Every combination the bridge can be in is a case here, because the bridge checks these rules on
 * every call and a mistake is a card doing more than the user approved.
 */
public class BridgeRulesTest {
    private static final List<String> SPEED_ONLY = Collections.singletonList(CardPermissions.SPEED);
    private static final List<String> WITH_SYSTEM = Arrays.asList(CardPermissions.SPEED, CardPermissions.SYSTEM_COMMANDS);

    private static BridgeRules.State state(List<String> perms, boolean approved, boolean sysApproved,
                                           boolean dev, boolean changed, boolean debugging, boolean recovery) {
        return new BridgeRules.State(perms, approved, sysApproved, dev, changed, debugging, recovery);
    }

    @Test public void anApprovedCardGetsWhatItAskedFor() {
        BridgeRules.State s = state(SPEED_ONLY, true, false, false, false, false, false);
        assertEquals(BridgeRules.Decision.ALLOW, BridgeRules.check(s, CardPermissions.SPEED));
        assertEquals(BridgeRules.LoadGate.LOAD, BridgeRules.loadGate(s));
    }

    @Test public void anUnapprovedCardIsAskedFirstAndDeniedUntilThen() {
        BridgeRules.State s = state(SPEED_ONLY, false, false, false, false, false, false);
        assertEquals(BridgeRules.LoadGate.ASK, BridgeRules.loadGate(s));
        assertEquals(BridgeRules.Decision.DENY_NOT_APPROVED, BridgeRules.check(s, CardPermissions.SPEED));
    }

    @Test public void aCardCannotUseWhatItNeverAskedFor() {
        BridgeRules.State s = state(SPEED_ONLY, true, false, false, false, false, false);
        assertEquals(BridgeRules.Decision.DENY_NO_PERMISSION, BridgeRules.check(s, CardPermissions.VOLUME));
        assertEquals(BridgeRules.Decision.DENY_NO_PERMISSION, BridgeRules.check(s, CardPermissions.SYSTEM_COMMANDS));
    }

    /** Changing an approved card's files takes the approval back, for loading and for every call. */
    @Test public void changedFilesAskAgain() {
        BridgeRules.State s = state(SPEED_ONLY, true, false, false, true, false, false);
        assertEquals(BridgeRules.LoadGate.ASK, BridgeRules.loadGate(s));
        assertEquals(BridgeRules.Decision.DENY_CHANGED, BridgeRules.check(s, CardPermissions.SPEED));
    }

    @Test public void recoveryTurnsEverythingOff() {
        BridgeRules.State s = state(WITH_SYSTEM, true, true, false, false, true, true);
        assertEquals(BridgeRules.LoadGate.BLOCKED, BridgeRules.loadGate(s));
        assertEquals(BridgeRules.Decision.DENY_RECOVERY, BridgeRules.check(s, CardPermissions.SPEED));
        assertEquals(BridgeRules.Decision.DENY_RECOVERY, BridgeRules.check(s, CardPermissions.SYSTEM_COMMANDS));
    }

    @Test public void systemCommandsNeedTheirOwnApprovalAndUsbDebugging() {
        BridgeRules.State asked = state(WITH_SYSTEM, true, false, false, false, true, false);
        assertEquals(BridgeRules.Decision.DENY_SYSTEM_UNAPPROVED,
                BridgeRules.check(asked, CardPermissions.SYSTEM_COMMANDS));
        BridgeRules.State usbOff = state(WITH_SYSTEM, true, true, false, false, false, false);
        assertEquals(BridgeRules.Decision.DENY_USB_OFF, BridgeRules.check(usbOff, CardPermissions.SYSTEM_COMMANDS));
        BridgeRules.State ok = state(WITH_SYSTEM, true, true, false, false, true, false);
        assertEquals(BridgeRules.Decision.ALLOW, BridgeRules.check(ok, CardPermissions.SYSTEM_COMMANDS));
    }

    /** Developer mode skips approvals while editing, but not USB debugging: a command still needs the connection. */
    @Test public void developerModeSkipsApprovalNotUsbDebugging() {
        BridgeRules.State dev = state(WITH_SYSTEM, false, false, true, true, false, false);
        assertEquals(BridgeRules.LoadGate.LOAD, BridgeRules.loadGate(dev));
        assertEquals(BridgeRules.Decision.ALLOW, BridgeRules.check(dev, CardPermissions.SPEED));
        assertEquals(BridgeRules.Decision.DENY_USB_OFF, BridgeRules.check(dev, CardPermissions.SYSTEM_COMMANDS));
        BridgeRules.State devOn = state(WITH_SYSTEM, false, false, true, false, true, false);
        assertEquals(BridgeRules.Decision.ALLOW, BridgeRules.check(devOn, CardPermissions.SYSTEM_COMMANDS));
    }
}
