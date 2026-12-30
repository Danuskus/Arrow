package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import androidx.core.util.Consumer;

/** Releasing one zone preserves the others, including multiple fingers on the same pad. */
public final class ArrowCoverPad extends View {
    public interface Listener { void onState(int mask, int eventCount, int maxContacts); }
    private final ArrowCoverContacts contacts = new ArrowCoverContacts();
    private final RectF[] zones = new RectF[ArrowCoverLayout.COUNT];
    private final ArrowButtonFace face;
    private ArrowButtonInput input;
    private final ArrowKeySender keys;
    private final Listener listener;
    private final Consumer<ArrowShortcut> shortcut;
    private ArrowCoverLayout layout;
    private int events, maxContacts;
    private boolean waitForDown = true;
    // The physical cover reflects X. Try mode on the inner screen keeps the player's view.
    private final boolean mirrored;

    public ArrowCoverPad(Context context, Listener listener) {
        this(context, listener, s -> {}, ArrowCoverLayout.load(context));
    }
    ArrowCoverPad(Context context, Listener listener, Consumer<ArrowShortcut> shortcut, ArrowCoverLayout layout) {
        this(context,listener,shortcut,layout,null);
    }
    ArrowCoverPad(Context context, Listener listener, Consumer<ArrowShortcut> shortcut, ArrowCoverLayout layout,ArrowKeySender keys){
        this(context,listener,shortcut,layout,keys,true);
    }
    ArrowCoverPad(Context context, Listener listener, Consumer<ArrowShortcut> shortcut, ArrowCoverLayout layout,
                  ArrowKeySender keys,boolean mirrored){
        super(context);
        this.mirrored=mirrored;
        this.keys=keys;
        this.face=new ArrowButtonFace(context);
        this.listener = listener;
        this.shortcut = shortcut;
        this.layout = layout;
        input=new ArrowButtonInput(layout.pads,keys,shortcut,this::emit);
        setClickable(true);
        setFocusable(false);
        setBackgroundColor(0xff000000);
        resizeZones();
    }

    java.util.List<String> held(){return input.held();}
    private void emit(){
        listener.onState(input.mask(),events,maxContacts);
        invalidate();
    }
    void apply(ArrowCoverLayout updated) {
        release();
        layout = updated;
        input=new ArrowButtonInput(layout.pads,keys,shortcut,this::emit);
        resizeZones();
        invalidate();
    }
    private void resizeZones() {
        StringBuilder description = new StringBuilder("Cover controls.");
        for (int i=0; i<zones.length; i++) {
            zones[i] = layout.pads[i].box(getWidth(),getHeight(),mirrored);
            if(layout.pads[i].enabled())description.append(" ").append(i+1).append(" ").append(layout.pads[i].label()).append(".");
        }
        setContentDescription(description.toString());
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w,h,ow,oh);
        resizeZones();
        release();
    }
    int zone(float x,float y) {
        for (int i=0; i<zones.length; i++) {
            ArrowCoverLayout.Pad pad = layout.pads[i];
            if (pad.enabled() && pad.contains(zones[i],x,y)) return i;
        }
        return -1;
    }
    public int heldMask() { return contacts.mask(); }
    public void release() {
        waitForDown = true;
        contacts.clear();
        input.clear();
        invalidate();
        listener.onState(0,events,maxContacts);
    }
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) release();
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return true;
        int action = event.getActionMasked();
        if (waitForDown && action != MotionEvent.ACTION_DOWN) return true;
        events++;
        maxContacts = Math.max(maxContacts,event.getPointerCount());
        int index = event.getActionIndex();
        int before = contacts.mask();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                waitForDown = false;
                contacts.clear();
                // Fall through for the first contact.
            case MotionEvent.ACTION_POINTER_DOWN:
                int hit = zone(event.getX(index),event.getY(index));
                contacts.move(event.getPointerId(index),hit);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i=0; i<event.getPointerCount(); i++) {
                    int next = zone(event.getX(i),event.getY(i));
                    // A slide can change game buttons, but can never fire a keyboard command.
                    if (next >= 0 && !layout.pads[next].canSlide() && !contacts.owns(event.getPointerId(i),next)) next = -1;
                    contacts.move(event.getPointerId(i),next);
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                contacts.up(event.getPointerId(index));
                break;
            case MotionEvent.ACTION_UP:
                contacts.clear();
                waitForDown=true;
                performClick();
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_OUTSIDE:
                release();
                return true;
        }
        int held = contacts.mask();
        for(int n=0;n<zones.length;n++)if(((before^held)&(1<<n))!=0)input.touch(n,(held&(1<<n))!=0);
        listener.onState(input.mask(),events,maxContacts);
        if (layout.haptics && (held & ~before) != 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        if (held != before) invalidate();
        return true;
    }
    @Override public boolean performClick() {super.performClick();return true;}
    @Override protected void onDetachedFromWindow() {release();super.onDetachedFromWindow();}
    @Override protected void onWindowVisibilityChanged(int visibility) {super.onWindowVisibilityChanged(visibility);if(visibility!=VISIBLE) release();}
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for(int i=0;i<zones.length;i++){
            ArrowCoverLayout.Pad pad=layout.pads[i];
            if(pad.enabled())face.draw(canvas,pad,zones[i],input.active(i),true);
        }
    }
}
