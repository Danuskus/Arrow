package com.limelight.ui;

import android.app.Application;
import android.view.MotionEvent;
import android.view.HapticFeedbackConstants;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import org.robolectric.Shadows;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="mdpi")
public class ArrowCoverPadTest {
    private ArrowCoverPad pad() {ArrowCoverPad p=new ArrowCoverPad(RuntimeEnvironment.getApplication(),(mask,events,max)->{});p.layout(0,0,400,400);return p;}
    private void touch(ArrowCoverPad p,int action,int[] ids,float... positions) {
        MotionEvent.PointerProperties[] properties=new MotionEvent.PointerProperties[ids.length];
        MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[ids.length];
        for(int i=0;i<ids.length;i++) {
            properties[i]=new MotionEvent.PointerProperties();properties[i].id=ids[i];properties[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            coords[i]=new MotionEvent.PointerCoords();coords[i].x=positions[i*2];coords[i].y=positions[i*2+1];coords[i].pressure=1;coords[i].size=1;
        }
        MotionEvent event=MotionEvent.obtain(10,20,action,ids.length,properties,coords,0,0,1,1,0,0,0,0);
        try {p.dispatchTouchEvent(event);} finally {event.recycle();}
    }
    @Test public void holdsTwoZonesAndOnlyReleasesTheLiftedPointer() {
        ArrowCoverPad p=pad();touch(p,0,new int[]{7},100,100);
        touch(p,5|(1<<8),new int[]{7,9},100,100,100,300);assertEquals(10,p.heldMask());
        touch(p,6,new int[]{7,9},100,100,100,300);assertEquals(8,p.heldMask());
        touch(p,1,new int[]{9},100,300);assertEquals(0,p.heldMask());
    }
    @Test public void cancelHidingAndResizingReleaseEveryZone() {
        ArrowCoverPad p=pad();touch(p,0,new int[]{0},300,300);assertEquals(4,p.heldMask());
        touch(p,3,new int[]{0},300,300);assertEquals(0,p.heldMask());
        touch(p,0,new int[]{0},300,300);p.setEnabled(false);assertEquals(0,p.heldMask());
        p.setEnabled(true);touch(p,0,new int[]{0},100,100);p.layout(0,0,500,300);assertEquals(0,p.heldMask());
    }
    @Test public void twoFingersOnOneZoneKeepItDownUntilBothLift() {
        ArrowCoverContacts contacts=new ArrowCoverContacts();contacts.move(2,0);contacts.move(3,0);
        contacts.up(2);assertEquals(1,contacts.mask());contacts.up(3);assertEquals(0,contacts.mask());
    }
    @Test public void allFourZonesCanBeHeldAndSlidingOutsideReleases() {
        ArrowCoverContacts contacts=new ArrowCoverContacts();for(int i=0;i<4;i++) contacts.move(i,i);
        assertEquals(15,contacts.mask());contacts.move(3,-1);assertEquals(7,contacts.mask());contacts.clear();assertEquals(0,contacts.mask());
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void padRendersDarkTranslucentZones() throws Exception {
        ArrowCoverPad p=pad();
        android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(400,400,android.graphics.Bitmap.Config.ARGB_8888);
        p.draw(new android.graphics.Canvas(bitmap));
        assertEquals(0xFF333333,bitmap.getPixel(50,50));
        assertEquals(0xFF000000,bitmap.getPixel(200,200));
        java.io.File file=new java.io.File("build/arrow-cover-preview.png");file.getParentFile().mkdirs();
        try(java.io.FileOutputStream output=new java.io.FileOutputStream(file)){bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,output);}
    }

    @Test public void leftHandOnCoverRightCanHoldBumperWithOppositeTrigger() {
        ArrowCoverPad p=pad();
        touch(p,0,new int[]{3},300,100);
        assertEquals(1,p.heldMask());
        touch(p,5|(1<<8),new int[]{3,7},300,100,100,300);
        assertEquals(9,p.heldMask());
        touch(p,6,new int[]{3,7},300,100,100,300);
        assertEquals(8,p.heldMask());
        touch(p,1,new int[]{7},100,300);
        assertEquals(0,p.heldMask());
    }

    @Test public void remappedHoldsReleaseIndependentlyAndNeverRepeatHapticsWhileHeld() {
        ArrowCoverLayout layout = new ArrowCoverLayout();
        layout.pads[0].key = Key.A;
        layout.pads[1].key = Key.A;
        int[] output = {0};
        ArrowCoverPad p = new ArrowCoverPad(RuntimeEnvironment.getApplication(),
                (m,e,max)->output[0]=m, s->fail(), layout);
        p.layout(0,0,400,400);
        touch(p,0,new int[]{7},300,100);
        assertEquals(Key.A.mask(),output[0]);
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY,Shadows.shadowOf(p).lastHapticFeedbackPerformed());
        p.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        touch(p,2,new int[]{7},310,110);
        assertEquals(HapticFeedbackConstants.LONG_PRESS,Shadows.shadowOf(p).lastHapticFeedbackPerformed());
        touch(p,5|(1<<8),new int[]{7,9},310,110,100,100);
        touch(p,6,new int[]{7,9},310,110,100,100);
        assertEquals(Key.A.mask(),output[0]);
        p.apply(new ArrowCoverLayout());
        assertEquals(0,output[0]);
        touch(p,2,new int[]{9},100,105);
        assertEquals(0,output[0]);
        touch(p,0,new int[]{5},100,105);
        assertEquals(Key.RB.mask(),output[0]);
    }

    @Test public void savedShortcutOnlyFiresOnFreshPressAndHapticsCanBeDisabled() {
        ArrowCoverLayout layout = new ArrowCoverLayout();
        layout.pads[0].shortcut = new ArrowShortcut("Map","Shift+Tab");
        layout.haptics = false;
        java.util.List<String> tapped = new java.util.ArrayList<>();
        ArrowCoverPad p = new ArrowCoverPad(RuntimeEnvironment.getApplication(),
                (m,e,max)->{},s->tapped.add(s.chord),layout);
        p.layout(0,0,400,400);
        p.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        touch(p,0,new int[]{2},100,100);
        touch(p,2,new int[]{2},300,100);
        touch(p,1,new int[]{2},300,100);
        assertTrue(tapped.isEmpty());
        touch(p,0,new int[]{2},300,100);
        touch(p,2,new int[]{2},301,100);
        touch(p,1,new int[]{2},301,100);
        assertEquals(java.util.Collections.singletonList("Shift+Tab"), tapped);
        assertEquals(HapticFeedbackConstants.LONG_PRESS,Shadows.shadowOf(p).lastHapticFeedbackPerformed());
    }
}
