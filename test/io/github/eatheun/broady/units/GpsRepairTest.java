package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * The GPS chip repair against a stand-in shell: the recorded chip, the repair command and the notes, exactly as
 * the GPS Fix app worded them, plus the start-up limits (6 checks, 30 s apart, at most 3 repairs).
 */
public class GpsRepairTest {
    /** A shell whose chip the test sets: a repair records the right chip only when {@code repairsWork}. */
    private static final class FakeShell implements GpsRepair.Shell {
        String chip;
        boolean repairsWork = true;
        String repairResult = "";
        final List<String> commands = new ArrayList<>();

        FakeShell(String chip) {
            this.chip = chip;
        }

        @Override public String run(String cmd) {
            commands.add(cmd);
            if (cmd.equals("getprop " + GpsRepair.PROP)) return chip;
            if (cmd.equals(GpsRepair.repairCommand())) {
                if (repairsWork) chip = GpsRepair.GOOD;
                return repairResult;
            }
            throw new AssertionError("unexpected command: " + cmd);
        }

        int repairs() {
            int n = 0;
            for (String cmd : commands) if (cmd.equals(GpsRepair.repairCommand())) n++;
            return n;
        }

        int reads() {
            int n = 0;
            for (String cmd : commands) if (cmd.equals("getprop " + GpsRepair.PROP)) n++;
            return n;
        }
    }

    /** A wait that only counts, so a start-up run takes no time. */
    private static final class FakeWait implements GpsRepair.Wait {
        final List<Long> waits = new ArrayList<>();

        @Override public void sleep(long millis) {
            waits.add(millis);
        }
    }

    private static final class Notes implements java.util.function.Consumer<String> {
        final List<String> notes = new ArrayList<>();

        @Override public void accept(String s) {
            notes.add(s);
        }
    }

    @Test public void theRepairCommandRecordsTheChipAndRestartsTheService() {
        assertEquals("setprop persist.sys.nwd.gps-hw.version zkwAT6558R && setprop ctl.restart vendor.gnss_service",
                GpsRepair.repairCommand());
    }

    @Test public void aCorrectChipDoesNothingByHand() {
        FakeShell shell = new FakeShell(GpsRepair.GOOD);
        Notes notes = new Notes();
        GpsRepair.check(shell, new FakeWait(), notes, false);
        assertEquals(1, shell.reads());
        assertEquals(0, shell.repairs());
        assertEquals(List.of("Opened by hand: chip recorded correctly, nothing to do."), notes.notes);
    }

    @Test public void aCorrectChipAtStartUpChecksSixTimesAndNotesOnce() {
        FakeShell shell = new FakeShell(GpsRepair.GOOD);
        FakeWait wait = new FakeWait();
        Notes notes = new Notes();
        GpsRepair.check(shell, wait, notes, true);
        assertEquals(6, shell.reads());
        assertEquals(0, shell.repairs());
        assertEquals(List.of(30_000L, 30_000L, 30_000L, 30_000L, 30_000L), wait.waits);
        assertEquals(List.of("At start-up: chip recorded correctly, nothing to do."), notes.notes);
    }

    @Test public void aWrongChipIsRepaired() {
        FakeShell shell = new FakeShell("0x40");
        Notes notes = new Notes();
        GpsRepair.check(shell, new FakeWait(), notes, false);
        assertEquals(2, shell.reads());
        assertEquals(1, shell.repairs());
        assertEquals(List.of(
                "Opened by hand: repairing, chip was recorded as 0x40.",
                "Opened by hand: repaired (chip was recorded as 0x40)."), notes.notes);
    }

    @Test public void aRepairThatDoesNotStickIsRefused() {
        FakeShell shell = new FakeShell("0x40");
        shell.repairsWork = false;
        shell.repairResult = "error 1 Permission denied";
        Notes notes = new Notes();
        GpsRepair.check(shell, new FakeWait(), notes, false);
        assertEquals(1, shell.repairs());
        assertEquals(List.of(
                "Opened by hand: repairing, chip was recorded as 0x40.",
                "Opened by hand: repair refused, chip still recorded as 0x40. error 1 Permission denied"),
                notes.notes);
    }

    @Test public void aChipThatStaysWrongGivesUpAfterThreeRepairs() {
        FakeShell shell = new FakeShell("0x40");
        shell.repairsWork = false;
        FakeWait wait = new FakeWait();
        Notes notes = new Notes();
        GpsRepair.check(shell, wait, notes, true);
        // Three repairs (each read before and after), then the fourth wrong reading gives up instead of repairing.
        assertEquals(7, shell.reads());
        assertEquals(3, shell.repairs());
        assertEquals(List.of(30_000L, 30_000L, 30_000L), wait.waits);
        assertEquals(List.of(
                "At start-up: repairing, chip was recorded as 0x40.",
                "At start-up: repair refused, chip still recorded as 0x40. ",
                "At start-up: repairing, chip was recorded as 0x40.",
                "At start-up: repair refused, chip still recorded as 0x40. ",
                "At start-up: repairing, chip was recorded as 0x40.",
                "At start-up: repair refused, chip still recorded as 0x40. ",
                "At start-up: gave up after 3 repairs, chip recorded as 0x40."), notes.notes);
    }

    @Test public void offeredWhenThePropertyAndTheDriverBothExist() {
        FakeShell shell = new FakeShell("0x40");
        assertTrue(GpsRepair.offered(shell, path -> path.equals(GpsRepair.LIBRARY_PATHS[0])));
        assertEquals(1, shell.reads());
        assertEquals(0, shell.repairs());
    }

    @Test public void notOfferedWhenTheDriverIsMissing() {
        FakeShell shell = new FakeShell("0x40");
        assertFalse(GpsRepair.offered(shell, path -> false));
    }

    @Test public void notOfferedWhenThePropertyIsMissing() {
        FakeShell shell = new FakeShell("");
        assertFalse(GpsRepair.offered(shell, path -> true));
    }

    @Test public void notOfferedWhenReadingThePropertyFails() {
        FakeShell shell = new FakeShell("error 1 getprop failed");
        assertFalse(GpsRepair.offered(shell, path -> true));
    }
}
