package com.limelight.binding.input;

import com.limelight.nvstream.input.ControllerPacket;
import org.junit.Test;
import static org.junit.Assert.*;

public class ArrowControllerOverlayTest {
    @Test public void remappedButtonsAndDigitalTriggerCanCoexist() {
        ArrowControllerOverlay overlay = new ArrowControllerOverlay();
        overlay.update(true,ArrowControllerOverlay.Key.A.mask() | ArrowControllerOverlay.Key.RS.mask()
                | ArrowControllerOverlay.Key.UP.mask() | ArrowControllerOverlay.Key.RT.mask());
        assertEquals(ControllerPacket.A_FLAG | ControllerPacket.RS_CLK_FLAG | ControllerPacket.UP_FLAG,
                overlay.get().buttons);
        assertEquals(0,overlay.get().leftTrigger);
        assertEquals(255,overlay.get().rightTrigger);
        overlay.update(false,-1);
        assertEquals(0,overlay.get().buttons);
        assertEquals(0,overlay.get().rightTrigger);
    }
    @Test public void releasingCoverDoesNotReleaseOtherSources() {
        ArrowControllerOverlay overlay=new ArrowControllerOverlay();
        int underlying=ControllerPacket.A_FLAG|ControllerPacket.LB_FLAG;
        overlay.update(true,15);ArrowControllerOverlay.State held=overlay.get();
        assertEquals(underlying|ControllerPacket.RB_FLAG,held.buttons(underlying));
        assertEquals(255,held.left((byte)200)&255);assertEquals(255,held.right((byte)75)&255);
        overlay.update(true,0);assertEquals(underlying,overlay.get().buttons(underlying));
        assertEquals(200,overlay.get().left((byte)200)&255);
        overlay.update(false,15);assertEquals(underlying,overlay.get().buttons(underlying));
        assertEquals(75,overlay.get().right((byte)75)&255);
    }
    @Test public void individualPadsMapToCorrectGamepadControl() {
        ArrowControllerOverlay overlay=new ArrowControllerOverlay();overlay.update(true,1);
        assertEquals(ControllerPacket.LB_FLAG,overlay.get().buttons);assertEquals(0,overlay.get().leftTrigger);
        overlay.update(true,2);assertEquals(ControllerPacket.RB_FLAG,overlay.get().buttons);
        overlay.update(true,4);assertEquals(255,overlay.get().leftTrigger);assertEquals(0,overlay.get().rightTrigger);
        overlay.update(true,8);assertEquals(255,overlay.get().rightTrigger);assertEquals(0,overlay.get().leftTrigger);
    }
}
