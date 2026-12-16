package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.os.Binder;
import androidx.core.util.Consumer;
import androidx.window.area.*;
import androidx.window.java.area.WindowAreaControllerCallbackAdapter;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,shadows={com.limelight.shadows.ShadowMoonBridge.class})
@androidx.annotation.OptIn(markerClass=androidx.window.core.ExperimentalWindowApi.class)
public class ArrowCoverControllerTest {
    @SuppressWarnings("unchecked")
    private ArrowCoverController controller(Activity activity,ArrowCoverController.Sink sink,WindowAreaControllerCallbackAdapter adapter) {
        ArgumentCaptor<Consumer<List<WindowAreaInfo>>> listener=ArgumentCaptor.forClass(Consumer.class);
        ArrowCoverController result=new ArrowCoverController(activity,sink,adapter);
        verify(adapter).addWindowAreaInfoListListener(any(),listener.capture());
        WindowAreaInfo area=mock(WindowAreaInfo.class);WindowAreaCapability capability=mock(WindowAreaCapability.class);
        when(area.getType()).thenReturn(WindowAreaInfo.Type.TYPE_REAR_FACING);
        when(area.getToken()).thenReturn(new Binder());
        when(area.getCapability(any())).thenReturn(capability);
        when(capability.getStatus()).thenReturn(WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE);
        listener.getValue().accept(Arrays.asList(area));return result;
    }
    private WindowAreaPresentationSessionCallback request(ArrowCoverController cover,WindowAreaControllerCallbackAdapter adapter) {
        cover.toggle();ArgumentCaptor<WindowAreaPresentationSessionCallback> cb=ArgumentCaptor.forClass(WindowAreaPresentationSessionCallback.class);
        verify(adapter).presentContentOnWindowArea(any(),any(),any(),cb.capture());return cb.getValue();
    }
    @Test public void tutorialRequiresAnActualRearPresentationCapability() {
        WindowAreaInfo area=mock(WindowAreaInfo.class);
        WindowAreaCapability capability=mock(WindowAreaCapability.class);
        when(area.getCapability(any())).thenReturn(capability);
        when(capability.getStatus()).thenReturn(WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE);
        assertFalse(ArrowCoverController.supportsPresentation(java.util.Collections.emptyList()));
        assertFalse(ArrowCoverController.supportsPresentation(Arrays.asList(area)));
        when(area.getType()).thenReturn(WindowAreaInfo.Type.TYPE_REAR_FACING);
        assertTrue(ArrowCoverController.supportsPresentation(Arrays.asList(area)));
        when(capability.getStatus()).thenReturn(WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNAVAILABLE);
        assertTrue(ArrowCoverController.supportsPresentation(Arrays.asList(area)));
        when(capability.getStatus()).thenReturn(WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNSUPPORTED);
        assertFalse(ArrowCoverController.supportsPresentation(Arrays.asList(area)));
    }

