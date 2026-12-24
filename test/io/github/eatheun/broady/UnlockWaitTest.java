package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** What a start does before, during and after the unlock: Home goes on once, and never while its files are locked. */
public class UnlockWaitTest {
    /** A unit whose lock the test turns, and a log of what the wait did. */
    private static class Unit extends UnlockWait {
        boolean unlocked;
        /** The unlock comes just as the wait starts to listen, too early to be told. */
        boolean unlocksAsItListens;
        String did = "";

        Unit(boolean unlocked) {
            this.unlocked = unlocked;
        }

        @Override boolean unlocked() {
            return unlocked;
        }

        @Override void listen() {
            did += "listen ";
            if (unlocksAsItListens) unlocked = true;
        }

        @Override void ignore() {
            did += "ignore ";
        }

        @Override void go() {
            assertEquals("Home went on while the user is locked", true, unlocked);
            did += "go ";
        }
    }

    @Test public void anUnlockedStartGoesOnAtOnceAndListensForNothing() {
        Unit u = new Unit(true);
        u.look();
        assertEquals("go ", u.did);
        u.end();
        assertEquals("go ", u.did);
    }

    @Test public void aLockedStartWaitsForTheUnlock() {
        Unit u = new Unit(false);
        u.look();
        assertEquals("listen ", u.did);
        u.unlocked = true;
        u.look();
        assertEquals("listen ignore go ", u.did);
    }

    @Test public void anUnlockBetweenTheLookAndTheListeningIsNotMissed() {
        Unit u = new Unit(false);
        u.unlocksAsItListens = true;
        u.look();
        assertEquals("listen ignore go ", u.did);
    }

    @Test public void beingToldWhileStillLockedKeepsWaitingAndListensOnce() {
        Unit u = new Unit(false);
        u.look();
        u.look();
        assertEquals("listen ", u.did);
        u.unlocked = true;
        u.look();
        assertEquals("listen ignore go ", u.did);
    }

    @Test public void beingToldTwiceGoesOnOnce() {
        Unit u = new Unit(false);
        u.look();
        u.unlocked = true;
        u.look();
        u.look();
        assertEquals("listen ignore go ", u.did);
    }

    @Test public void anActivityGoneBeforeTheUnlockNeverGoesOn() {
        Unit u = new Unit(false);
        u.look();
        u.end();
        assertEquals("listen ignore ", u.did);
        u.unlocked = true;
        u.look();
        u.end();
        assertEquals("listen ignore ", u.did);
    }

    @Test public void anActivityGoneAfterItWentOnStopsListeningOnce() {
        Unit u = new Unit(false);
        u.look();
        u.unlocked = true;
        u.look();
        u.end();
        assertEquals("listen ignore go ", u.did);
    }
}
