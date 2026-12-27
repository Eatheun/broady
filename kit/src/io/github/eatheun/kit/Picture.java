package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

/** A picture that fills its view, such as the cover of a song, or an icon on a quiet sheet while there is none. */
public final class Picture extends Part {
    /** How large the icon is, as a part of the view. */
    private static final float ICON = .36f;
    private final Drawable icon;
    private final Surface sheet, none;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap picture;

    /** @param icon what stands in for a picture */
    public Picture(Context c, Style style, Drawable icon) {
        super(c, style);
        this.icon = icon.mutate();
        sheet = new Surface(style, style.raised, Style.SMALL_CORNER);
        sheet.linesLast = true;
        none = new Surface(style, style.empty, Style.SMALL_CORNER);
        this.icon.setTint(style.quiet);
        setBackground(none);
        // The words beside it say what it is of.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** @param b null for none */
    public void show(Bitmap b) {
        if (b == picture) return;
        picture = b;
        setBackground(b == null ? none : sheet);
        cover();
        invalidate();
    }

    /** Fill the view with the middle of the picture. */
    private void cover() {
        paint.setShader(null);
        if (picture == null || getWidth() == 0) return;
        float w = picture.getWidth(), h = picture.getHeight(), size = Math.max(getWidth() / w, getHeight() / h);
        Matrix m = new Matrix();
        m.setScale(size, size);
        m.postTranslate((getWidth() - w * size) / 2, (getHeight() - h * size) / 2);
        BitmapShader shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(m);
        paint.setShader(shader);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        cover();
        int side = Math.round(Math.min(w, h) * ICON), left = (w - side) / 2, top = (h - side) / 2;
        icon.setBounds(left, top, left + side, top + side);
    }

    @Override Class<? extends View> role() {
        return ImageView.class;
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(Style.TOUCH);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(Style.TOUCH);
    }

    @Override protected void onDraw(Canvas c) {
        if (picture == null) {
            icon.draw(c);
            return;
        }
        float corner = style.px(Style.SMALL_CORNER);
        c.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, paint);
        sheet.lines(c);
    }
}
