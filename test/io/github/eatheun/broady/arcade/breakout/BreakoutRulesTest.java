package io.github.eatheun.broady.arcade.breakout;

import static org.junit.Assert.*;

import org.junit.Test;

public class BreakoutRulesTest {
    @Test public void wallBounceReversesVelocity() {
        BreakoutRules r = new BreakoutRules();
        r.place(20, 400, -300, 0);
        r.step(0.1f);
        assertTrue(r.ballX() >= BreakoutRules.BALL_R);
        // After the bounce the ball moves right: stepping again increases x.
        float before = r.ballX();
        r.step(0.05f);
        assertTrue(r.ballX() > before);
    }

    @Test public void paddleBounceSendsBallUp() {
        BreakoutRules r = new BreakoutRules();
        r.movePaddle(BreakoutRules.W / 2f);
        r.place(BreakoutRules.W / 2f, BreakoutRules.PADDLE_Y - BreakoutRules.BALL_R - 1, 0, 500);
        assertEquals(BreakoutRules.Event.PADDLE, r.step(0.01f));
        float y = r.ballY();
        r.step(0.01f);
        assertTrue(r.ballY() < y);
    }

    @Test public void brickHitScoresAndClears() {
        BreakoutRules r = new BreakoutRules();
        r.place(BreakoutRules.brickX(0) + 10, BreakoutRules.brickY(0) + 10, 0, 100);
        assertEquals(BreakoutRules.Event.BRICK, r.step(0.01f));
        assertEquals(10, r.score());
        assertFalse(r.brickAt(0, 0));
    }

    @Test public void missingPaddleLosesALifeThenGameOver() {
        BreakoutRules r = new BreakoutRules();
        r.movePaddle(0);
        r.setLives(2);
        r.place(BreakoutRules.W - 50, BreakoutRules.H - 5, 0, 500);
        assertEquals(BreakoutRules.Event.LOST, r.step(0.05f));
        assertEquals(1, r.lives());
        assertFalse(r.isOver());
        r.place(BreakoutRules.W - 50, BreakoutRules.H - 5, 0, 500);
        assertEquals(BreakoutRules.Event.LOST, r.step(0.05f));
        assertEquals(0, r.lives());
        assertTrue(r.isOver());
    }

    @Test public void resetRestoresBricksAndLives() {
        BreakoutRules r = new BreakoutRules();
        r.step(0.016f);
        r.reset();
        assertEquals(BreakoutRules.START_LIVES, r.lives());
        assertEquals(0, r.score());
        assertTrue(r.bricksLeft());
        for (int row = 0; row < BreakoutRules.ROWS; row++)
            for (int col = 0; col < BreakoutRules.COLS; col++)
                assertTrue(r.brickAt(row, col));
    }
}
