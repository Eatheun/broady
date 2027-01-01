package io.github.eatheun.broady.units;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The shell result rule, as the GPS Fix app's {@code Fix.run} returned it. */
public class GpsShellTest {
    @Test public void aSuccessfulCommandAnswersItsTrimmedOutput() {
        assertEquals("zkwAT6558R", GpsShell.result(0, "zkwAT6558R \n"));
    }

    @Test public void aFailedCommandAnswersTheErrorAndItsOutput() {
        assertEquals("error 1 Permission denied", GpsShell.result(1, "Permission denied"));
    }

    @Test public void aFailedCommandWithoutOutputStillSaysTheCode() {
        assertEquals("error 2 ", GpsShell.result(2, ""));
    }
}
