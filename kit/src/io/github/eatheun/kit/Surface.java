package io.github.eatheun.kit;

import android.animation.ArgbEvaluator;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The one drawing behind every part: a rounded shape with light on its top edge and a soft shadow under it, or a groove
 * with shade under its top edge. It follows the state of its view: pressed it sinks in, not available it is flat, and
 * the one the keys are on has a ring.
 */
final class Surface extends Drawn {
    /** Half as wide as the shape, whatever its size. */
    static final int ROUND = Integer.MAX_VALUE;
    /** How far down the light on a raised edge goes, and the three steps of the shade in a groove, in units. */
    private static final float[] LIGHT = {1.5f}, SHADE = {1.5f, 3, 5};
    /** How wide a line is, and how far inside the edge the one of the keys is, in units. */
    private static final int LINE = 3, FOCUS_INSIDE = 5;
    /**
     * How much less than a half circle a round end is filled with, in pixels. It cannot be seen, but a full half circle in
     * two colours needs a program of its own on the graphics chip, and the first screen with one came 50 ms later.
     */
    private static final float HAIR = .02f;

    private final Style style;
    private final int corner, insetX, insetY;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plain = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF shape = new RectF(), bounds = new RectF();
    /** The colours at its top and at its foot, for what it is now. */
    private int head, foot;
    private Skin skin;
    private boolean pressed, focused, enabled = true;
    /** Whether its view draws the {@link #lines} itself, after what it draws on the surface. */
    boolean linesLast;
    private Path[] edges = {};

    /**
     * @param corner in units, or {@link #ROUND}
     * @param insetX how much smaller than its view it is drawn at the left and the right, in pixels, and {@code insetY}
     *               at the top and the foot: a view is as large as the finger needs
     */
    Surface(Style style, Skin skin, int corner, int insetX, int insetY) {
        this.style = style;
        this.skin = skin;
        this.corner = corner;
        this.insetX = insetX;
        this.insetY = insetY;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(style.px(LINE));
    }

    Surface(Style style, Skin skin, int corner) {
        this(style, skin, corner, 0, 0);
    }

    /** What one step of a shade of this strength is drawn in. */
    static int shade(int colour, float strength) {
        return Style.fade(colour, strength * .27f);
    }

    void skin(Skin s) {
        if (s == skin) return;
        skin = s;
        dress();
    }

    @Override public boolean isStateful() {
        return true;
    }

    @Override protected boolean onStateChange(int[] state) {
        boolean p = false, f = false, e = false;
        for (int s : state) {
            p |= s == android.R.attr.state_pressed;
            f |= s == android.R.attr.state_focused;
            e |= s == android.R.attr.state_enabled;
        }
        if (p == pressed && f == focused && e == enabled) return false;
        pressed = p;
        focused = f;
        enabled = e;
        dress();
        return true;
    }

    @Override protected void onBoundsChange(Rect b) {
        shape.set(b.left + insetX, b.top + insetY, b.right - insetX, b.bottom - insetY);
        dress();
    }

    private boolean off() {
        return !enabled && !skin.steady;
    }

    private boolean down() {
        return pressed && enabled && skin.pressed != 0;
    }

    /** Choose the colours, and the light or the shade, for what it is now. */
    private void dress() {
        boolean flat = off() || down();
        int one = off() ? skin.unavailable : skin.pressed;
        head = flat ? one : skin.head;
        foot = flat ? one : skin.foot;
        fill.setColor(head);
        fill.setShader(head == foot ? null
                : new LinearGradient(0, shape.top, 0, shape.bottom, head, foot, Shader.TileMode.CLAMP));
        int shade = down() ? skin.pressedShade : skin.shade, along = shade != 0 || down() ? shade : skin.light;
        edge.setColor(along);
        edges = new Path[off() || along == 0 ? 0 : along == shade ? SHADE.length : LIGHT.length];
        for (int i = 0; i < edges.length; i++) edges[i] = topEdge(style.exact((along == shade ? SHADE : LIGHT)[i]));
        invalidateSelf();
    }

    /** What is left of the shape's top edge when the same shape, this many pixels lower, is cut out of it. */
    private Path topEdge(float down) {
        float r = radius();
        Path edge = new Path(), lower = new Path();
        edge.addRoundRect(shape, r, r, Path.Direction.CW);
        lower.addRoundRect(shape, r, r, Path.Direction.CW);
        lower.offset(0, down);
        edge.op(lower, Path.Op.DIFFERENCE);
        return edge;
    }

    private float radius() {
        float most = Math.min(shape.width(), shape.height()) / 2;
        return corner == ROUND ? most : Math.min(most, style.px(corner));
    }

    @Override public void draw(Canvas c) {
        shadow(c);
        float filled = Math.min(radius(), Math.min(shape.width(), shape.height()) / 2 - HAIR);
        if ((head | foot) != 0) c.drawRoundRect(shape, filled, filled, fill);
        for (Path p : edges) c.drawPath(p, edge);
        if (!linesLast) lines(c);
    }

    /** Only the shadow it has now: all that is seen of it around something of its shape that covers the rest. */
    void shadow(Canvas c) {
        Shadow shadow = !off() && !down() ? skin.shadow(style, Math.round(radius())) : null;
        if (shadow != null) shadow.draw(c, shape);
    }

    /**
     * Show this part of it again, over what has been drawn on it. It gets one colour, that of its middle, as a part a few
     * pixels high shows no more of the surface's two. Both would cost a program of their own on the graphics chip.
     */
    void restore(Canvas c, Path part) {
        part.computeBounds(bounds, true);
        float down = (bounds.centerY() - shape.top) / shape.height();
        plain.setColor((Integer) new ArgbEvaluator().evaluate(down, head, foot));
        c.drawPath(part, plain);
    }

    void lines(Canvas c) {
        line(c, 0, off() ? skin.unavailableLine : skin.line);
        if (focused) line(c, FOCUS_INSIDE, skin.focusLine);
    }

    /** A line around the shape, this many units inside its edge. */
    private void line(Canvas c, int inside, int colour) {
        if (colour == 0) return;
        float in = style.px(inside) + line.getStrokeWidth() / 2, r = Math.max(0, radius() - in);
        line.setColor(colour);
        c.drawRoundRect(shape.left + in, shape.top + in, shape.right - in, shape.bottom - in, r, r, line);
    }
}
