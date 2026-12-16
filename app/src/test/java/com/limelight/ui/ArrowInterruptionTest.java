package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import com.limelight.Game;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.binding.input.capture.InputCaptureProvider;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.nvstream.NvConnection;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.ArrowCoverLayout.Mode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Exercise the real stream event handlers without creating a video decoder or connecting to a PC. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w860dp-h780dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowInterruptionTest {
    private final List<String> sent = new ArrayList<>();
    private Game game;
    private View hold, latch;
    private VirtualController pad;
    private ArrowCoverController cover;
    private InputCaptureProvider capture;
    private ArrowKeySender sender;
    private ControllerHandler host;
    private void put(String key, Object value) { ReflectionHelpers.setField(game,key,value); }

    @Before public void load() {
        Activity ui=Robolectric.buildActivity(Activity.class).setup().visible().get();
        // Leave the app ID unset. Game attaches AppCompat and exits before decoder/network setup.
        game=Robolectric.buildActivity(Game.class).create().get();
        capture=mock(InputCaptureProvider.class);
        cover=mock(ArrowCoverController.class);
        host=mock(ControllerHandler.class);
        put("inputCaptureProvider",capture);
        put("arrowCoverController",cover);
        put("controllerHandler",host);
        sender=new ArrowKeySender((k,d,m) -> sent.add(k+":"+d));
        put("arrowKeySender",sender);
        new ArrowToolbarSettings(ui).setXboxPreset(true);
        ArrowBoard board=new ArrowBoard(ui,false,860,390,1);
        ArrowBoard.Item key=board.newButton();
        key.key=Key.OFF;
        key.shortcut=new ArrowShortcut("Run","Shift");
        key.behavior=Mode.HOLD;
        board.applyButton(board.count(),key);
        ArrowBoard.Item toggle=board.newButton();
        toggle.key=Key.A;
        toggle.behavior=Mode.TOGGLE;
        board.applyButton(board.count(),toggle);
        assertNull(board.save());
        FrameLayout panel=new FrameLayout(ui);
        ui.setContentView(panel);
        panel.layout(0,0,860,390);
        pad=new VirtualController(host,panel,ui);
        pad.setKeySender(sender);
        pad.refreshLayout();
        pad.show();
        panel.measure(View.MeasureSpec.makeMeasureSpec(860,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(390,View.MeasureSpec.EXACTLY));
        panel.layout(0,0,860,390);
        put("virtualController",pad);
        hold=panel.findViewWithTag("custom.0");
        latch=panel.findViewWithTag("custom.1");
    }
    private void touch(View target,int action) {
        MotionEvent event=MotionEvent.obtain(1,2,action,target.getWidth()/2f,target.getHeight()/2f,0);
        try {assertTrue(target.dispatchTouchEvent(event));} finally {event.recycle();}
    }
    private void engage() {
        touch(latch,0);touch(latch,1);
        assertTrue(latch.isSelected());
        touch(hold,0);
        pad.getControllerInputContext().leftStickX=12000;
        pad.sendControllerInputContext();
        assertEquals(Arrays.asList("160:3"),sent);
    }
    private void released() {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
        assertFalse(latch.isSelected());
        assertEquals(0,pad.getControllerInputContext().leftStickX);
        assertEquals(Arrays.asList("160:3","160:4"),sent);
        verify(cover,atLeastOnce()).releaseContacts();
        verify(host,atLeastOnce()).reportOscState(eq(0),eq((short)0),anyShort(),anyShort(),anyShort(),anyByte(),anyByte());
    }

    @Test public void callFocusLossReleasesControlsOnceAndRequiresFreshTouch() {
        engage();
        game.onWindowFocusChanged(false);
        game.onWindowFocusChanged(false);
        game.onWindowFocusChanged(true);
        released();
        verify(capture).onWindowFocusChanged(true);
        touch(hold,1);
        assertEquals(2,sent.size());
        touch(hold,0);touch(hold,1);
        assertEquals(Arrays.asList("160:3","160:4","160:3","160:4"),sent);
    }

    @Test public void backgroundReleasesHeldInputsAndDrainsPendingShortcuts() {
        engage();
        sender.tap(new short[]{65});
        sender.tap(new short[]{66});
        ReflectionHelpers.callInstanceMethod(game,"onPause");
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        assertFalse(latch.isSelected());
        assertEquals(Arrays.asList("160:3","65:3","160:4","65:4"),sent);
        verify(cover).releaseContacts();
    }

    @Test public void stopConnectionWithToggleOnClearsBothSurfacesEvenWhenAlreadyOffline() {
        engage();
        ReflectionHelpers.callInstanceMethod(game,"stopConnection");
        released();
        verify(cover).stop("Stream ended");
    }

    @Test public void connectionLostAfterFailureDialogStillReleasesToggles() {
        engage();
        put("displayedFailureDialog",true);
        game.connectionTerminated(-1);
        released();
        verify(cover).stop("Stream ended");
    }

    @Test public void returningFromKeyboardDoesNotReplayPendingText() {
        NvConnection conn=mock(NvConnection.class);
        PreferenceConfiguration prefs=PreferenceConfiguration.readPreferences(game);
        prefs.enableCommitText=true;
        put("prefConfig",prefs);
        put("conn",conn);
        put("connected",true);
        assertTrue(game.handleCommitText("before"));
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(game.handleCommitText("stale"));
        game.onWindowFocusChanged(false);
        game.onWindowFocusChanged(true);
        assertTrue(game.handleCommitText("after"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(120));
        verify(conn).sendUtf8Text("before");
        verify(conn,never()).sendUtf8Text("stale");
        verify(conn).sendUtf8Text("after");
    }
}
