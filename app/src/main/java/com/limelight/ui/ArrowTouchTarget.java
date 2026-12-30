package com.limelight.ui;

/** A control that isn't a full rectangle. A finger in its empty corner belongs to whatever is below. */
public interface ArrowTouchTarget {
    /** Whether a finger here, in the view's own pixels, is on the control. */
    boolean hit(float x,float y);
}
