package com.limelight.binding.input;

import android.app.Activity;
import android.app.Application;
import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.ui.GameGestures;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowControllerIntegrationTest {
    @Test public void physicalAndTouchValuesStayIntactWhenSourcesOverlapAndUnplug() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        NvConnection connection=mock(NvConnection.class);
        PreferenceConfiguration prefs=PreferenceConfiguration.readPreferences(activity);
        prefs.multiController=false;prefs.onscreenController=true;
        ControllerHandler handler=new ControllerHandler(activity,connection,mock(GameGestures.class),prefs);
        com.limelight.binding.input.driver.AbstractController device=mock(com.limelight.binding.input.driver.AbstractController.class);
        when(device.getControllerId()).thenReturn(7);
        try {
            handler.deviceAdded(device);
            handler.reportControllerState(7,ControllerPacket.B_FLAG,-.5f,0,0,0,.4f,.5f);
            clearInvocations(connection);
            handler.reportOscState(ControllerPacket.A_FLAG,(short)24576,(short)0,(short)0,(short)0,(byte)230,(byte)45);
            verify(connection).sendControllerInput((short)0,(short)1,ControllerPacket.A_FLAG|ControllerPacket.B_FLAG,
                    (byte)230,(byte)127,(short)24576,(short)0,(short)0,(short)0);
            handler.reportArrowCoverState(true,1);
            clearInvocations(connection);
            handler.deviceRemoved(device);
            verify(connection).sendControllerInput((short)0,(short)1,ControllerPacket.A_FLAG|ControllerPacket.LB_FLAG,
                    (byte)230,(byte)45,(short)24576,(short)0,(short)0,(short)0);
        } finally {handler.destroy();activity.finish();}
    }
    @Test public void wirePacketsMergeCoverWithInnerGamepadAndPreserveItOnRelease() {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        NvConnection connection=mock(NvConnection.class);
        PreferenceConfiguration prefs=PreferenceConfiguration.readPreferences(activity);
        prefs.multiController=true;prefs.onscreenController=false;
        ControllerHandler handler=new ControllerHandler(activity,connection,mock(GameGestures.class),prefs);
        try {
            handler.reportOscState(ControllerPacket.A_FLAG|ControllerPacket.LB_FLAG,(short)100,(short)-200,(short)300,(short)-400,(byte)200,(byte)70);
            clearInvocations(connection);
            handler.reportArrowCoverState(true,5);
            verify(connection).sendControllerInput((short)0,(short)1,ControllerPacket.A_FLAG|ControllerPacket.LB_FLAG,
                (byte)255,(byte)70,(short)100,(short)-200,(short)300,(short)-400);
            clearInvocations(connection);
            handler.reportArrowCoverState(true,0);
            verify(connection).sendControllerInput((short)0,(short)1,ControllerPacket.A_FLAG|ControllerPacket.LB_FLAG,
                (byte)200,(byte)70,(short)100,(short)-200,(short)300,(short)-400);
        } finally {handler.destroy();activity.finish();}
    }
}
