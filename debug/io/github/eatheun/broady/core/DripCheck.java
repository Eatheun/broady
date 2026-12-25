package io.github.eatheun.broady.core;

public final class DripCheck {
    public static void main(String[] a) {
        long t = System.nanoTime();
        String r;
        try { r = "read " + Weather.get(a[0], 20_000).length() + " characters"; } catch (Throwable e) { r = "gave up: " + e; }
        System.out.println("DRIP " + a[0] + " " + r + " after " + (System.nanoTime() - t) / 1_000_000 + " ms");
        System.exit(0);
    }
}
