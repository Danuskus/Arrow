package com.limelight.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.FrameLayout;
import com.limelight.R;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerConfigurationLoader;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/** A small picture of a starting layout. Play's own code places the video and the controls on this screen. */
final class ArrowStartPreview extends View {
    private static final int PAD = 1;
    private ArrowProfileMenu.Screens window;
    private ArrowStart start;
    private ArrowStart base = ArrowStart.HANDHELD;
    private int percent = 50;
    private boolean stale = true;
    /** In the window's own pixels. */
    ArrowPlayLayout.Screen screen;
    final List<RectF> controls = new ArrayList<>();
    private final List<Integer> ids = new ArrayList<>();
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path clip = new Path();
    private final DashPathEffect dashes;
    private final Drawable[] tools;
    private final Drawable cursor, pencil;
    private final float dp;

    ArrowStartPreview(Context context) {
        super(context);
        ArrowStyle look = new ArrowStyle(context);
        dp = getResources().getDisplayMetrics().density;
        dashes = new DashPathEffect(new float[]{4 * dp, 3 * dp}, 0);
        tools = new Drawable[]{look.symbol(R.drawable.ar_keyboard, ArrowStyle.TEXT),
                look.symbol(R.drawable.ar_mouse, ArrowStyle.TEXT), look.symbol(R.drawable.ar_gamepad, ArrowStyle.TEXT)};
        cursor = look.symbol(R.drawable.ar_cursor, ArrowStyle.TEXT);
        pencil = look.symbol(R.drawable.ar_edit, ArrowStyle.INK);
        // The card beside it says the same in words.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    ArrowStartPreview of(ArrowStart start, ArrowProfileMenu.Screens window) {
        this.start = start;
        this.window = window;
        return this;
    }

    void show(ArrowStart base, int percent) {
        if (this.base == base && this.percent == percent) return;
        this.base = base;
        this.percent = percent;
        stale = true;
        invalidate();
    }

    @Override protected void onConfigurationChanged(Configuration changed) {
        super.onConfigurationChanged(changed);
        refresh();
    }
    /** The window may have another shape now. */
    void refresh() {
        stale = true;
        requestLayout();
        invalidate();
    }

    /** As high as the window needs, so that a wide one leaves no empty space around it. */
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        prepare();
        int width = MeasureSpec.getSize(widthSpec), most = Math.round(88 * dp);
        int fits = Math.round(width * (float) screen.height / Math.max(1, screen.width));
        setMeasuredDimension(width, Math.max(Math.round(44 * dp), Math.min(most, fits)));
    }

    /** Asks play's code once per change, however often a slider moves before the next frame. */
    void prepare() {
        if (!stale) return;
        stale = false;
        controls.clear();
        ids.clear();
        boolean split = start.split(base);
        screen = window.screen(split, percent);
        if (!screen.usable() || !start.gamepad()) return;
        FrameLayout panel = new FrameLayout(getContext());
        panel.layout(0, 0, screen.panel.width(), screen.panel.height());
        VirtualController pad = new VirtualController(null, panel, getContext());
        // A draft of its own, whatever the profile in use looks like.
        ArrowTryLayout draft = new ArrowTryLayout(split, false);
        if (!split) for (Map.Entry<String, JSONObject> place : ArrowStart.overlay().entrySet()) try {
            VirtualControllerConfigurationLoader.fit(place.getValue(), screen.panel.width(), screen.panel.height(), false);
            draft.elements.put(place.getKey(), place.getValue());
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
        pad.preview(draft, () -> {});
        for (VirtualControllerElement v : pad.getElements()) {
            if (!v.enabled) continue;
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) v.getLayoutParams();
            RectF r = new RectF(p.leftMargin, p.topMargin, p.leftMargin + p.width, p.topMargin + p.height);
            r.offset(screen.panel.left, screen.panel.top);
            controls.add(r);
            ids.add(v.controlId());
        }
    }

    private void icon(Canvas c, Drawable d, float x, float y, float size) {
        d.setBounds(Math.round(x - size / 2), Math.round(y - size / 2), Math.round(x + size / 2), Math.round(y + size / 2));
        d.draw(c);
    }

    @Override protected void onDraw(Canvas c) {
        prepare();
        if (!screen.usable()) return;
        float room = PAD * dp;
        float scale = Math.min((getWidth() - 2 * room) / screen.width, (getHeight() - 2 * room) / screen.height);
        float w = screen.width * scale, h = screen.height * scale, x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
        pen.setPathEffect(null);
        c.save();
        box.set(x, y, x + w, y + h);
        clip.rewind();
        clip.addRoundRect(box, 5 * dp, 5 * dp, Path.Direction.CW);
        c.clipPath(clip);
        c.drawColor(0xff000000);
        android.graphics.Rect picture = screen.automatic;
        box.set(x + picture.left * scale, y + picture.top * scale, x + picture.right * scale, y + picture.bottom * scale);
        ArrowPicture.draw(c, pen, box, 0, false);
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(ArrowStyle.MUTED);
        for (int n = 0; n < controls.size(); n++) {
            RectF r = controls.get(n);
            int id = ids.get(n);
            box.set(x + r.left * scale, y + r.top * scale, x + r.right * scale, y + r.bottom * scale);
            if (id == 1) {
                // The pad's arms, so that it reads as one at this size.
                float third = box.width() / 3, high = box.height() / 3;
                c.drawRoundRect(box.left + third, box.top, box.right - third, box.bottom, dp, dp, pen);
                c.drawRoundRect(box.left, box.top + high, box.right, box.bottom - high, dp, dp, pen);
            } else if (id >= 6 && id <= 9 || id == 12 || id == 13) {
                c.drawOval(box, pen);
            } else c.drawRoundRect(box, 1.5f * dp, 1.5f * dp, pen);
        }
        c.restore();
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(dp);
        pen.setColor(0xffa47b9c);
        box.set(x, y, x + w, y + h);
        c.drawRoundRect(box, 5 * dp, 5 * dp, pen);
        if (start == ArrowStart.DESKTOP) {
            // Larger than on the phone. At the true size nobody could tell what it is.
            float size = Math.min(13 * dp, Math.min(w / 5, h / 4)), gap = size * 1.35f;
            float right = x + w - 3 * dp, top = y + 3 * dp;
            pen.setStyle(Paint.Style.FILL);
            pen.setColor(ArrowStyle.SURFACE);
            box.set(right - gap * 3 - 2 * dp, top, right, top + size + 4 * dp);
            c.drawRoundRect(box, 4 * dp, 4 * dp, pen);
            for (int n = 0; n < 3; n++) icon(c, tools[n], box.left + dp + gap * (n + .5f), box.centerY(), size);
            icon(c, cursor, x + w * .42f, y + h * .6f, size * 1.4f);
        }
        if (start == ArrowStart.CUSTOM) {
            pen.setPathEffect(dashes);
            pen.setStrokeWidth(1.5f * dp);
            pen.setColor(ArrowStyle.ACCENT);
            box.set(x, y, x + w, y + h);
            c.drawRoundRect(box, 5 * dp, 5 * dp, pen);
            pen.setPathEffect(null);
            pen.setStyle(Paint.Style.FILL);
            float r = Math.min(11 * dp, Math.min(w, h) / 3);
            c.drawCircle(x + w / 2, y + h / 2, r, pen);
            icon(c, pencil, x + w / 2, y + h / 2, r * 1.25f);
        }
    }
}