    @Test public void lateSessionIsClosedAfterUserCancelsPendingRequest() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        ArrowCoverController.Sink sink=mock(ArrowCoverController.Sink.class);
        WindowAreaControllerCallbackAdapter adapter=mock(WindowAreaControllerCallbackAdapter.class);
        ArrowCoverController cover=controller(activity,sink,adapter);
        WindowAreaPresentationSessionCallback callback=request(cover,adapter);
        cover.stop("Cancelled");clearInvocations(sink);
        WindowAreaSessionPresenter session=mock(WindowAreaSessionPresenter.class);callback.onSessionStarted(session);
        verify(session).close();verify(sink,never()).onInput(eq(true),anyInt());assertFalse(cover.active());cover.close();
    }
    @Test public void hidingAndClosingPanelReleaseInputAndDetachListener() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        ArrowCoverController.Sink sink=mock(ArrowCoverController.Sink.class);
        WindowAreaControllerCallbackAdapter adapter=mock(WindowAreaControllerCallbackAdapter.class);
        ArrowCoverController cover=controller(activity,sink,adapter);
        WindowAreaPresentationSessionCallback callback=request(cover,adapter);
        WindowAreaSessionPresenter session=mock(WindowAreaSessionPresenter.class);
        when(session.getContext()).thenReturn(activity);when(session.getWindow()).thenReturn(activity.getWindow());
        callback.onSessionStarted(session);assertTrue(cover.active());clearInvocations(sink);
        callback.onContainerVisibilityChanged(false);verify(sink,atLeastOnce()).onInput(true,0);
        cover.close();verify(sink,atLeastOnce()).onInput(false,0);verify(session).close();
        verify(adapter).removeWindowAreaInfoListListener(any());assertFalse(cover.active());
    }
    @Test public void disconnectWithHeldCoverTriggerReleasesAndIgnoresOldSurface() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        ArrowCoverController.Sink sink = mock(ArrowCoverController.Sink.class);
        WindowAreaControllerCallbackAdapter adapter = mock(WindowAreaControllerCallbackAdapter.class);
        ArrowCoverController cover = controller(activity,sink,adapter);
        WindowAreaPresentationSessionCallback callback = request(cover,adapter);
        WindowAreaSessionPresenter session = mock(WindowAreaSessionPresenter.class);
        when(session.getContext()).thenReturn(activity);
        callback.onSessionStarted(session);
        ArgumentCaptor<android.view.View> content = ArgumentCaptor.forClass(android.view.View.class);
        verify(session).setContentView(content.capture());
        ArrowCoverPad pad = (ArrowCoverPad)((android.view.ViewGroup)content.getValue()).getChildAt(2);
        pad.layout(0,0,400,400);
        android.view.MotionEvent down = android.view.MotionEvent.obtain(1,10,0,300,300,0);
        try { pad.dispatchTouchEvent(down); } finally { down.recycle(); }
        verify(sink).onInput(true,com.limelight.binding.input.ArrowControllerOverlay.Key.LT.mask());
        clearInvocations(sink);
        cover.stop("Stream ended");
        assertEquals(0,pad.heldMask());
        assertFalse(pad.isEnabled());
        verify(sink,atLeastOnce()).onInput(false,0);
        verify(session).close();
        clearInvocations(sink);
        callback.onContainerVisibilityChanged(true);
        touch(pad,0);
        verify(sink,never()).onInput(eq(true),anyInt());
        cover.close();
        activity.finish();
    }

    @Test public void liveEditClearsHeldButtonsAndRearmsOnlyOnNewTouch() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        ArrowCoverController.Sink sink = mock(ArrowCoverController.Sink.class);
        WindowAreaControllerCallbackAdapter adapter = mock(WindowAreaControllerCallbackAdapter.class);
        ArrowCoverController cover = controller(activity,sink,adapter);
        WindowAreaPresentationSessionCallback callback = request(cover,adapter);
        WindowAreaSessionPresenter session = mock(WindowAreaSessionPresenter.class);
        when(session.getContext()).thenReturn(activity);
        callback.onSessionStarted(session);
        ArgumentCaptor<android.view.View> content = ArgumentCaptor.forClass(android.view.View.class);
        verify(session).setContentView(content.capture());
        ArrowCoverPad pad = (ArrowCoverPad)((android.view.ViewGroup)content.getValue()).getChildAt(2);
        pad.layout(0,0,400,400);
        touch(pad,0);
        verify(sink).onInput(true,1);
        clearInvocations(sink);
        cover.showEditor();
        assertFalse(pad.isEnabled());
        verify(sink,atLeastOnce()).onInput(true,0);
        callback.onContainerVisibilityChanged(true);
        assertFalse(pad.isEnabled());
        clearInvocations(sink);
        touch(pad,0);
        verify(sink,never()).onInput(anyBoolean(),anyInt());
        android.app.Dialog editor = org.robolectric.shadows.ShadowDialog.getLatestDialog();
        android.view.View root = editor.findViewById(android.R.id.content);
        ArrowEditingTest.find(root,"Assign  ·  L1").performClick();
        android.app.AlertDialog chooser = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        chooser.findViewById(android.R.id.content).findViewWithTag("key.A").performClick();
        chooser.getButton(-1).performClick();
        ArrowEditingTest.find(root,"Save").performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue(pad.isEnabled());
        assertEquals(com.limelight.binding.input.ArrowControllerOverlay.Key.A,ArrowCoverLayout.load(activity).pads[0].key);
        touch(pad,2);
        assertEquals(0,pad.heldMask());
        touch(pad,0);
        verify(sink).onInput(true,com.limelight.binding.input.ArrowControllerOverlay.Key.A.mask());
        cover.close();
        activity.finish();
    }

    @Test public void switchingProfilesWhileHoldingRequiresReleaseAndNewContact() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().visible().get();
        ArrowCoverController.Sink sink=mock(ArrowCoverController.Sink.class);
        WindowAreaControllerCallbackAdapter adapter=mock(WindowAreaControllerCallbackAdapter.class);
        ArrowCoverController cover=controller(activity,sink,adapter);
        WindowAreaPresentationSessionCallback callback=request(cover,adapter);
        WindowAreaSessionPresenter session=mock(WindowAreaSessionPresenter.class);
        when(session.getContext()).thenReturn(activity);
        callback.onSessionStarted(session);
        ArgumentCaptor<android.view.View> content=ArgumentCaptor.forClass(android.view.View.class);
        verify(session).setContentView(content.capture());
        ArrowCoverPad pad=(ArrowCoverPad)((android.view.ViewGroup)content.getValue()).getChildAt(2);
        pad.layout(0,0,400,400);
        touch(pad,0);
        assertEquals(1,pad.heldMask());
        clearInvocations(sink);
        cover.pauseForEdit(true);
        verify(sink,atLeastOnce()).onInput(true,0);
        assertEquals(0,pad.heldMask());
        ArrowProfiles profiles=new ArrowProfiles(activity);
        profiles.activate(profiles.create("Racing",2,true));
        ArrowCoverLayout c=ArrowCoverLayout.load(activity);
        c.pads[0].key=com.limelight.binding.input.ArrowControllerOverlay.Key.Y;
        c.save(activity);
        cover.reload();callback.onContainerVisibilityChanged(true);
        assertFalse(pad.isEnabled());
        cover.pauseForEdit(false);
        assertTrue(pad.isEnabled());clearInvocations(sink);
        touch(pad,2);
        verify(sink,never()).onInput(anyBoolean(),anyInt());
        touch(pad,0);
        verify(sink).onInput(true,com.limelight.binding.input.ArrowControllerOverlay.Key.Y.mask());
        cover.close();activity.finish();
    }

    private void touch(ArrowCoverPad pad,int action) {
        android.view.MotionEvent event=android.view.MotionEvent.obtain(1,10,action,300,100,0);
        try {pad.dispatchTouchEvent(event);} finally {event.recycle();}
    }

    @Test @SuppressWarnings("unchecked")
    public void regularPhoneAndUnavailableFoldNeverRequestPresentation(){
        Activity activity=Robolectric.buildActivity(Activity.class).setup().visible().get();
        ArrowCoverController.Sink sink=mock(ArrowCoverController.Sink.class);
        WindowAreaControllerCallbackAdapter adapter=mock(WindowAreaControllerCallbackAdapter.class);
        ArrowCoverController cover=new ArrowCoverController(activity,sink,adapter);
        ArgumentCaptor<Consumer<List<WindowAreaInfo>>> listener=ArgumentCaptor.forClass(Consumer.class);
        verify(adapter).addWindowAreaInfoListListener(any(),listener.capture());
        listener.getValue().accept(java.util.Collections.emptyList());
        assertFalse(cover.canToggle());assertFalse(cover.active());
        WindowAreaInfo info=mock(WindowAreaInfo.class);
        when(info.getType()).thenReturn(WindowAreaInfo.Type.TYPE_REAR_FACING);
        WindowAreaCapability state=mock(WindowAreaCapability.class);
        when(info.getCapability(any())).thenReturn(state);
        when(state.getStatus()).thenReturn(WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNAVAILABLE);
        listener.getValue().accept(java.util.Collections.singletonList(info));
        assertFalse(cover.canToggle());assertFalse(cover.active());
        when(state.getStatus()).thenReturn(WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE);
        listener.getValue().accept(java.util.Collections.singletonList(info));
        assertTrue(cover.canToggle());assertFalse(cover.active());
        verify(adapter,never()).presentContentOnWindowArea(any(),any(),any(),any());
        ArrowBoard front=new ArrowBoard(activity,false,720,360,1);
        front.applyButton(front.count(),front.newButton());
        assertNull(front.save());
        cover.close();activity.finish();
    }
    @Test public void closingCoverClearsLatchedKeyboardEvenIfRetiredViewReceivesTouches(){
        Activity activity=Robolectric.buildActivity(Activity.class).setup().visible().get();
        ArrowCoverLayout layout=new ArrowCoverLayout();
        layout.pads[0].behavior=ArrowCoverLayout.Mode.TOGGLE;
        layout.pads[0].shortcut=new ArrowShortcut("Sprint","Shift");
        layout.save(activity);
        ArrowCoverController.Sink sink=mock(ArrowCoverController.Sink.class);
        java.util.List<Integer> events=new java.util.ArrayList<>();
        when(sink.keys()).thenReturn(new ArrowKeySender((key,dir,mod)->events.add((int)dir)));
        WindowAreaControllerCallbackAdapter adapter=mock(WindowAreaControllerCallbackAdapter.class);
        ArrowCoverController cover=controller(activity,sink,adapter);
        WindowAreaPresentationSessionCallback callback=request(cover,adapter);
        WindowAreaSessionPresenter session=mock(WindowAreaSessionPresenter.class);
        when(session.getContext()).thenReturn(activity);callback.onSessionStarted(session);
        ArgumentCaptor<android.view.View> content=ArgumentCaptor.forClass(android.view.View.class);
        verify(session).setContentView(content.capture());
        ArrowCoverPad pad=(ArrowCoverPad)((android.view.ViewGroup)content.getValue()).getChildAt(2);
        pad.layout(0,0,400,400);touch(pad,0);touch(pad,1);
        assertEquals(Arrays.asList(3),events);
        callback.onSessionEnded(null);touch(pad,0);
        assertEquals(Arrays.asList(3,4),events);
        cover.close();activity.finish();
    }
}
