package com.limelight.utils;

import android.view.MotionEvent;

/** Remembers which fingers and pens landed on the picture. Only those can act on the desktop, until they lift. */
public final class PictureTouch {
    /** Whether a position in the event's own coordinates is on the picture. */
    public interface Picture { boolean contains(float x, float y); }

    private int fingers;

    /** Touching, as opposed to hovering, scrolling or a mouse button. */
    public static boolean contact(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return false;
        }
    }

    /** The part of this event that belongs to the picture. See {@link PointerSplit#of} for who recycles it. */
    public MotionEvent on(MotionEvent event, Picture picture) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            int index = event.getActionIndex(), bit = 1 << event.getPointerId(index);
            if (action == MotionEvent.ACTION_DOWN) fingers = 0;
            if (picture.contains(event.getX(index), event.getY(index))) fingers |= bit;
            else fingers &= ~bit;
        }
        return PointerSplit.of(event, fingers);
    }
}
