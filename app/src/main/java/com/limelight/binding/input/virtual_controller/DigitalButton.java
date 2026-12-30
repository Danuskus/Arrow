/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;


import java.util.ArrayList;
import java.util.List;

/**
 * This is a digital button on screen element. It is used to get click and double click user input.
 */
public class DigitalButton extends VirtualControllerElement {

    /**
     * Listener interface to update registered observers.
     */
    public interface DigitalButtonListener {

        /**
         * onClick event will be fired on button click.
         */
        void onClick();

        /**
         * onLongClick event will be fired on button long click.
         */
        void onLongClick();

        /**
         * onRelease event will be fired on button unpress.
         */
        void onRelease();
    }

    private List<DigitalButtonListener> listeners = new ArrayList<>();
    private String text = "";
    private int icon = -1;

    private int iconPress=-1;
    private Drawable upIcon, downIcon;
    private long timerLongClickTimeout = 3000;
    private final Runnable longClickRunnable = new Runnable() {
        @Override
        public void run() {
            onLongClickCallback();
        }
    };

    private final Paint paint = new Paint();
    private final RectF rect = new RectF();

    private int layer;
    private DigitalButton movingButton = null;

    boolean inRange(float x, float y) {
        return (this.getX() < x && this.getX() + this.getWidth() > x) &&
                (this.getY() < y && this.getY() + this.getHeight() > y);
    }

    public boolean checkMovement(float x, float y, DigitalButton movingButton) {
        // check if the movement happened in the same layer
        if (!enabled || getVisibility() != VISIBLE || movingButton.layer != this.layer) {
            return false;
        }

        // save current pressed state
        boolean wasPressed = isPressed();
        if (wasPressed && this.movingButton == null) return false;

        // check if the movement directly happened on the button
        if ((this.movingButton == null || movingButton == this.movingButton)
                && this.inRange(x, y)) {
            // set button pressed state depending on moving button pressed state
            if (this.isPressed() != movingButton.isPressed()) {
                this.setPressed(movingButton.isPressed());
            }
        }
        // check if the movement is outside of the range and the movement button
        // is the saved moving button
        else if (movingButton == this.movingButton) {
            this.setPressed(false);
        }

        // check if a change occurred
        if (wasPressed != isPressed()) {
            if (isPressed()) {
                // is pressed set moving button and emit click event
                this.movingButton = movingButton;
                onClickCallback();
            } else {
                // no longer pressed reset moving button and emit release event
                this.movingButton = null;
                onReleaseCallback();
            }

            invalidate();

            return true;
        }

        return false;
    }

    private void checkMovementForAllButtons(float x, float y) {
        for (VirtualControllerElement element : virtualController.getElements()) {
            if (element != this && element instanceof DigitalButton) {
                ((DigitalButton) element).checkMovement(x, y, this);
            }
        }
    }

    public DigitalButton(VirtualController controller, int elementId, int layer, Context context) {
        super(controller, context, elementId);
        this.layer = layer;
    }

    public void addDigitalButtonListener(DigitalButtonListener listener) {
        listeners.add(listener);
    }

    public void setText(String text) {
        this.text = text;
        invalidate();
    }

    public void setIcon(int id) {
        this.icon = id;
        upIcon = null;
        invalidate();
    }

    public void setIconPress(int iconPress) {
        this.iconPress = iconPress;
        downIcon = null;
    }

    @Override
    protected void onElementDraw(Canvas canvas) {
        // set transparent background
        canvas.drawColor(Color.TRANSPARENT);

        paint.setTextSize(getPercent(getWidth(), 25));

        paint.setTextAlign(Paint.Align.CENTER);

        paint.setStrokeWidth(getDefaultStrokeWidth());

        paint.setColor(isPressed() ? pressedColor:getDefaultColor());

        rect.left = rect.top = paint.getStrokeWidth();
        rect.right = getWidth() - rect.left;
        rect.bottom = getHeight() - rect.top;

        if (virtualController.isArrowPreset()) {
            paint.setStyle(Paint.Style.FILL);
            int alpha = Color.alpha(normalColor);
            boolean tinted = tint != com.limelight.ui.ArrowTint.ORIGINAL;
            if (tinted) paint.setColor(isPressed() ? 0xE6000000 | tint.pressed : (alpha << 24) | tint.rest);
            else paint.setColor(isPressed() ? 0xAAF29ABB : Color.argb(alpha, 130, 130, 130));
            float radius = Math.min(rect.width(),rect.height()) / 2f;
            canvas.drawRoundRect(rect,radius,radius,paint);
            paint.setColor(tinted && isPressed() ? 0xFF251421 : 0xFFE0E0E0);
            paint.setTextSize(Math.min(getHeight() * .48f, getWidth() * 1.2f / Math.max(2,text.length())));
            canvas.drawText(text, rect.centerX(), rect.centerY() - (paint.ascent()+paint.descent())/2, paint);
            return;
        }
        //皮肤选择 官方皮肤
        if(virtualController.appearance().enableOnScreenStyleOfficial){
            paint.setStyle(Paint.Style.STROKE);
            //方形
            if(virtualController.appearance().enableKeyboardSquare){
                canvas.drawRect(rect,paint);
            }else{
                canvas.drawOval(rect, paint);
            }
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeWidth(getDefaultStrokeWidth()/2);
            canvas.drawText(text, getPercent(getWidth(), 50), getPercent(getHeight(), 63), paint);
            return;
        }
        //虚拟手柄皮肤
        if (icon != -1) {
            if (upIcon == null) upIcon = getContext().getDrawable(icon).mutate();
            if (isPressed() && iconPress != -1 && downIcon == null) {
                downIcon = getContext().getDrawable(iconPress).mutate();
            }
            Drawable d = isPressed() && downIcon != null ? downIcon : upIcon;
            int margin = Math.min(5, getCorrectWidth() / 4);
            d.setBounds(margin, margin, getWidth() - margin, getHeight() - margin);
            d.setAlpha(Color.alpha(normalColor));
            d.setColorFilter(tint.filter(isPressed()));
            d.draw(canvas);
        }else{
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(getDefaultStrokeWidth()/2);
            canvas.drawText(text, getPercent(getWidth(), 50), getPercent(getHeight(), 63), paint);
        }

        if (icon == -1) {
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawRect(rect,paint);
        }

    }

    private void onClickCallback() {
        _DBG("clicked");
        // notify listeners
        for (DigitalButtonListener listener : listeners) {
            listener.onClick();
        }

        virtualController.getHandler().removeCallbacks(longClickRunnable);
        virtualController.getHandler().postDelayed(longClickRunnable, timerLongClickTimeout);
    }

    private void onLongClickCallback() {
        _DBG("long click");
        // notify listeners
        for (DigitalButtonListener listener : listeners) {
            listener.onLongClick();
        }
    }

    private void onReleaseCallback() {
        _DBG("released");
        // notify listeners
        for (DigitalButtonListener listener : listeners) {
            listener.onRelease();
        }

        // We may be called for a release without a prior click
        virtualController.getHandler().removeCallbacks(longClickRunnable);
    }

    @Override
    public boolean onElementTouchEvent(MotionEvent event) {
        // get masked (not specific to a pointer) action
        float x = getX() + event.getX();
        float y = getY() + event.getY();
        int action = event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                movingButton = null;
                setPressed(true);
                onClickCallback();

                invalidate();

                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                checkMovementForAllButtons(x, y);

                return true;
            }
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP: {
                setPressed(false);
                onReleaseCallback();

                checkMovementForAllButtons(x, y);

                invalidate();

                return true;
            }
            default: {
            }
        }
        return true;
    }
}
