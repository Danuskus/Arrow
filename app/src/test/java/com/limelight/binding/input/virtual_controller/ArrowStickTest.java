package com.limelight.binding.input.virtual_controller;

import android.app.Activity;
import android.app.Application;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.ui.ArrowToolbarSettings;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w820dp-h680dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowStickTest {
    private Activity activity;
    private VirtualController pad;
    private FrameLayout panel;
    private ControllerHandler handler;
    @Before public void open(){
        activity=Robolectric.buildActivity(Activity.class).setup().get();
        new ArrowToolbarSettings(activity).setXboxPreset(true);
        panel=new FrameLayout(activity);
        panel.layout(0,0,1000,600);
        handler=mock(ControllerHandler.class);
        pad=new VirtualController(handler,panel,activity);
        pad.refreshLayout();pad.show();
        panel.measure(View.MeasureSpec.makeMeasureSpec(1000,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(600,View.MeasureSpec.EXACTLY));
        panel.layout(0,0,1000,600);
    }
    @After public void close(){pad.hide();activity.finish();}
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void dpadDrawsEightDirectionsWithoutRepeatingPacketsAndReleasesOnCancel() {
        DigitalPad dpad = (DigitalPad) pad.getElements().get(2);
        int w = dpad.getWidth(), h = dpad.getHeight();
        android.graphics.Canvas canvas = new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(
                w, h, android.graphics.Bitmap.Config.ARGB_8888));
        int up=ControllerPacket.UP_FLAG, down=ControllerPacket.DOWN_FLAG;
        int left=ControllerPacket.LEFT_FLAG, right=ControllerPacket.RIGHT_FLAG;
        int[] flags = {up, up|right, right, right|down, down, down|left, left, left|up};
        for (int i = 0; i < flags.length; i++) {
            float x = w * ((flags[i] & left) != 0 ? .1f : (flags[i] & right) != 0 ? .9f : .5f);
            float y = h * ((flags[i] & up) != 0 ? .1f : (flags[i] & down) != 0 ? .9f : .5f);
            clearInvocations(handler);
            finger(dpad, i == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_MOVE, x, y, 1000+i*10);
            finger(dpad, MotionEvent.ACTION_MOVE, x, y, 1005+i*10);
            dpad.draw(canvas);
            assertEquals(flags[i], pad.inputContext.inputMap);
            verify(handler, times(1)).reportOscState(flags[i],(short)0,(short)0,(short)0,(short)0,(byte)0,(byte)0);
        }
        finger(dpad, MotionEvent.ACTION_CANCEL, 0, 0, 1100);
        dpad.draw(canvas);
        assertEquals(0, pad.inputContext.inputMap);
    }
    private void finger(View v,int action,float x,float y,long ms){
        MotionEvent event=MotionEvent.obtain(1000,ms,action,x,y,0);
        try {v.dispatchTouchEvent(event);} finally {event.recycle();}
    }
    @Test public void xboxAxesAreContinuousAcrossVerticalAndReturnToZero(){
        View stick=pad.getElements().get(0);
        finger(stick,0,110,110,1000);
        finger(stick,2,110,10,1050);
        verify(handler).reportOscState(0,(short)0,(short)32766,(short)0,(short)0,(byte)0,(byte)0);
        finger(stick,2,109.9f,10,1060);
        assertTrue(pad.inputContext.leftStickY>32000 && pad.inputContext.leftStickX<0);
        finger(stick,2,110.1f,10,1070);
        assertTrue(pad.inputContext.leftStickY>32000 && pad.inputContext.leftStickX>0);
        finger(stick,2,110,210,1080);
        assertEquals(-32766,pad.inputContext.leftStickY);
        finger(stick,2,210,10,1090);
        assertEquals(32766,Math.hypot(pad.inputContext.leftStickX,pad.inputContext.leftStickY),1.0);
        finger(stick,MotionEvent.ACTION_CANCEL,110,110,1100);
        assertFalse(stick.isPressed());
        assertEquals(0,pad.inputContext.leftStickY);assertEquals(0,pad.inputContext.leftStickX);
        finger(stick,0,110,110,1130);
        assertEquals(0,pad.inputContext.stickClicks);
    }
    @Test public void floatingTouchStartsAtZeroUsesEventClockAndSendsOnePacketPerChange(){
        AnalogStick stick=new AnalogStick(pad,activity,VirtualControllerElement.EID_RS,true);
        stick.layout(0,0,200,200);
        finger(stick,0,174,51,1000);
        assertEquals(0,pad.inputContext.rightStickX);
        finger(stick,2,170,51,1030);
        assertEquals(0,pad.inputContext.rightStickX);
        finger(stick,2,170,51,1160);
        assertTrue(pad.inputContext.rightStickX<0);
        clearInvocations(handler);
        finger(stick,2,174,200,1200);
        finger(stick,2,174,200,1201);
        verify(handler,times(1)).reportOscState(0,(short)0,(short)0,(short)0,(short)-32766,(byte)0,(byte)0);
        finger(stick,MotionEvent.ACTION_CANCEL,0,0,1210);
        assertEquals(0,pad.inputContext.rightStickY);
        finger(stick,0,15,150,1230);
        assertEquals(0,pad.inputContext.rightStickY);assertEquals(0,pad.inputContext.rightStickX);
        finger(stick,1,15,150,1240);
    }
    @Test public void dedicatedL3SurvivesStickDoubleTapAndRelease(){
        View stick=pad.getElements().get(0),l3=pad.getElements().get(9);
        finger(l3,0,10,10,1000);
        finger(stick,0,110,110,1030);
        finger(stick,1,110,110,1050);
        finger(stick,0,110,110,1150);
        assertEquals(ControllerPacket.LS_CLK_FLAG,pad.inputContext.stickClicks);
        finger(stick,1,110,110,1200);
        assertEquals(ControllerPacket.LS_CLK_FLAG,pad.inputContext.inputMap);
        assertEquals(0,pad.inputContext.stickClicks);
        finger(l3,1,10,10,1300);
        assertEquals(0,pad.inputContext.inputMap);
    }
    @Test public void slidingPastHiddenOrIndependentlyHeldButtonDoesNotPressOrReleaseIt(){
        VirtualControllerElement a=pad.getElements().get(3),b=pad.getElements().get(4);
        b.enabled=false;pad.show();
        finger(a,0,40,40,1000);finger(a,2,120,-40,1010);
        assertEquals(ControllerPacket.A_FLAG,pad.inputContext.inputMap);
        finger(a,1,120,-40,1020);
        b.enabled=true;pad.show();
        finger(b,0,40,40,1100);finger(a,0,40,40,1110);
        finger(a,2,120,-40,1120);finger(a,1,120,-40,1130);
        assertEquals(ControllerPacket.B_FLAG,pad.inputContext.inputMap);
        finger(b,1,40,40,1140);assertEquals(0,pad.inputContext.inputMap);
    }
}
