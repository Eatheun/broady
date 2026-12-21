package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.common.DrivingPause;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.ui.Ui;

/**
 * The arcade view, opened from the sidebar. It shows the game list; choosing a game builds its
 * view through {@link ArcadeRegistry} (the only place a game class is loaded), calls
 * {@code onEnter}, and drops the game - {@code onExit}, view removed, speed polling stopped -
 * when the game is left, when the arcade is left, or when the activity pauses. Nothing is built
 * before the arcade is opened and nothing is left running after it closes.
 */
public final class ArcadeHost extends FrameLayout {
    private final FrameLayout list, gameArea;
    private final TextView gameTitle, pausedBanner;
    private ArcadeGame game;
    private View gameView;
    private boolean paused;

    private final Handler handler = new Handler();
    private final Runnable speedCheck = new Runnable() {
        @Override public void run() {
            if (game == null) return;
            boolean now = DrivingPause.shouldPause(Loc.get(getContext()).speedKmh());
            if (now != paused) {
                paused = now;
                game.setDrivingPause(now);
                pausedBanner.setVisibility(now ? View.VISIBLE : View.GONE);
            }
            handler.postDelayed(this, 500);
        }
    };

    public ArcadeHost(Context c) {
        super(c);
        list = new FrameLayout(c);
        addView(list, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView title = Ui.add(list, Ui.text(c, 52, Ui.bold, Ui.TEXT), Ui.contentEdge + 12, 44, 600, 68);
        title.setText(c.getString(R.string.arcade_title));
        float w = Ui.W - Ui.contentEdge - 24;
        int i = 0;
        for (ArcadeRegistry.Entry e : ArcadeRegistry.entries()) {
            TextView row = Ui.text(c, 30, Ui.medium, Ui.TEXT);
            row.setText(c.getString(e.titleRes));
            row.setContentDescription(c.getString(e.titleRes));
            row.setBackground(Ui.field(28));
            Ui.pressable(row, 28);
            final String id = e.id;
            row.setOnClickListener(v -> openGame(id));
            Ui.add(list, row, Ui.contentEdge + 12, 150 + i * 130, w - 12, 104);
            i++;
        }

        gameArea = new FrameLayout(c);
        gameArea.setVisibility(View.GONE);
        addView(gameArea, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView back = Ui.text(c, 24, Ui.medium, Ui.TEXT);
        back.setText(c.getString(R.string.arcade_back));
        back.setContentDescription(c.getString(R.string.arcade_back));
        back.setBackground(Ui.field(28));
        Ui.pressable(back, 28);
        Ui.add(gameArea, back, Ui.contentEdge + 12, 20, 160, 56);
        back.setOnClickListener(v -> exitGame());
        gameTitle = Ui.text(c, 34, Ui.bold, Ui.TEXT);
        gameTitle.setGravity(android.view.Gravity.CENTER);
        Ui.add(gameArea, gameTitle, 320, 16, Ui.W - 400, 64);
        pausedBanner = Ui.text(c, 24, Ui.medium, Ui.TEXT);
        pausedBanner.setText(c.getString(R.string.arcade_paused));
        pausedBanner.setGravity(android.view.Gravity.CENTER);
        pausedBanner.setBackground(Ui.field(24));
        pausedBanner.setVisibility(View.GONE);
        Ui.add(gameArea, pausedBanner, Ui.W / 2f - 220, 96, 440, 52);
        // The chrome (back, title, banner) is added first; keep references to bring it above a game view.
        chrome = new View[] {gameArea.getChildAt(0), gameArea.getChildAt(1), gameArea.getChildAt(2)};
    }

    private View[] chrome;

    /** Show the arcade list (the host is already on screen). */
    public void open() {
        exitGame();
    }

    /** Leave the arcade: drop any game. The host view itself is removed by the caller. */
    public void close() {
        exitGame();
    }

    /** Drop the open game, if any, and show the list. Also called when the activity pauses. */
    public void exitGame() {
        if (game != null) {
            handler.removeCallbacks(speedCheck);
            game.onExit();
            game = null;
            paused = false;
            pausedBanner.setVisibility(View.GONE);
        }
        if (gameView != null) {
            gameArea.removeView(gameView);
            gameView = null;
        }
        list.setVisibility(View.VISIBLE);
        gameArea.setVisibility(View.GONE);
    }

    private void openGame(String id) {
        ArcadeGame fresh = ArcadeRegistry.create(id);
        if (fresh == null) return;
        View v;
        try {
            v = fresh.view(getContext());
        } catch (RuntimeException ex) {
            // A broken game must not take the arcade down with it.
            return;
        }
        if (v == null) return;
        game = fresh;
        gameView = v;
        // FrameLayout ignores layout_weight, so the game view takes the whole area.
        gameArea.addView(v, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Keep the title bar above the game view.
        for (View child : chrome) gameArea.bringChildToFront(child);
        gameTitle.setText(getContext().getString(fresh.titleRes()));
        list.setVisibility(View.GONE);
        gameArea.setVisibility(View.VISIBLE);
        fresh.onEnter();
        handler.post(speedCheck);
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(speedCheck);
        super.onDetachedFromWindow();
    }
}
