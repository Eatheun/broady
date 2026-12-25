package net.osmand;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** A small window for ci/screenshots.sh, as Android's own boxes are: Broady is paused behind it and still seen. */
public final class Cover extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView t = new TextView(this);
        t.setText("A small window");
        setContentView(t);
    }
}
