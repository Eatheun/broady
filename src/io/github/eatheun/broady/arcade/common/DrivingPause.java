package io.github.eatheun.broady.arcade.common;

/** The speed rule shared by every game: pause while the car is moving faster than walking pace. */
public final class DrivingPause {
    /** Walking pace in km/h; above this the car is moving and games pause. */
    public static final int WALKING_KMH = 5;

    private DrivingPause() { }

    /** True when a game should pause at the given speed in km/h (0 when there is no fix, so it stays playable). */
    public static boolean shouldPause(int speedKmh) {
        return speedKmh > WALKING_KMH;
    }
}
