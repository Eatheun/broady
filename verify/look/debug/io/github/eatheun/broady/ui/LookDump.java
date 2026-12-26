package io.github.eatheun.broady.ui;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.text.Layout;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import io.github.eatheun.broady.core.Env;

/** Test only, on a throwaway branch: writes every view on screen, in screen pixels, to a file when asked. */
final class LookDump extends BroadcastReceiver {
    private static boolean on;

    static void start(Context c) {
        if (on) return;
        on = true;
        c.getApplicationContext().registerReceiver(new LookDump(), new IntentFilter("sweep.DUMP"));
    }

    @Override public void onReceive(Context c, Intent i) {
        String id = i.getStringExtra("id");
        try {
            JSONObject out = new JSONObject();
            JSONArray all = new JSONArray();
            Class<?> k = Class.forName("android.view.WindowManagerGlobal");
            Object g = k.getMethod("getInstance").invoke(null);
            java.lang.reflect.Field f = k.getDeclaredField("mViews");
            f.setAccessible(true);
            @SuppressWarnings("unchecked") List<View> roots = new ArrayList<View>((List<View>) f.get(g));
            for (int r = 0; r < roots.size(); r++) walk(roots.get(r), r, 0, -1, all);
            out.put("id", id).put("unit", Env.s).put("screenW", Ui.screenW).put("screenH", Ui.screenH)
                    .put("stage", Ui.stageScale()).put("font", Ui.fontScale).put("views", all);
            File dir = c.getExternalFilesDir(null), tmp = new File(dir, "dump.tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) {
                o.write(out.toString().getBytes("UTF-8"));
            }
            tmp.renameTo(new File(dir, "dump.json"));
        } catch (Exception e) {
            Log.w("Sweep", "dump failed", e);
        }
    }

    private static float scale(View v) {
        float s = 1;
        for (Object p = v; p instanceof View; p = ((View) p).getParent()) s *= ((View) p).getScaleX();
        return s;
    }

    private static void walk(View v, int root, int depth, int parent, JSONArray all) throws Exception {
        if (v.getVisibility() != View.VISIBLE) return;
        float s = scale(v);
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        JSONObject o = new JSONObject();
        Rect seen = new Rect();
        boolean any = v.getGlobalVisibleRect(seen);
        o.put("root", root).put("d", depth).put("p", parent).put("c", v.getClass().getName().replaceAll(".*\\.", ""))
                .put("x", at[0]).put("y", at[1]).put("w", v.getWidth() * s).put("h", v.getHeight() * s).put("seen", any);
        if (any) o.put("vis", seen.left + "," + seen.top + "," + seen.right + "," + seen.bottom);
        if (v.isClickable()) o.put("click", true);
        if (v.isSelected()) o.put("sel", true);
        if (v.getContentDescription() != null) o.put("desc", v.getContentDescription().toString());
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            o.put("text", t.getText().toString()).put("size", t.getTextSize() * s)
                    .put("color", String.format("#%08X", t.getCurrentTextColor()));
            if (t.getHint() != null) o.put("hint", t.getHint().toString());
            Layout l = t.getLayout();
            if (l != null) {
                int cut = 0;
                float left = 1e9f, right = -1e9f, top = 1e9f, bottom = -1e9f;
                String text = l.getText().toString();
                for (int n = 0; n < l.getLineCount(); n++) {
                    cut += l.getEllipsisCount(n);
                    String line = text.substring(l.getLineStart(n), l.getLineEnd(n)).trim();
                    if (line.isEmpty()) continue;
                    Rect b = new Rect();
                    l.getPaint().getTextBounds(line, 0, line.length(), b);
                    left = Math.min(left, l.getLineLeft(n));
                    right = Math.max(right, l.getLineRight(n));
                    top = Math.min(top, l.getLineBaseline(n) + b.top);
                    bottom = Math.max(bottom, l.getLineBaseline(n) + b.bottom);
                }
                float px = t.getTotalPaddingLeft() - t.getScrollX(), py = t.getTotalPaddingTop() - t.getScrollY();
                o.put("lines", l.getLineCount()).put("cut", cut).put("full", l.getPaint().measureText(t.getText().toString()) * s)
                        .put("max", t.getMaxLines());
                if (right > left) {
                    o.put("ink", new JSONArray().put(at[0] + (left + px) * s).put(at[1] + (top + py) * s)
                            .put(at[0] + (right + px) * s).put(at[1] + (bottom + py) * s));
                }
            }
        }
        int me = all.length();
        all.put(o);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), root, depth + 1, me, all);
        }
    }
}
