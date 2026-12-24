package io.github.eatheun.broady.arcade.breakout;

import java.util.Arrays;

/**
 * The rules of Brick Break, with no Android in it, on a field of any size in units: a wall of bricks at the top, the
 * paddle near the bottom and, under it, the strip the finger slides on. The ball waits on the paddle until it is
 * launched, at the start, after a lost ball and at each new wall.
 */
final class BreakoutRules {
    static final int ROWS = 5, COLS = 10, BALLS = 3, POINTS = 10;
    static final float PAD = 18, GAP = 8, PADDLE_W = 190, PADDLE_H = 20, R = 14, STRIP = 88;
    /** What a {@link #step} did. */
    static final int NOTHING = 0, BRICK = 1, LOST = 2;
    /** The ball's speed on the first wall, what each wall and each brick add, and the most, in units a second. */
    private static final float SPEED = 430, PER_WALL = 40, PER_BRICK = 3, TOP_SPEED = 720;

    final float w, h, brickW, brickH, paddleY;
    /** The bricks that still stand, row by row from the top. */
    final boolean[] brick = new boolean[ROWS * COLS];
    /** The middle of the ball, its speed, and the left end of the paddle. */
    float x, y, vx, vy, paddle;
    int score, balls, wall;
    /** The ball sits on the paddle. */
    boolean held;

    BreakoutRules(float w, float h) {
        this.w = w;
        this.h = h;
        brickW = (w - 2 * PAD - (COLS - 1) * GAP) / COLS;
        // The wall takes at most the top four tenths, so the ball has room on a low screen too.
        brickH = Math.min(38, (h * 0.42f - PAD - (ROWS - 1) * GAP) / ROWS);
        paddleY = h - STRIP - 60;
        paddle = (w - PADDLE_W) / 2;
        start();
    }

    /** A new game. */
    void start() {
        score = 0;
        balls = BALLS;
        wall = 0;
        Arrays.fill(brick, true);
        hold();
    }

    private void hold() {
        held = true;
        place();
    }

    private void place() {
        x = paddle + PADDLE_W / 2;
        y = paddleY - R;
    }

    boolean over() {
        return balls == 0;
    }

    int bricks() {
        int n = 0;
        for (boolean b : brick) if (b) n++;
        return n;
    }

    float brickX(int i) {
        return PAD + i % COLS * (brickW + GAP);
    }

    float brickY(int i) {
        return PAD + i / COLS * (brickH + GAP);
    }

    /** Put the middle of the paddle at {@code at}, as far as the field allows; a ball that waits on it comes along. */
    void move(float at) {
        paddle = Math.max(0, Math.min(w - PADDLE_W, at - PADDLE_W / 2));
        if (held) place();
    }

    /** Send off a ball that waits on the paddle. */
    void launch() {
        if (!held || over()) return;
        held = false;
        aim(0.4f);
    }

    /** Send the ball up from the paddle: straight from its middle, and up to 60 degrees aside from its ends. */
    private void aim(float side) {
        float speed = Math.min(TOP_SPEED, SPEED + PER_WALL * wall + PER_BRICK * (brick.length - bricks()));
        double angle = Math.toRadians(60 * Math.max(-1, Math.min(1, side)));
        vx = (float) (speed * Math.sin(angle));
        vy = (float) (-speed * Math.cos(angle));
    }

    /** Move the ball on for {@code dt} seconds, in moves of less than its radius, so it passes through nothing. */
    int step(float dt) {
        if (held || over()) return NOTHING;
        int did = NOTHING, moves = 1 + (int) (Math.hypot(vx, vy) * dt / (R / 2));
        for (int i = 0; i < moves; i++) {
            x += vx * dt / moves;
            y += vy * dt / moves;
            did = Math.max(did, hit());
            if (held || over()) break;
        }
        return did;
    }

    private int hit() {
        if (x < R) vx = Math.abs(vx);
        if (x > w - R) vx = -Math.abs(vx);
        if (y < R) vy = Math.abs(vy);
        if (y - R > paddleY + PADDLE_H) {
            balls--;
            hold();
            return LOST;
        }
        if (vy > 0 && touches(paddle, paddleY, PADDLE_W, PADDLE_H)) {
            aim((x - paddle - PADDLE_W / 2) / (PADDLE_W / 2));
            return NOTHING;
        }
        for (int i = 0; i < brick.length; i++) {
            if (!brick[i] || !touches(brickX(i), brickY(i), brickW, brickH)) continue;
            brick[i] = false;
            score += POINTS;
            float dx = off(x, brickX(i), brickW), dy = off(y, brickY(i), brickH);
            if (Math.abs(dx) > Math.abs(dy)) vx = Math.copySign(vx, dx);
            else vy = dy == 0 ? -vy : Math.copySign(vy, dy);
            if (bricks() == 0) {
                wall++;
                Arrays.fill(brick, true);
                hold();
            }
            return BRICK;
        }
        return NOTHING;
    }

    private boolean touches(float bx, float by, float bw, float bh) {
        float dx = off(x, bx, bw), dy = off(y, by, bh);
        return dx * dx + dy * dy < R * R;
    }

    /** How far {@code at} lies outside a side from {@code from} that is {@code length} long; 0 inside it. */
    private static float off(float at, float from, float length) {
        return at < from ? at - from : at > from + length ? at - from - length : 0;
    }

    /** The game as one short text, for {@link #read}: the ball waits on the paddle when it is carried on. */
    String text() {
        StringBuilder b = new StringBuilder().append(score).append(',').append(balls).append(',').append(wall).append(',');
        for (boolean stands : brick) b.append(stands ? '1' : '0');
        return b.toString();
    }

    /** Take over the game a {@link #text} describes; false for a damaged one, which leaves the new game standing. */
    boolean read(String text) {
        if (text == null || !text.matches("\\d{1,9},[1-" + BALLS + "],\\d{1,4},[01]{" + brick.length + "}")) return false;
        String[] part = text.split(",");
        if (part[3].indexOf('1') < 0) return false;
        score = Integer.parseInt(part[0]);
        balls = Integer.parseInt(part[1]);
        wall = Integer.parseInt(part[2]);
        for (int i = 0; i < brick.length; i++) brick[i] = part[3].charAt(i) == '1';
        return true;
    }
}
