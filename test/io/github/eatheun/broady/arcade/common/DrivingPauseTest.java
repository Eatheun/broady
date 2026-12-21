package io.github.eatheun.broady.arcade.common;

import static org.junit.Assert.*;

import org.junit.Test;

public class DrivingPauseTest {
    @Test public void walkingPaceAndNoFixStayPlayable() {
        assertFalse(DrivingPause.shouldPause(0));
        assertFalse(DrivingPause.shouldPause(DrivingPause.WALKING_KMH));
    }

    @Test public void fasterThanWalkingPacePauses() {
        assertTrue(DrivingPause.shouldPause(DrivingPause.WALKING_KMH + 1));
        assertTrue(DrivingPause.shouldPause(60));
    }
}
