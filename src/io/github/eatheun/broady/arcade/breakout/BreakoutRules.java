package io.github.eatheun.broady.arcade.breakout;

/**
 * The rules of the brick-breaker, with no Android in it. The play field is measured in design
 * units (1280x720); the ball, paddle and bricks are plain numbers. One {@link #step} moves the
 * ball by one fixed tick and reports what happened, so the view only draws the state.
 */
public final class BreakoutRules {
    public static final float W = 1280f, H = 720f;
    /** The paddle and the ball use the field height to decide a miss. */
    public static final float PADDLE_Y = 660f, PADDLE_W = 180f, PADDLE_H = 18f, BALL_R = 14f;
    public static final int ROWS = 5, COLS = 10, START_LIVES = 3;
    public static final float BRICK_H = 34f, BRICK_GAP = 6f, BRICK_TOP = 96f;

    /** What a step did; the view uses it for the score and the sounds it has no need for. */
    public enum Event { NONE, BRICK, PADDLE, WALL, LOST, CLEARED }

    private final boolean[][] brick = new boolean[ROWS][COLS];
    private float x, y, vx, vy, paddleX;
    private int lives = START_LIVES, score;
    private boolean over;

    public BreakoutRules() {
        reset();
    }

    public void reset() {
        lives = START_LIVES;
        score = 0;
        over = false;
        newBricks();
        serve();
    }

    public void newBricks() {
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                brick[r][c] = true;
    }

    /** Put the ball on the paddle, moving up at an angle. */
    public void serve() {
        x = paddleX + PADDLE_W / 2f;
        y = PADDLE_Y - BALL_R - 2;
        vx = 420f;
        vy = -520f;
    }

    public void movePaddle(float centre) {
        paddleX = clamp(centre - PADDLE_W / 2f, 0, W - PADDLE_W);
    }

    public boolean bricksLeft() {
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                if (brick[r][c]) return true;
        return false;
    }

    public boolean isOver() { return over; }
    public int lives() { return lives; }
    public int score() { return score; }
    public float ballX() { return x; }
    public float ballY() { return y; }
    public float paddleX() { return paddleX; }
    public boolean brickAt(int row, int col) { return brick[row][col]; }

    public static float brickX(int col) {
        float w = (W - (COLS + 1) * BRICK_GAP) / COLS;
        return BRICK_GAP + col * (w + BRICK_GAP);
    }

    public static float brickW() {
        return (W - (COLS + 1) * BRICK_GAP) / COLS;
    }

    public static float brickY(int row) {
        return BRICK_TOP + row * (BRICK_H + BRICK_GAP);
    }

    /**
     * Move the ball one tick of {@code dt} seconds and resolve one collision. The ball never
     * tunnels through a brick or the paddle at the speeds used: it is moved in sub-steps of at
     * most the ball radius.
     */
    public Event step(float dt) {
        if (over) return Event.NONE;
        float dist = (float) Math.hypot(vx, vy) * dt;
        int steps = Math.max(1, (int) Math.ceil(dist / BALL_R));
        Event last = Event.NONE;
        for (int i = 0; i < steps; i++) {
            float sdt = dt / steps;
            x += vx * sdt;
            y += vy * sdt;
            Event e = collide();
            if (e != Event.NONE) last = e;
            if (e == Event.LOST || e == Event.CLEARED) return last;
        }
        return last;
    }

    private Event collide() {
        if (x < BALL_R) { x = BALL_R; vx = Math.abs(vx); return Event.WALL; }
        if (x > W - BALL_R) { x = W - BALL_R; vx = -Math.abs(vx); return Event.WALL; }
        if (y < BALL_R) { y = BALL_R; vy = Math.abs(vy); return Event.WALL; }
        if (y > H + BALL_R) {
            lives--;
            if (lives <= 0) {
                over = true;
                return Event.LOST;
            }
            serve();
            return Event.LOST;
        }
        if (vy > 0 && y + BALL_R >= PADDLE_Y && y - BALL_R <= PADDLE_Y + PADDLE_H
                && x >= paddleX && x <= paddleX + PADDLE_W) {
            // Bounce off the paddle, angled by where the ball hit it.
            float rel = (x - (paddleX + PADDLE_W / 2f)) / (PADDLE_W / 2f);
            float speed = (float) Math.hypot(vx, vy);
            vx = rel * speed * 0.7f;
            vy = -Math.abs(speed * 0.85f);
            y = PADDLE_Y - BALL_R;
            return Event.PADDLE;
        }
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (!brick[r][c]) continue;
                float bx = brickX(c), by = brickY(r), bw = brickW();
                if (x + BALL_R > bx && x - BALL_R < bx + bw && y + BALL_R > by && y - BALL_R < by + BRICK_H) {
                    brick[r][c] = false;
                    score += 10;
                    // Bounce along the smaller penetration axis.
                    float dx = Math.min(x + BALL_R - bx, bx + bw - (x - BALL_R));
                    float dy = Math.min(y + BALL_R - by, by + BRICK_H - (y - BALL_R));
                    if (dx < dy) vx = -vx; else vy = -vy;
                    if (!bricksLeft()) over = true;
                    return bricksLeft() ? Event.BRICK : Event.CLEARED;
                }
            }
        }
        return Event.NONE;
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }

    /** A fresh ball for tests that only need a speed, not a serve. */
    void place(float bx, float by, float bvx, float bvy) {
        x = bx;
        y = by;
        vx = bvx;
        vy = bvy;
    }

    void setLives(int n) {
        lives = n;
    }
}
