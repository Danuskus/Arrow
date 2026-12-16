package com.limelight.ui;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import com.limelight.Game;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.util.Arrays;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowMonitorCycleTest {
    private final Context app=RuntimeEnvironment.getApplication();
    private final Intent computer=new Intent().putExtra(Game.EXTRA_PC_UUID,"test pc");
    @Test public void cycleFollowsComputerAndSurvivesProfileSwitchesAndReconnects()throws Exception {
        ArrowMonitorCycle cycle=new ArrowMonitorCycle(app,computer);
        assertEquals(2,cycle.next());
        cycle.save(Arrays.asList(4,9,2));
        assertEquals(4,cycle.next());cycle.requested(4);assertEquals(9,cycle.next());
        ArrowProfiles profiles=new ArrowProfiles(app);
        profiles.activate(profiles.create("Office",3,false));
        cycle=new ArrowMonitorCycle(app,computer);
        assertEquals(9,cycle.next());cycle.requested(9);assertEquals(2,cycle.next());
        cycle.requested(2);assertEquals(4,cycle.next());
        cycle.requested(6);assertEquals(4,cycle.next());
        assertEquals(2,new ArrowMonitorCycle(app,new Intent().putExtra(Game.EXTRA_PC_UUID,"another")).next());
        assertFalse(profiles.export(profiles.active()).toString().contains("test pc"));
    }
    @Test public void oldNumberedPinsFreeSlotsWithoutChangingCustomButtonsOrOrder(){
        ArrowProfiles profiles=new ArrowProfiles(app);
        ArrowToolbarSettings bar=new ArrowToolbarSettings(app);
        bar.save(Arrays.asList(ArrowActions.monitor(2),new ArrowShortcut("Map","M"),
                ArrowActions.monitor(1),new ArrowShortcut("Work screen","Ctrl+Alt+Shift+F9",3),
                ArrowActions.monitor(6)));
        bar.setVisible("slot4",false);
        bar.reorder(Arrays.asList("slot1","slot2","keyboard","slot3","slot0"));
        profiles.startStream();profiles.startStream();
        assertEquals(Arrays.asList("slot0","monitor1","keyboard","slot1","monitor2"),bar.pins(3).subList(0,5));
        assertEquals(3,bar.shortcuts().size());
        assertEquals("Map",bar.shortcuts().get(0).label);
        assertEquals("Work screen",bar.shortcuts().get(1).label);
        assertFalse(bar.visible("slot2"));assertFalse(bar.visible("monitor6"));
    }
    @Test public void invalidSelectionsAreAtomic(){
        ArrowMonitorCycle cycle=new ArrowMonitorCycle(app,computer);
        for(java.util.List<Integer> input:Arrays.asList(Arrays.asList(1),Arrays.asList(3,3),Arrays.asList(1,13))){
            try{cycle.save(input);fail();}catch(IllegalArgumentException expected){}
            assertEquals("2 → 1",cycle.order());
        }
    }
    @Test public void directPinsExportAndReorderEvenWithFullKeyboardList()throws Exception{
        ArrowToolbarSettings bar=new ArrowToolbarSettings(app);
        java.util.List<ArrowShortcut> all=new java.util.ArrayList<>();
        for(int i=1;i<=8;i++)all.add(new ArrowShortcut("Action "+i,"F"+i));
        bar.save(all);
        bar.setVisible("monitors",true);bar.setVisible("monitor12",true);
        bar.reorder(Arrays.asList("monitor12","monitors","slot6"));
        ArrowProfiles profiles=new ArrowProfiles(app);
        profiles.activate(profiles.copyIn(profiles.export(profiles.active()),"Copy"));
        assertEquals(Arrays.asList("monitor12","monitors","slot6"),bar.pins(8).subList(0,3));
        assertEquals(8,bar.shortcuts().size());
    }
}
