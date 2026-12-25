package org.example.bare;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * The control: what Android itself takes for one activity on this device. {@code --ei views n} adds n text views and n
 * vector icons on cards; {@code --ei bitmaps n} adds n 128 KB RGB_565 pictures, the size of one map tile.
 */
public final class Bare extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        FrameLayout root = new FrameLayout(this);
        View v = new View(this);
        v.setBackgroundColor(0xFFE8EAED);
        root.addView(v);
        int[] icons = {R.drawable.ic_home, R.drawable.ic_pin, R.drawable.ic_music, R.drawable.ic_grid, R.drawable.ic_tune,
            R.drawable.ic_volume, R.drawable.ic_brightness, R.drawable.ic_wifi, R.drawable.ic_bluetooth, R.drawable.ic_play};
        int n = getIntent().getIntExtra("views", 0);
        for (int i = 0; i < n; i++) {
            FrameLayout card = new FrameLayout(this);
            GradientDrawable g = new GradientDrawable();
            g.setColor(0xFFFFFFFF);
            g.setCornerRadius(20);
            card.setBackground(g);
            TextView t = new TextView(this);
            t.setTextSize(24);
            t.setText("Example " + i);
            card.addView(t);
            ImageView iv = new ImageView(this);
            iv.setImageResource(icons[i % icons.length]);
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(28, 28);
            at.topMargin = 40;
            card.addView(iv, at);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(190, 90);
            lp.leftMargin = 10 + i % 6 * 200;
            lp.topMargin = 10 + i / 6 * 100;
            root.addView(card, lp);
        }
        for (int i = 0; i < getIntent().getIntExtra("bitmaps", 0); i++) {
            Bitmap p = Bitmap.createBitmap(256, 256, Bitmap.Config.RGB_565);
            p.eraseColor(0xFF000000 | i * 0x112233);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(p);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(100, 100);
            lp.leftMargin = i % 12 * 100;
            lp.topMargin = 500 + i / 12 * 100;
            root.addView(iv, lp);
        }
        setContentView(root);
        dialogs(getIntent().getIntExtra("dialogs", 0));
    }

    /** {@code --ei dialogs n}: open and close a plain dialog n times, one after another, then log that it is done. */
    private void dialogs(int left) {
        if (left <= 0) {
            android.util.Log.i("Bare", "dialogs done");
            return;
        }
        final android.app.Dialog d = new android.app.Dialog(this);
        TextView t = new TextView(this);
        t.setText("Example");
        d.setContentView(t);
        d.show();
        t.postDelayed(d::dismiss, 400);
        getWindow().getDecorView().postDelayed(() -> dialogs(left - 1), 700);
    }

    @Override protected void onNewIntent(android.content.Intent i) {
        dialogs(i.getIntExtra("dialogs", 0));
    }
}
