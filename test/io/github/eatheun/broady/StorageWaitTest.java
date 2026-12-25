package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/** When Home reads the user's files, by when shared storage is mounted: at once, late, too late for Home, or never. */
public class StorageWaitTest {
    private static final int NEVER = Integer.MAX_VALUE, HOUR = 3_600_000;

    /** A unit with a clock of its own, which only the wait moves on, and a log of what was read. */
    private static class Unit extends StorageWait {
        final int ends;
        int mounts, now, looks;
        /** How long building Home takes the first time. */
        int reading;
        final List<String> did = new ArrayList<>();
        final List<Integer> at = new ArrayList<>();

        /** Shared storage is mounted at {@code mounts} and the activity goes at {@code ends}, in milliseconds. */
        Unit(int mounts, int ends) {
            this.mounts = mounts;
            this.ends = ends;
        }

        @Override boolean mounted() {
            looks++;
            return now >= mounts;
        }

        @Override void pause(int ms) {
            assertTrue("a wait that takes no time never ends", ms > 0);
            now += ms;
            if (now >= ends) end();
        }

        @Override void read(boolean again) {
            assertTrue("read once the activity was gone", now < ends);
            did.add(again ? "again" : "first");
            at.add(now);
            if (!again) now += reading;
        }
    }

    private static Unit run(int mounts, int ends) {
        Unit u = new Unit(mounts, ends);
        u.run();
        return u;
    }

    private static void within(String what, int from, int to, int at) {
        assertTrue(what + " at " + at + " ms, not within " + from + " to " + to, at >= from && at <= to);
    }

    @Test public void mountedAlreadyItReadsAtOnceAndLooksOnce() {
        Unit u = run(0, NEVER);
        assertEquals(Arrays.asList("first"), u.did);
        assertEquals("time added to the start", 0, u.now);
        assertEquals("looks at the storage", 1, u.looks);
    }

    @Test public void mountedLateHomeWaitsAndIsBuiltOnceWithTheFiles() {
        // The reported unit: mounted 1.2 s after the unlock.
        Unit u = run(1200, NEVER);
        assertEquals(Arrays.asList("first"), u.did);
        within("read", 1200, 1400, u.at.get(0));
    }

    @Test public void mountedAfterTheLimitHomeIsBuiltWithoutTheFilesAndReadOnceMore() {
        Unit u = run(20_000, NEVER);
        assertEquals(Arrays.asList("first", "again"), u.did);
        within("Home built", 1200, 5000, u.at.get(0));
        within("read again", 20_000, 21_500, u.at.get(1));
    }

    @Test public void mountedWhileHomeIsBuiltWithoutTheFilesTheyAreStillReadOnceMore() {
        Unit u = new Unit(StorageWait.LIMIT + 1, NEVER);
        u.reading = 500;
        u.run();
        assertEquals(Arrays.asList("first", "again"), u.did);
    }

    @Test public void neverMountedHomeIsBuiltOnceAndTheLookingEndsWithTheActivity() {
        Unit u = run(NEVER, HOUR);
        assertEquals(Arrays.asList("first"), u.did);
        within("Home built", 1200, 5000, u.at.get(0));
        within("the looking ended", HOUR, HOUR + 1500, u.now);
    }

    @Test public void anActivityGoneBeforeTheMountReadsNothing() {
        Unit u = run(1200, 500);
        assertEquals(new ArrayList<String>(), u.did);
        within("the looking ended", 500, 1200, u.now);
    }

    @Test public void anActivityGoneAfterTheLimitDoesNotReadAgain() {
        Unit u = run(20_000, 10_000);
        assertEquals(Arrays.asList("first"), u.did);
        within("the looking ended", 10_000, 11_500, u.now);
    }

    @Test public void storageGoneLaterTheFilesAreReadOnceMoreWhenItIsBack() {
        Unit u = run(0, NEVER);
        u.mounts = 18_000;
        u.again();
        assertEquals(Arrays.asList("first", "again"), u.did);
        within("read again", 18_000, 19_500, u.at.get(1));
    }

    @Test public void storageBackBeforeTheFirstLookIsStillReadAgain() {
        Unit u = run(0, NEVER);
        u.again();
        assertEquals(Arrays.asList("first", "again"), u.did);
    }

    @Test public void askedAgainWhileItLooksItDoesNotLookTwice() {
        Unit u = new Unit(20_000, NEVER) {
            @Override void pause(int ms) {
                super.pause(ms);
                again();
            }
        };
        u.run();
        assertEquals(Arrays.asList("first", "again"), u.did);
    }

    @Test public void storageGoneLaterAnActivityGoneReadsNothingMore() {
        Unit u = new Unit(0, 10_000);
        u.run();
        u.mounts = 20_000;
        u.again();
        assertEquals(Arrays.asList("first"), u.did);
    }
}
