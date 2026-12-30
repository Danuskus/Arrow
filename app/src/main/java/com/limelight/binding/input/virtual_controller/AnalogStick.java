/**
 * Original on-screen controller by Karim Mreisi.
 */
package com.limelight.binding.input.virtual_controller;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;

import com.limelight.nvstream.input.ControllerPacket;

/** Fixed and floating sticks use the same pointer tracking and signed axis math. */
public final class AnalogStick extends VirtualControllerElement {
    private static final long DOUBLE_TAP_MS = 350;
    private static final long PRECISION_MS = 150;
    private static final int MAX_AXIS = 0x7ffe;

    private final boolean floating;
    private final int clickFlag;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int pointer = -1;
    private long downTime;
    private boolean doubleTap, active, canDoubleTap;
    private float centerX, centerY, knobX, knobY;
    private float radius, knobRadius, deadZone;

    AnalogStick(VirtualController controller, Context context, int id, boolean floating) {
        super(controller, context, id);
        this.floating = floating;
        clickFlag = id == EID_LS ? ControllerPacket.LS_CLK_FLAG : ControllerPacket.RS_CLK_FLAG;
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (pointer != -1) release(true);
        float half = Math.min(w, h) / 2f;
        radius = Math.max(1, half - 2 * getDefaultStrokeWidth());
        knobRadius = Math.min(half * .20f, radius * .70f);
        deadZone = Math.min(half * .30f, radius - knobRadius);
        centerX = knobX = w / 2f;
        centerY = knobY = h / 2f;
    }

    @Override protected void onElementDraw(Canvas canvas) {
        if (floating && !isPressed()) return;
        paint.setStrokeWidth(getDefaultStrokeWidth());
        paint.setStyle(Paint.Style.STROKE);
        if (floating) {
            int alpha = virtualController.appearance().enableNewAnalogStickOpacity * 255 / 100;
            paint.setColor(0x00f5f5f9 | (alpha << 24));
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            canvas.drawCircle(centerX, centerY, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor((pressedColor & 0xffffff) | (alpha << 24));
        } else {
            paint.setColor(doubleTap && isPressed() ? pressedColor : normalColor);
            canvas.drawCircle(centerX, centerY, radius, paint);
            paint.setColor(normalColor);
        }
        canvas.drawCircle(centerX, centerY, deadZone, paint);
        if (!floating && isPressed()) paint.setColor(pressedColor);
        canvas.drawCircle(knobX, knobY, knobRadius, paint);
    }

    @Override public boolean hit(float x, float y) {
        return floating || Math.hypot(x - centerX, y - centerY) <= radius;
    }

    private void update(float x, float y, long time) {
        float dx = x - centerX, dy = y - centerY;
        float distance = (float)Math.hypot(dx, dy);
        float travel = Math.max(1f, radius - knobRadius);
        float limit = distance > travel ? travel / distance : 1f;
        knobX = centerX + dx * limit;
        knobY = centerY + dy * limit;
        active |= distance > deadZone || time - downTime > PRECISION_MS;
        // Android's positive Y points down. The controller protocol's positive Y points up.
        int ax = active ? Math.round(MAX_AXIS * dx * limit / travel) : 0;
        int ay = active ? Math.round(-MAX_AXIS * dy * limit / travel) : 0;
        send((short)ax, (short)ay, doubleTap);
        invalidate();
    }

    private void send(short x, short y, boolean clicked) {
        VirtualController.ControllerInputContext state = virtualController.getControllerInputContext();
        boolean changed = ((state.stickClicks & clickFlag) != 0) != clicked;
        if (clicked) state.stickClicks |= clickFlag;
        else state.stickClicks &= ~clickFlag;
        if (elementId == EID_LS) {
            changed |= state.leftStickX != x || state.leftStickY != y;
            state.leftStickX = x;
            state.leftStickY = y;
        } else {
            changed |= state.rightStickX != x || state.rightStickY != y;
            state.rightStickX = x;
            state.rightStickY = y;
        }
        if (changed) virtualController.sendControllerInputContext(10, 0x11);
    }

    private void release(boolean cancelled) {
        canDoubleTap = !cancelled && !doubleTap;
        pointer = -1;
        active = doubleTap = false;
        setPressed(false);
        knobX = centerX;
        knobY = centerY;
        send((short)0, (short)0, false);
        invalidate();
    }

    @Override public boolean onElementTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            float x = event.getX(), y = event.getY();
            if (floating) {
                centerX = x;
                centerY = y;
            } else if (Math.hypot(x - centerX, y - centerY) > radius) {
                return false;
            }
            pointer = event.getPointerId(0);
            long dt = event.getEventTime() - downTime;
            doubleTap = canDoubleTap && dt >= 0 && dt <= DOUBLE_TAP_MS;
            downTime = event.getEventTime();
            active = false;
            setPressed(true);
            update(x, y, downTime);
        } else if (action == MotionEvent.ACTION_CANCEL) {
            release(true);
        } else if (pointer != -1) {
            int i = event.findPointerIndex(pointer);
            if (i < 0) release(true);
            else if (action == MotionEvent.ACTION_UP ||
                    (action == MotionEvent.ACTION_POINTER_UP && event.getActionIndex() == i)) release(false);
            else if (action == MotionEvent.ACTION_MOVE) update(event.getX(i), event.getY(i), event.getEventTime());
        }
        return true;
    }
}
