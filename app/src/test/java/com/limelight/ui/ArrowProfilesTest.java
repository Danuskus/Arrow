package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import com.limelight.R;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONObject;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w820dp-h680dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowProfilesTest {
    private Activity a;
    @Before public void open(){a=Robolectric.buildActivity(Activity.class).setup().visible().get();}
    @After public void close(){a.finish();}

    @Test public void upgradePreservesFourPadsAndBothFrontLayoutsOnce() throws Exception {
        SharedPreferences global=a.getSharedPreferences("arrow_quick_controls",0);
        JSONObject cover=new ArrowCoverLayout().json();
        JSONArray four=new JSONArray();
        for(int n=0;n<4;n++){
            JSONObject p=cover.getJSONArray("pads").getJSONObject(n);
            p.remove("visible");p.remove("locked");p.remove("opacity");
            four.put(p);
        }
        four.getJSONObject(0).put("key","X");
        cover.put("pads",four).put("haptics",false);cover.remove("grid");
        global.edit().putBoolean("xbox_preset",true).putInt("video_percent",58)
                .putString("cover_layout_v1",cover.toString()).putBoolean("show_cover",false).putFloat("x",.41f).commit();
        a.getSharedPreferences("OSC_ARROW_XBOX",0).edit().putString("6","xbox data").commit();
        a.getSharedPreferences("OSC",0).edit().putString("6","classic data").commit();
        ArrowProfiles p=new ArrowProfiles(a);
        assertEquals("My controls",p.activeName());
        assertTrue(p.padEnabled(false));
        assertEquals(p.startup(),p.active());
        ArrowToolbarSettings settings=new ArrowToolbarSettings(a);
        assertTrue(settings.xboxPreset());assertEquals(58,settings.videoPercent());
        assertFalse(settings.visible("cover"));
        assertEquals("xbox data",p.front(p.active(),true).getString("6",null));
        assertEquals("classic data",p.front(p.active(),false).getString("6",null));
        assertFalse(ArrowCoverLayout.load(a).haptics);
        assertEquals(Key.X,ArrowCoverLayout.load(a).pads[0].key);
        for(int i=4;i<8;i++)assertFalse(ArrowCoverLayout.load(a).pads[i].visible);
        settings.setVideoPercent(42);
        assertEquals(42,new ArrowToolbarSettings(a).videoPercent());
        assertEquals(58,global.getInt("video_percent",0));
        assertEquals(.41f,global.getFloat("x",0),.001f);
        assertEquals(1,new ArrowProfiles(a).ids().size());
    }

    @Test public void isolatedPresetsPersistStartupAndDeleteSafely() throws Exception {
        ArrowProfiles p=new ArrowProfiles(a);
        String original=p.active(),second=p.create("GTA V",2,true);
        ArrowToolbarSettings s=new ArrowToolbarSettings(a);
        s.setVisible("profiles",false);
        p.activate(second);
        s.setVisible("cover",false);s.setVideoPercent(60);p.setPadEnabled(false);
        assertTrue(s.xboxPreset());assertTrue(s.visible("profiles")); // Toolbar choices follow the profile in 0.7.
        p.startStream();assertEquals(original,p.active());assertFalse(s.visible("profiles"));
        assertTrue(s.visible("cover"));assertEquals(50,s.videoPercent());assertFalse(s.xboxPreset());
        p.setStartup(second);p.startStream();
        assertEquals(second,p.active());assertFalse(s.visible("cover"));
        assertFalse(p.padEnabled(true));assertEquals(60,s.videoPercent());
        p.rename(second,"Driving",1);assertEquals("Driving",p.activeName());
        p.delete(second);assertEquals(original,p.active());assertEquals(original,p.startup());
        try{p.delete(original);fail();}catch(IllegalArgumentException expected){}
        try{p.create("my controls",0,false);fail();}catch(IllegalArgumentException expected){}
        assertEquals(1,p.ids().size());
    }

    @Test public void roundTripIncludesBothLayoutsButExcludesHostAndGlobalState() throws Exception {
        ArrowProfiles p=new ArrowProfiles(a);
        ArrowToolbarSettings s=new ArrowToolbarSettings(a);
        s.prefs.edit().putFloat("x",.67f).putBoolean("collapsed",true).apply();
        p.current().edit().putString("paired_host","PRIVATE").apply();
        for(boolean xbox:new boolean[]{false,true}){
            s.setXboxPreset(xbox);
            ArrowBoard b=new ArrowBoard(a,false,1000,600,1);
            b.item(0).opacity=xbox?73:41;
            b.item(0).visible=xbox;
            b.state.grid.spacing=xbox?4:16;
            assertNull(b.save());
        }
        ArrowShortcut key=new ArrowShortcut("Map","Ctrl+F5");
        s.save(Arrays.asList(key));s.setVideoPercent(56);
        ArrowCoverLayout c=new ArrowCoverLayout();
        c.pads[6].shortcut=key;c.pads[6].opacity=55;c.save(a);
        String original=p.active();
        JSONObject copy=p.export(original);
        assertFalse(copy.toString().contains("PRIVATE"));
        assertFalse(copy.has("x"));assertFalse(copy.has("collapsed"));
        copy.put("paired_host","UNWANTED");
        String id=p.copyIn(copy,"Test");
        assertEquals(original,p.active());assertEquals(original,p.startup());
        p.activate(id);assertFalse(p.current().contains("paired_host"));
        assertEquals(56,s.videoPercent());assertEquals("Map",s.shortcuts().get(0).label);
        assertEquals("Ctrl+F5",ArrowCoverLayout.load(a).pads[6].shortcut.chord);
        assertEquals(55,ArrowCoverLayout.load(a).pads[6].opacity);
        for(boolean xbox:new boolean[]{false,true}){
            s.setXboxPreset(xbox);
            ArrowBoard b=new ArrowBoard(a,false,1000,600,1);
            assertEquals(xbox?73:41,b.item(0).opacity);
            assertEquals(xbox,b.item(0).visible);assertEquals(xbox?4:16,b.state.grid.spacing);
        }
        s.save(java.util.Collections.emptyList());p.activate(original);
        assertEquals(1,s.shortcuts().size());
    }

    @Test public void malformedImportLeavesExistingProfilesUntouched() throws Exception {
        ArrowProfiles p=new ArrowProfiles(a);
        JSONObject data=p.export(p.active());
        for(String bad:new String[]{"wrong version","invalid key","oversize","invalid button"}){
            JSONObject copy=new JSONObject(data.toString());
            if(bad.equals("wrong version"))copy.put("version",2);
            if(bad.equals("invalid key"))copy.put("shortcuts",new JSONArray().put(new JSONObject().put("label","Oops").put("chord","Ctrl+Bogus")));
            if(bad.equals("oversize"))copy.getJSONObject("cover").getJSONArray("pads").getJSONObject(0).put("w",3);
            if(bad.equals("invalid button"))copy.getJSONObject("xbox").put("6",new JSONObject().put("WIDTH",0));
            try{p.copyIn(copy,"Broken");fail(bad);}catch(JSONException|IllegalArgumentException expected){}
            assertEquals(1,p.ids().size());assertEquals("My controls",p.activeName());
        }
    }
    private static EditText firstField(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            EditText result=firstField(((ViewGroup)v).getChildAt(i));if(result!=null)return result;
        }
        return null;
    }
    private static View root(AlertDialog d){return d.findViewById(android.R.id.content);}
    @Test public void pickerCreatesXboxProfileAndDoneResumesInput(){
        AtomicInteger applied=new AtomicInteger(),resumed=new AtomicInteger();
        ArrowProfileMenu menu=new ArrowProfileMenu(a,applied::incrementAndGet);
        menu.show(resumed::incrementAndGet);
        AlertDialog picker=ShadowAlertDialog.getLatestAlertDialog();
        ArrowEditingTest.find(root(picker),"New profile").performClick();
        AlertDialog details=ShadowAlertDialog.getLatestAlertDialog();
        firstField(root(details)).setText("Gungeon");
        ArrowEditingTest.find(root(details),"Use at stream start").performClick();
        details.getButton(-1).performClick();
        ArrowProfiles p=new ArrowProfiles(a);
        assertEquals("Gungeon",p.activeName());assertEquals(p.startup(),p.active());
        assertTrue(new ArrowToolbarSettings(a).xboxPreset());
        assertEquals(1,applied.get());assertEquals(0,resumed.get());
        ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
        assertEquals(1,resumed.get());
    }
    @Test public void transferActivityUsesSystemPickerAndCloses(){
        ArrowProfileFiles files=Robolectric.buildActivity(ArrowProfileFiles.class).setup().visible().get();
        AlertDialog picker=ShadowAlertDialog.getLatestAlertDialog();
        ArrowEditingTest.find(root(picker),"Import JSON").performClick();
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,Shadows.shadowOf(files).getNextStartedActivityForResult().intent.getAction());
        ArrowEditingTest.find(root(picker),"Export  ·  My controls").performClick();
        assertEquals(Intent.ACTION_CREATE_DOCUMENT,Shadows.shadowOf(files).getNextStartedActivityForResult().intent.getAction());
        picker.getButton(-1).performClick();assertTrue(files.isFinishing());
    }
    @Test public void profileButtonCanBeHiddenAndRecovered(){
        ArrowQuickControls controls=new ArrowQuickControls(a);
        java.util.ArrayList<String> actions=new java.util.ArrayList<>();
        controls.setActionListener((action,key)->actions.add(action));
        controls.findViewById(R.id.arrow_profiles).performClick();
        assertEquals(Arrays.asList("profiles"),actions);
        new ArrowToolbarSettings(a).setVisible("profiles",false);
        controls.reload();
        assertNull(controls.findViewById(R.id.arrow_profiles));
        controls.findViewById(R.id.arrow_settings).performClick();
        AlertDialog gear=ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(ArrowEditingTest.find(root(gear),"Control profiles"));
        assertNotNull(ArrowEditingTest.find(root(gear),"Edit gamepad"));
        gear.dismiss();
    }
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void profilePickerUsesSavedSymbolAndReflectsSelection() throws Exception {
        ArrowProfiles profiles=new ArrowProfiles(a);
        profiles.current().edit().putInt("icon",2).apply();
        ArrowProfileFiles files=Robolectric.buildActivity(ArrowProfileFiles.class).setup().visible().get();
        AlertDialog picker=ShadowAlertDialog.getLatestAlertDialog();
        View content=root(picker);
        android.widget.Button selected=(android.widget.Button)ArrowEditingTest.find(content,"My controls  ·  In use");
        assertNotNull(selected.getCompoundDrawablesRelative()[0]);
        assertNotNull(selected.getCompoundDrawablesRelative()[2]);
        ArrowEditingTest.find(content,"Edit").performClick();
        AlertDialog details=ShadowAlertDialog.getLatestAlertDialog();
        android.widget.ImageButton car=root(details).findViewWithTag("symbol-2");
        android.widget.ImageButton arrow=root(details).findViewWithTag("symbol-1");
        assertTrue(car.isSelected());
        arrow.performClick();
        assertTrue(arrow.isSelected());
        assertFalse(car.isSelected());
        ArrowTestRender.render(root(details),580,590,"profile-edit");
        details.getButton(-1).performClick();
        assertEquals(com.limelight.R.drawable.ar_arrow,profiles.activeIcon());
        files.finish();
    }

    @Test public void legacyProfileIconIndicesStillPointAtDistinctVectors() throws Exception {
        ArrowProfiles profiles=new ArrowProfiles(a);
        java.util.Set<Integer> distinct=new java.util.HashSet<>();
        for(int i=0;i<10;i++) {
            profiles.current().edit().putInt("icon",i).apply();
            assertTrue(distinct.add(profiles.activeIcon()));
            assertNotNull(a.getDrawable(profiles.activeIcon()));
            assertEquals(i,profiles.iconIndex(profiles.active()));
        }
        profiles.current().edit().putInt("icon",500).apply();
        assertEquals(com.limelight.R.drawable.ar_gamepad,profiles.activeIcon());
    }
}
