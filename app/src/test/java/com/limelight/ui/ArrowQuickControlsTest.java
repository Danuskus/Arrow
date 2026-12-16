package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.limelight.R;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class, qualifiers = "mdpi")
public class ArrowQuickControlsTest {
    private ActivityController<Activity> controller;
    private Activity activity;
    private FrameLayout root;
    private ArrowQuickControls controls;
    private final AtomicInteger menus = new AtomicInteger();
    private final AtomicInteger keyboards = new AtomicInteger();
    private final AtomicInteger streamTouches = new AtomicInteger();

    @Before public void setUp() {
        controller = Robolectric.buildActivity(Activity.class).setup().visible();
        activity = controller.get();
        activity.getSharedPreferences("arrow_quick_controls", Context.MODE_PRIVATE).edit().clear().commit();
        root = new FrameLayout(activity);
        View stream = new View(activity);
        stream.setOnTouchListener((v,e) -> { streamTouches.incrementAndGet(); return true; });
        root.addView(stream, new FrameLayout.LayoutParams(-1,-1));
        activity.setContentView(root);
        addControls();
        layout(1000,600);
    }

    private void addControls() {
        controls = new ArrowQuickControls(activity);
        controls.setActions(menus::incrementAndGet, keyboards::incrementAndGet);
        root.addView(controls, new FrameLayout.LayoutParams(-2,-2));
    }
    private void layout(int width,int height) {
        // Keep the Activity's subsequent layout pass at the requested test size.
        root.setLayoutParams(new FrameLayout.LayoutParams(width,height));
        root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        root.layout(0,0,width,height);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
    private void event(View view,int action,float x,float y,long time) {
        MotionEvent e=MotionEvent.obtain(100,time,action,x,y,0);
        try { view.dispatchTouchEvent(e); } finally { e.recycle(); }
    }
    private void tap(View target) {
        int[] targetPosition=new int[2],rootPosition=new int[2];
        target.getLocationOnScreen(targetPosition);root.getLocationOnScreen(rootPosition);
        float x=targetPosition[0]-rootPosition[0]+target.getWidth()/2f;
        float y=targetPosition[1]-rootPosition[1]+target.getHeight()/2f;
        event(root,MotionEvent.ACTION_DOWN,x,y,100);
        event(root,MotionEvent.ACTION_UP,x,y,120);
        // Android posts the click callback; let the main looper deliver it.
        Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
    @After public void tearDown() { controller.close(); }

    private void waitForHold() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(
                Duration.ofMillis(ViewConfiguration.getLongPressTimeout() + 50));
    }

    @Test public void holdingGripShrinksHitAreaAndReopenRestoresActionsWithoutExtraClicks() {
        View handle = controls.findViewById(R.id.arrow_control_handle);
        int width = controls.getWidth();
        float x = controls.getX() + 24, y = controls.getY() + 24;
        controls.setActiveStates(true, true);
        event(root, MotionEvent.ACTION_DOWN, x, y, 100);
        waitForHold();
        layout(1000, 600);
        assertEquals(48, controls.getWidth());
        assertEquals(48, controls.getHeight());
        assertFalse(controls.findViewById(R.id.arrow_settings).isShown());
        assertFalse(controls.findViewById(R.id.arrow_menu).isShown());
        assertTrue(handle.isShown());
        assertTrue(controls.getAlpha() > 0f && controls.getAlpha() < .5f);
        // The same finger may drift after the long press fires.
        event(root, MotionEvent.ACTION_MOVE, x - 70, y + 60, 1100);
        event(root, MotionEvent.ACTION_UP, x - 70, y + 60, 1200);
        layout(1000, 600);
        assertEquals(48, controls.getWidth());
        assertEquals(0, streamTouches.get());
        // Tap inside the former strip, away from the remaining handle.
        event(root, MotionEvent.ACTION_DOWN, x + 60, y, 1300);
        event(root, MotionEvent.ACTION_UP, x + 60, y, 1350);
        assertEquals(2, streamTouches.get());
        tap(handle);
        layout(1000, 600);
        assertEquals(width, controls.getWidth());
        assertEquals(1f, controls.getAlpha(), .01f);
        assertTrue(controls.findViewById(R.id.arrow_cover).isSelected());
        assertTrue(controls.findViewById(R.id.arrow_zoom).isSelected());
        assertEquals(0, menus.get());
        tap(controls.findViewById(R.id.arrow_menu));
        assertEquals(1, menus.get());
        assertEquals(2, streamTouches.get());
    }

    @Test public void slowDragAndInterruptedHoldsNeverCollapse() {
        View handle = controls.findViewById(R.id.arrow_control_handle);
        int width = controls.getWidth();
        event(handle, MotionEvent.ACTION_DOWN, 500, 100, 100);
        event(handle, MotionEvent.ACTION_MOVE, 380, 140, 180);
        waitForHold();
        event(handle, MotionEvent.ACTION_UP, 380, 140, 1100);
        assertTrue(controls.getX() < 1000 - width - 100);
        event(handle, MotionEvent.ACTION_DOWN, 10, 10, 1200);
        event(handle, MotionEvent.ACTION_CANCEL, 10, 10, 1250);
        waitForHold();
        event(handle, MotionEvent.ACTION_DOWN, 10, 10, 2200);
        controls.setVisibility(View.GONE);
        controls.setVisibility(View.VISIBLE);
        waitForHold();
        event(handle, MotionEvent.ACTION_DOWN, 10, 10, 3200);
        root.removeView(controls);
        addControls();
        waitForHold();
        layout(1000, 600);
        assertFalse(new ArrowToolbarSettings(activity).prefs.getBoolean("collapsed", false));
        assertEquals(width, controls.getWidth());
        assertFalse(handle.isPressed());
    }

    @Test public void compactGripMovesBrightensAndSurvivesReloadAndResize() {
        View handle = controls.findViewById(R.id.arrow_control_handle);
        assertTrue(handle.performLongClick());
        controls.reload();
        layout(1000, 600);
        assertEquals(48, controls.getWidth());
        event(handle, MotionEvent.ACTION_DOWN, 800, 50, 100);
        assertEquals(1f, controls.getAlpha(), .01f);
        event(handle, MotionEvent.ACTION_MOVE, 450, 220, 150);
        waitForHold();
        event(handle, MotionEvent.ACTION_UP, 450, 220, 1200);
        assertTrue(controls.getAlpha() < .5f);
        float x = controls.getX(), y = controls.getY();
        root.removeView(controls);
        addControls();
        layout(1000, 600);
        assertEquals(48, controls.getWidth());
        assertEquals(x, controls.getX(), 1f);
        assertEquals(y, controls.getY(), 1f);
        layout(240, 180);
        tap(controls.findViewById(R.id.arrow_control_handle));
        layout(240, 180);
        assertTrue(controls.getWidth() > 48);
        assertTrue(controls.getX() + controls.getWidth() <= 240);
        assertTrue(controls.getY() > 20 && controls.getY() + controls.getHeight() <= 180);
        assertTrue(controls.findViewById(R.id.arrow_settings).isShown());
    }

    private TextView findText(View view, String text) {
        if (view instanceof TextView && text.contentEquals(((TextView) view).getText())) return (TextView) view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView result = findText(group.getChildAt(i), text);
                if (result != null) return result;
            }
        }
        return null;
    }

    @Test public void numberedPinsAndCycleAreIndependentOfKeyboardSlots() {
        ArrowToolbarSettings settings=new ArrowToolbarSettings(activity);
        java.util.List<ArrowShortcut> existing=new java.util.ArrayList<>();
        for (int n=1;n<=8;n++)existing.add(new ArrowShortcut("Key "+n,"F"+n));
        settings.save(existing);
        for(int i=0;i<8;i++)settings.setVisible("slot"+i,false);
        settings.setVisible("monitors",true);
        settings.setVisible("monitor1",true);settings.setVisible("monitor2",true);
        java.util.List<String> actions=new java.util.ArrayList<>();
        controls.setActionListener((action,shortcut)->actions.add(action));
        controls.reload();controls.setNextMonitor(3);layout(1000,600);
        assertTrue(actions.isEmpty());
        View cycle=controls.findViewWithTag("monitors");
        assertTrue(cycle.getContentDescription().toString().contains("3"));
        tap(cycle);cycle.performLongClick();
        tap(controls.findViewWithTag("monitor1"));tap(controls.findViewWithTag("monitor2"));
        assertEquals(java.util.Arrays.asList("cycle","monitors","monitor1","monitor2"),actions);
        assertEquals(8,settings.shortcuts().size());
    }

    @Test public void toolbarGearNoLongerDuplicatesKeyboardEditor(){
        controls.findViewById(R.id.arrow_settings).performClick();
        View gear=ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView();
        assertNull(findText(gear,activity.getString(R.string.ar_add)));
        assertNotNull(findText(gear,activity.getString(R.string.ar_order)));
    }

    @Test public void menuAndKeyboardTapsCallOnlyTheirActionAndDoNotReachTheStream() {
        tap(controls.findViewById(R.id.arrow_menu));
        assertEquals(1,menus.get()); assertEquals(0,keyboards.get());
        tap(controls.findViewById(R.id.arrow_keyboard));
        assertEquals(1,menus.get()); assertEquals(1,keyboards.get());
        assertEquals(0,streamTouches.get());
    }

    @Test public void touchesOutsideToolbarStillReachTheStream() {
        event(root,MotionEvent.ACTION_DOWN,30,300,100);
        event(root,MotionEvent.ACTION_UP,30,300,120);
        assertEquals(2,streamTouches.get()); assertEquals(0,menus.get()); assertEquals(0,keyboards.get());
    }

    @Test public void draggingHandleMovesStripAndRestoresPositionInNewInstance() {
        View handle=controls.findViewById(R.id.arrow_control_handle);
        float oldX=controls.getX();
        event(handle,MotionEvent.ACTION_DOWN,500,100,100);
        event(handle,MotionEvent.ACTION_MOVE,250,240,200);
        event(handle,MotionEvent.ACTION_UP,250,240,220);
        assertTrue("Drag from "+oldX+" to "+controls.getX()+" in "+root.getWidth(),controls.getX()<oldX-100);
        assertEquals(0,menus.get()); assertEquals(0,keyboards.get());
        float savedX=controls.getX(),savedY=controls.getY();
        root.removeView(controls); addControls(); layout(1000,600);
        assertEquals(savedX,controls.getX(),1f); assertEquals(savedY,controls.getY(),1f);
    }

    @Test public void cancelledDragDoesNotActivateAnythingOrPersistAnAccidentalPosition() {
        View handle=controls.findViewById(R.id.arrow_control_handle);
        float oldX=controls.getX(),oldY=controls.getY();
        event(handle,MotionEvent.ACTION_DOWN,500,100,100);
        event(handle,MotionEvent.ACTION_MOVE,200,300,180);
        event(handle,MotionEvent.ACTION_CANCEL,200,300,200);
        assertEquals(oldX,controls.getX(),1f); assertEquals(oldY,controls.getY(),1f);
        assertFalse(handle.isPressed()); assertEquals(0,menus.get()); assertEquals(0,keyboards.get());
    }

    @Test public void resizeAndResetKeepWholeStripInsideTheWindow() {
        View handle=controls.findViewById(R.id.arrow_control_handle);
        event(handle,MotionEvent.ACTION_DOWN,500,100,100);
        event(handle,MotionEvent.ACTION_MOVE,450,500,180);
        event(handle,MotionEvent.ACTION_UP,450,500,200);
        layout(240,180);
        assertTrue(controls.getX()>=0); assertTrue(controls.getY()>=0);
        assertTrue(controls.getX()+controls.getWidth()<=240);
        assertTrue(controls.getY()+controls.getHeight()<=180);
        handle.performClick();
        assertTrue(controls.getY()<40);
        assertFalse(activity.getSharedPreferences("arrow_quick_controls",Context.MODE_PRIVATE).contains("x"));
    }

    @Test public void optionsAndCustomShortcutPersistWithoutExecutingDuringEditing() {
        ArrowToolbarSettings settings=new ArrowToolbarSettings(activity);
        settings.setVisible("keyboard",false);
        settings.setVisible("zoom",false);
        settings.save(java.util.Arrays.asList(new ArrowShortcut("Tasks","Ctrl+Shift+Esc")));
        controls.reload();layout(1000,600);
        assertNull(controls.findViewById(R.id.arrow_keyboard));
        assertNull(controls.findViewById(R.id.arrow_zoom));
        assertNotNull(controls.findViewById(R.id.arrow_menu));
        assertNotNull(controls.findViewById(R.id.arrow_settings));
        java.util.List<String> sent=new java.util.ArrayList<>();
        controls.setActionListener((action,shortcut)->{if(shortcut!=null) sent.add(shortcut.chord);});
        assertEquals(0,sent.size());
        tap(controls.findViewWithTag("Ctrl+Shift+Esc"));
        assertEquals(java.util.Arrays.asList("Ctrl+Shift+Esc"),sent);
        root.removeView(controls);addControls();layout(1000,600);
        assertNull(controls.findViewById(R.id.arrow_keyboard));
        assertNotNull(controls.findViewWithTag("Ctrl+Shift+Esc"));
    }

    @Test public void fullToolbarFitsNarrowWindowAndKeepsSettingsReachable() {
        ArrowToolbarSettings settings=new ArrowToolbarSettings(activity);
        java.util.List<ArrowShortcut> keys=new java.util.ArrayList<>();
        for(int i=1;i<=8;i++) keys.add(new ArrowShortcut("Key "+i,"F"+i));
        settings.save(keys);controls.reload();layout(240,180);
        assertTrue(controls.getX()+controls.getWidth()<=240);
        View gear=controls.findViewById(R.id.arrow_settings);
        assertEquals(48,gear.getWidth());
        assertTrue(gear.getRight()<=controls.getWidth());
    }

    @Test public void settingsIconFitsAndPadProvidesAlternateAccess(){
        android.widget.ImageButton gear=controls.findViewById(R.id.arrow_settings);
        assertTrue(gear.getDrawable().getIntrinsicWidth()<=gear.getWidth()-gear.getPaddingLeft()-gear.getPaddingRight());
        new ArrowToolbarSettings(activity).setVisible("gamepad",true);
        controls.reload();layout(1000,600);
        java.util.List<String> actions=new java.util.ArrayList<>();
        controls.setActionListener((action,key)->actions.add(action));
        assertTrue(controls.findViewById(R.id.arrow_gamepad).performLongClick());
        assertEquals(java.util.Arrays.asList("controller_options"),actions);
    }
}
