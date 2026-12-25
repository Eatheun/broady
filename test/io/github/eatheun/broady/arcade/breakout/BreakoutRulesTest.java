package io.github.eatheun.broady.arcade.breakout;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BreakoutRulesTest {
    private static final float FRAME = 1 / 60f;

    private static BreakoutRules flying() {
        BreakoutRules r = new BreakoutRules(872, 592);
        r.launch();
        return r;
    }

    /** Keep the paddle under the ball, a little off its middle so that the ball goes everywhere. */
    private static void follow(BreakoutRules r, int frame) {
        r.move(r.x + frame % 121 - 60);
    }

    @Test public void theBallWaitsOnThePaddleUntilItIsLaunched() {
        BreakoutRules r = new BreakoutRules(872, 592);
        assertEquals(BreakoutRules.NOTHING, r.step(FRAME));
        r.move(200);
        assertEquals("it comes along with the paddle", 200, r.x, 0.01f);
        assertEquals(r.paddleY - BreakoutRules.R, r.y, 0.01f);
        r.launch();
        float y = r.y;
        r.step(FRAME);
        assertTrue("it goes up", r.y < y);
    }

    @Test public void thePaddleStaysOnTheField() {
        BreakoutRules r = new BreakoutRules(640, 472);
        r.move(-500);
        assertEquals(0, r.paddle, 0);
        r.move(5000);
        assertEquals(640 - BreakoutRules.PADDLE_W, r.paddle, 0.01f);
    }

    @Test public void theBallComesBackFromTheWallsAndThePaddle() {
        BreakoutRules r = flying();
        r.x = 5;
        r.y = 400;
        r.vx = -300;
        r.vy = -300;
        r.step(FRAME);
        assertTrue("from the left", r.vx > 0);
        r.x = 870;
        r.step(FRAME);
        assertTrue("from the right", r.vx < 0);
        r.x = r.paddle + 10;
        r.y = r.paddleY - BreakoutRules.R - 1;
        r.vx = 0;
        r.vy = 400;
        r.step(FRAME);
        assertTrue("up from the paddle", r.vy < 0);
        assertTrue("and out from its left end", r.vx < 0);
    }

    @Test public void aBrickGoesAndCounts() {
        BreakoutRules r = flying();
        int last = r.brick.length - 5;
        r.x = r.brickX(last) + r.brickW / 2;
        r.y = r.brickY(last) + r.brickH + BreakoutRules.R + 1;
        r.vx = 0;
        r.vy = -400;
        assertEquals(BreakoutRules.BRICK, r.step(FRAME));
        assertFalse(r.brick[last]);
        assertTrue("the ball comes back down", r.vy > 0);
        assertEquals(BreakoutRules.POINTS, r.score);
        assertEquals(r.brick.length - 1, r.bricks());
    }

    @Test public void threeLostBallsEndTheGame() {
        BreakoutRules r = new BreakoutRules(872, 592);
        for (int left = BreakoutRules.BALLS - 1; left >= 0; left--) {
            r.launch();
            r.x = 20;
            r.y = r.paddleY + 60;
            r.vy = 400;
            assertEquals(BreakoutRules.LOST, r.step(FRAME));
            assertEquals(left, r.balls);
            assertTrue("the next one waits", r.held);
        }
        assertTrue(r.over());
        r.launch();
        assertEquals("nothing moves after the end", BreakoutRules.NOTHING, r.step(FRAME));
        r.start();
        assertEquals(BreakoutRules.BALLS, r.balls);
    }

    @Test public void aClearedWallIsBuiltAgainAndTheBallIsFaster() {
        for (float[] field : new float[][] {{872, 592}, {640, 568}, {744, 472}}) {
            BreakoutRules r = new BreakoutRules(field[0], field[1]);
            r.launch();
            float slow = (float) Math.hypot(r.vx, r.vy);
            int frame = 0;
            for (; r.wall == 0 && frame < 60 * 600; frame++) {
                follow(r, frame);
                r.step(FRAME);
                assertTrue("inside the field", r.x > 0 && r.x < r.w && r.y > 0);
            }
            assertEquals("one wall cleared in ten minutes on " + field[0] + "x" + field[1], 1, r.wall);
            assertEquals(BreakoutRules.BALLS, r.balls);
            assertEquals(r.brick.length * BreakoutRules.POINTS, r.score);
            assertEquals(r.brick.length, r.bricks());
            assertTrue(r.held);
            r.launch();
            assertTrue(Math.hypot(r.vx, r.vy) > slow);
        }
    }

    @Test public void aSlowFramePassesThroughNothing() {
        BreakoutRules r = flying();
        r.x = r.paddle + BreakoutRules.PADDLE_W / 2;
        r.y = r.paddleY - 40;
        r.vx = 0;
        r.vy = 720;
        r.step(0.1f);
        assertTrue("it met the paddle, 72 units on in one step", r.vy < 0);
    }

    @Test public void aGameIsReadBackWithItsBallOnThePaddle() {
        BreakoutRules r = flying();
        for (int frame = 0; frame < 900; frame++) {
            follow(r, frame);
            r.step(FRAME);
        }
        BreakoutRules back = new BreakoutRules(640, 472);
        assertTrue(back.read(r.text()));
        assertEquals(r.text(), back.text());
        assertTrue(r.score > 0);
        assertTrue(back.held);
        for (String bad : new String[] {null, "", "1,2,3", r.text() + "1", r.text().replace('0', '2'),
            "10,0,0,1" + r.text().substring(r.text().length() - 49)}) {
            BreakoutRules fresh = new BreakoutRules(640, 472);
            assertFalse(bad, fresh.read(bad));
            assertEquals(bad, 0, fresh.score);
            assertEquals(bad, BreakoutRules.BALLS, fresh.balls);
        }
    }
}
