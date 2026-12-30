/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller;

import android.content.Context;
import android.graphics.Canvas;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;


import org.json.JSONException;
import org.json.JSONObject;

public abstract class VirtualControllerElement extends View implements com.limelight.ui.ArrowTouchTarget {
    protected static boolean _PRINT_DEBUG_INFORMATION = false;

    public static final int EID_DPAD = 1;
    public static final int EID_LT = 2;
    public static final int EID_RT = 3;
    public static final int EID_LB = 4;
    public static final int EID_RB = 5;
    public static final int EID_A = 6;
    public static final int EID_B = 7;
    public static final int EID_X = 8;
    public static final int EID_Y = 9;
    public static final int EID_BACK = 10;
    public static final int EID_START = 11;
    public static final int EID_LS = 12;
    public static final int EID_RS = 13;
    public static final int EID_LSB = 14;
    public static final int EID_RSB = 15;
    public static final int EID_GDB = 16;
    public static final int EID_TOUCHPAD = 65;

    protected VirtualController virtualController;
    protected final int elementId;

    protected int normalColor = 0xF0888888;
    protected int pressedColor = 0xF0F29ABB;
    public boolean enabled = true;

    protected VirtualControllerElement(VirtualController controller, Context context, int elementId) {
        super(context);

        this.virtualController = controller;
        this.elementId = elementId;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        onElementDraw(canvas);

        super.onDraw(canvas);
    }

    protected int getDefaultColor() {
        return normalColor;
    }

    protected int getDefaultStrokeWidth() {
        DisplayMetrics screen = getResources().getDisplayMetrics();
        return (int)(screen.heightPixels*0.004f);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Ignore secondary touches on controls
        //
        // NB: We can get an additional pointer down if the user touches a non-StreamView area
        // while also touching an OSC control, even if that pointer down doesn't correspond to
        // an area of the OSC control.
        if (event.getActionIndex() != 0) {
            return true;
        }

        return onElementTouchEvent(event);
    }

    public int controlId() { return elementId; }
    @Override public boolean hit(float x, float y) { return true; }

    // A held control stays visible however transparent it is at rest.
    private static final int HELD_OPACITY = 55;
    private int opacity = 100;
    private boolean lit;
    protected com.limelight.ui.ArrowTint tint = com.limelight.ui.ArrowTint.ORIGINAL;

    /** Opacity at rest in percent. A press can be shown stronger. */
    public int opacity() { return opacity; }
    public void setRestOpacity(int percent) {
        opacity = Math.min(100, Math.max(0, percent));
        setAlpha((lit ? Math.max(opacity, HELD_OPACITY) : opacity) / 100f);
    }
    protected void light(boolean held) {
        if (lit == held) return;
        lit = held;
        setRestOpacity(opacity);
    }
    @Override public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        light(pressed);
    }
    /** Keeps the strength the gamepad opacity setting gave these colors. */
    public void setTint(com.limelight.ui.ArrowTint tint) {
        if (this.tint == tint) return;
        this.tint = tint;
        normalColor = (normalColor & 0xFF000000) | tint.line;
        pressedColor = (pressedColor & 0xFF000000) | tint.pressed;
        invalidate();
    }
    /** Shows the control as held, for a picture of it. Nothing is sent. */
    public void pose(boolean held) { setPressed(held); }

    abstract protected void onElementDraw(Canvas canvas);

    abstract public boolean onElementTouchEvent(MotionEvent event);

    protected static final void _DBG(String text) {
        if (_PRINT_DEBUG_INFORMATION) {
//            System.out.println(text);
        }
    }

    public void setColors(int normalColor, int pressedColor) {
        this.normalColor = normalColor;
        this.pressedColor = pressedColor;

        invalidate();
    }


    public void setOpacity(int opacity) {
        int hexOpacity = opacity * 255 / 100;
        this.normalColor = (hexOpacity << 24) | (normalColor & 0x00FFFFFF);
        this.pressedColor = (hexOpacity << 24) | (pressedColor & 0x00FFFFFF);

        invalidate();
    }

    protected final float getPercent(float value, float percent) {
        return value / 100 * percent;
    }

    protected final int getCorrectWidth() {
        return getWidth() > getHeight() ? getHeight() : getWidth();
    }


    public void loadConfiguration(JSONObject configuration) throws JSONException {
        FrameLayout.LayoutParams layoutParams = (FrameLayout.LayoutParams) getLayoutParams();

        layoutParams.leftMargin = configuration.getInt("LEFT");
        layoutParams.topMargin = configuration.getInt("TOP");
        layoutParams.width = configuration.getInt("WIDTH");
        layoutParams.height = configuration.getInt("HEIGHT");
        enabled = configuration.getBoolean("ENABLED");
        setRestOpacity(configuration.optInt("OPACITY",100));
        setVisibility(enabled ? VISIBLE: GONE);
        requestLayout();
    }
}
