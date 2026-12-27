package io.github.eatheun.broady.core;

/**
 * When a network is worth a new try: once each time it reaches the internet. It reports the same thing many times, so one
 * that was tried counts again only after it was without internet or lost. Pure, with no Android, so it is tested without
 * a device.
 */
final class NetworkTries {
    private Object tried;

    /** What a network reports of itself. Gives whether to try now. */
    boolean reports(Object network, boolean internet) {
        boolean known = network.equals(tried);
        if (internet) tried = network;
        else if (known) tried = null;
        return internet && !known;
    }
}
