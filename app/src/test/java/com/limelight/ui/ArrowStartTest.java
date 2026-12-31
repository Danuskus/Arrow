package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.limelight.Game;
import com.limelight.R;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.binding.input.capture.InputCaptureProvider;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;
import com.limelight.preferences.PreferenceConfiguration;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Four ways to start a profile, and everything around them that must stay as it was. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w1092dp-h984dp-land-xhdpi",
        shadows=com.limelight.shadows.ShadowMoonBridge.class)
public class ArrowStartTest {
    /** Fold7 inner both ways, its cover both ways, a narrow phone and an ordinary one. */
    private static final int[][] SCREENS={{2184,1968},{1968,2184},{2520,1080},{1080,2520},{720,1280},{1920,1080}};
    private Activity a;

    @Before public void open(){
        a=Robolectric.buildActivity(Activity.class).setup().visible().get();
        a.setTheme(R.style.StreamTheme);
        PreferenceConfiguration.readPreferences(a);
    }
    @After public void close(){RuntimeEnvironment.setFontScale(1);a.finish();idle();}
    private static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}

    /** Every saved value of the app, by file. */
    private static Map<String,Map<String,?>> saved(Context c){
        Map<String,Map<String,?>> all=new TreeMap<>();
        File[] files=new File(c.getApplicationInfo().dataDir,"shared_prefs").listFiles();
        if(files!=null)for(File f:files){
            String name=f.getName().replace(".xml","");
            Map<String,?> values=new TreeMap<>(c.getSharedPreferences(name,0).getAll());
            if(!values.isEmpty())all.put(name,values);
        }
        return all;
    }
    /** What Build 28 left behind: two profiles, each with its own Classic, handheld and cover edits. */
    private void upgradeFixture() throws Exception {
        for(String id:new String[]{"original","b2c4"}){
            boolean first=id.equals("original");
            a.getSharedPreferences("arrow_controls_"+id,0).edit().putString("name",first?"My controls":"Racing").putInt("icon",first?0:7)
                    .putBoolean("xbox_preset",first).putBoolean("show_gamepad",true).putBoolean("pad_enabled",!first)
                    .putBoolean("show_profiles",first).putBoolean("show_mouse",!first).putBoolean("pad_vibrate",first)
                    .putInt("video_percent",first?57:44).putInt("bar_size",first?52:44).putInt("bar_opacity",80)
                    .putString("bar_order","mouse,keyboard,gamepad,slot0").putBoolean("standalone_monitors",true)
                    .putString("shortcuts","[{\"label\":\""+(first?"Map":"Horn")+"\",\"chord\":\"Ctrl+M\",\"symbol\":3}]")
                    .putString("grid_classic","{\"spacing\":12,\"visible\":true,\"grid\":true,\"centers\":false,\"edges\":true,\"sizes\":false}")
                    .putString("cover_layout_v1",new ArrowCoverLayout().json().put("haptics",first).toString()).commit();
            for(boolean xbox:new boolean[]{false,true}){
                SharedPreferences.Editor e=a.getSharedPreferences("arrow_"+id+(xbox?"_xbox":"_classic"),0).edit();
                e.putString("6",new JSONObject().put("LEFT",xbox?700:1500).put("TOP",xbox?300:900).put("WIDTH",first?130:170).put("HEIGHT",first?130:170)
                        .put("PANEL_W",2184).put("PANEL_H",xbox?984:1968).put("ENABLED",true).put("OPACITY",xbox?70:90).put("LOCK",true).toString());
                // An entry from before panels were saved, and a damaged one. Both belong to their owner.
                if(!xbox)e.putString("9","{\"LEFT\":1700,\"TOP\":60,\"WIDTH\":150,\"HEIGHT\":150,\"ENABLED\":true}");
                if(!xbox && !first)e.putString("7","{damaged");
                e.putString("picture_open_land","{\"version\":1,\"x\":0.5,\"y\":"+(xbox?.25:.5)+",\"size\":0.6,\"stretch\":1}").commit();
            }
        }
        a.getSharedPreferences("arrow_profiles_v1",0).edit().putString("order","original,b2c4").putString("active","b2c4").putString("default","original").commit();
        a.getSharedPreferences("arrow_quick_controls",0).edit().putFloat("x",.41f).putBoolean("collapsed",true).commit();
    }

    private static View root(AlertDialog d){return d.getWindow().getDecorView();}
    private static View labelled(View v,String text){
        if(v instanceof TextView && v.isClickable() && text.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            View f=labelled(((ViewGroup)v).getChildAt(i),text);if(f!=null)return f;
        }
        return null;
    }
    private static EditText field(View v){
        if(v instanceof EditText)return (EditText)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            EditText f=field(((ViewGroup)v).getChildAt(i));if(f!=null)return f;
        }
        return null;
    }
    private static AlertDialog latest(){idle();return ShadowAlertDialog.getLatestAlertDialog();}
    /** The New profile window, opened the way a person does it. */
    private static AlertDialog form(){return form(latest());}
    private static AlertDialog form(AlertDialog picker){
        labelled(root(picker),"New profile").performClick();
        return latest();
    }
    private static void pick(AlertDialog form,String start){root(form).findViewWithTag("start."+start).performClick();idle();}
    private static void create(AlertDialog form){form.getButton(-1).performClick();idle();}
    private ArrowProfileMenu menu(){
        ArrowProfileMenu m=new ArrowProfileMenu(a,()->{});
        m.show(()->{});
        return m;
    }

    @Test public void theFourChoicesSetWhatPlayReadsNowAndAfterARestart(){
        String original=new ArrowProfiles(a).active();
        Object[][] cases={{"FULLSCREEN",false,true},{"HANDHELD",true,true},{"DESKTOP",false,false},{"CUSTOM",true,true}};
        for(Object[] c:cases){
            ArrowProfileMenu m=menu();
            AlertDialog form=form();
            pick(form,(String)c[0]);
            field(root(form)).setText("Start "+c[0]);
            create(form);m.dismiss();
            // Nothing but the saved files survives a restart.
            for(int run=0;run<2;run++){
                ArrowProfiles p=new ArrowProfiles(a);
                ArrowToolbarSettings bar=new ArrowToolbarSettings(a);
                assertEquals("Start "+c[0],p.activeName());
                assertEquals(c[1],bar.xboxPreset());
                assertEquals(c[2],p.padEnabled(!(boolean)c[2]));
                assertEquals(50,bar.videoPercent());
                assertTrue("the way back to the gamepad",bar.visible("gamepad"));
                assertTrue(bar.visible("keyboard"));assertTrue(bar.visible("profiles"));
                assertEquals("DESKTOP".equals(c[0]),bar.visible("mouse"));
                assertEquals("startup stays",original,p.startup());
            }
        }
        ArrowProfiles p=new ArrowProfiles(a);
        assertEquals(5,p.ids().size());
        p.startStream();
        assertEquals("a fresh stream uses the starred one",original,p.active());
    }

    @Test public void openingLookingAndCancellingWriteNothing() throws Exception {
        upgradeFixture();
        // Opening alone already used to be harmless. The rest is new.
        Map<String,Map<String,?>> before=saved(a);
        ArrowProfileMenu m=menu();
        AlertDialog picker=latest();
        for(ArrowStart start:ArrowStart.values()){
            AlertDialog form=form(picker);
            pick(form,start.name());
            field(root(form)).setText("Never made");
            ((SeekBar)root(form).findViewWithTag("start.video")).setProgress(3);
            if(start==ArrowStart.CUSTOM)root(form).findViewWithTag("base.FULLSCREEN").performClick();
            idle();
            form.getButton(-2).performClick();idle();
            assertEquals(start.name(),before,saved(a));
        }
        AlertDialog back=form(picker);
        back.cancel();idle();
        m.dismiss();
        assertEquals(before,saved(a));
        assertEquals("b2c4",new ArrowProfiles(a).active());assertEquals("original",new ArrowProfiles(a).startup());
    }

    @Test public void aRejectedNameLeavesTheWindowOpenAndNothingBehind() throws Exception {
        upgradeFixture();
        Map<String,Map<String,?>> before=saved(a);
        menu();
        AlertDialog form=form();
        pick(form,"DESKTOP");
        labelled(root(form),"Use at stream start").performClick();
        for(String bad:new String[]{"","   "," my CONTROLS ","racing","Two\u0007bells"}){
            field(root(form)).setText(bad);
            create(form);
            assertTrue(bad,form.isShowing());
            assertNotNull(bad,field(root(form)).getError());
            assertEquals(bad,before,saved(a));
        }
        // The choices are still there for the next try.
        field(root(form)).setText("Desk");
        create(form);
        ArrowProfiles p=new ArrowProfiles(a);
        assertEquals("Desk",p.activeName());assertEquals(p.active(),p.startup());assertFalse(p.padEnabled(true));
    }

    @Test public void aNewProfileLeavesEveryExistingValueAlone() throws Exception {
        upgradeFixture();
        ArrowProfiles p=new ArrowProfiles(a);
        String[] exports={p.export("original").toString()};
        for(ArrowStart start:ArrowStart.values()){
            Map<String,Map<String,?>> before=saved(a);
            ArrowProfileMenu m=menu();
            AlertDialog form=form();
            pick(form,start.name());
            field(root(form)).setText("New "+start);
            create(form);m.dismiss();
            Map<String,Map<String,?>> after=saved(a);
            String made=new ArrowProfiles(a).active();
            for(Map.Entry<String,Map<String,?>> file:before.entrySet()){
                if(!file.getKey().equals("arrow_profiles_v1"))assertEquals(file.getKey(),file.getValue(),after.get(file.getKey()));
            }
            for(String name:after.keySet())assertTrue(name,before.containsKey(name)||name.contains(made));
            Map<String,Object> index=new TreeMap<>(before.get("arrow_profiles_v1"));
            index.put("active",made);index.put("order",index.get("order")+","+made);
            assertEquals("only the list and the one in use",index,after.get("arrow_profiles_v1"));
        }
        assertEquals(exports[0],new ArrowProfiles(a).export("original").toString());
        // Switching between the old ones doesn't touch them either.
        Map<String,Map<String,?>> before=saved(a);
        p.activate("original");p.activate("b2c4");
        for(String name:before.keySet())if(!name.equals("arrow_profiles_v1"))assertEquals(before.get(name),saved(a).get(name));
        assertEquals("[Horn]",Arrays.toString(new ArrowToolbarSettings(a).shortcuts().stream().map(s->s.label).toArray()));
        assertEquals(44,new ArrowToolbarSettings(a).videoPercent());
    }

    @Test public void anExistingProfileKeepsClassicsOldPlaces() throws Exception {
        // Nobody edited Classic here, so its places come from the defaults. They must not follow the new start.
        new ArrowProfiles(a);
        new ArrowToolbarSettings(a).setXboxPreset(false);
        List<Rect> old=controls(new ArrowToolbarSettings(a),2184,1968);
        ArrowProfiles p=new ArrowProfiles(a);
        String original=p.active();
        p.createAndUse("Other",0,ArrowStart.FULLSCREEN,null,50,false);
        assertNotEquals(old,controls(new ArrowToolbarSettings(a),2184,1968));
        p.activate(original);
        assertEquals(old,controls(new ArrowToolbarSettings(a),2184,1968));
        assertTrue(p.front(original,false).getAll().isEmpty());
    }

    @Test public void classicResetUsesTheFullscreenStartAndCanBeUndone(){
        ArrowProfiles p=new ArrowProfiles(a);
        new ArrowToolbarSettings(a).setXboxPreset(false);
        String original=p.active();
        ArrowBoard board=new ArrowBoard(a,false,2184,1968,2);
        board.reset();
        assertTrue(board.dirty());
        assertTrue(p.front(original,false).getAll().isEmpty());
        board.undo();
        assertFalse(board.dirty());
        board.redo();
        assertNull(board.save());
        List<Rect> after=controls(null,2184,1968);
        List<Rect> folded=controls(null,2520,1080);
        p.resetCurrentFront(false);
        assertEquals(folded,controls(null,2520,1080));
        assertEquals(after,controls(null,2184,1968));
        p.createAndUse("Fresh",0,ArrowStart.FULLSCREEN,null,50,false);
        assertEquals(after,controls(null,2184,1968));
    }

    private List<Rect> controls(ArrowToolbarSettings unused,int w,int h){
        FrameLayout panel=new FrameLayout(a);panel.layout(0,0,w,h);
        VirtualController pad=new VirtualController(null,panel,a);pad.refreshLayout();
        List<Rect> out=new ArrayList<>();
        for(VirtualControllerElement e:pad.getElements())if(e.enabled)out.add(rect(e));
        return out;
    }
    private static Rect rect(View v){
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)v.getLayoutParams();
        return new Rect(p.leftMargin,p.topMargin,p.leftMargin+p.width,p.topMargin+p.height);
    }
    @Test public void everyStartHasEachControlOnScreenAndToItself(){
        a.getSharedPreferences(a.getPackageName()+"_preferences",0).edit().putBoolean("checkbox_show_guide_button",true).commit();
        ArrowProfiles p=new ArrowProfiles(a);
        for(ArrowStart start:new ArrowStart[]{ArrowStart.FULLSCREEN,ArrowStart.HANDHELD,ArrowStart.DESKTOP}){
            p.createAndUse("On "+start,0,start,null,50,false);
            for(int[] s:SCREENS){
                List<Rect> all=controls(null,s[0],start==ArrowStart.HANDHELD?s[1]/2:s[1]);
                assertTrue(all.size()>=14);
                Rect panel=new Rect(0,0,s[0],start==ArrowStart.HANDHELD?s[1]/2:s[1]);
                for(int i=0;i<all.size();i++){
                    assertTrue(start+" "+s[0]+" "+all.get(i),panel.contains(all.get(i)));
                    for(int j=0;j<i;j++){
                        Rect both=new Rect();
                        assertFalse(start+" "+s[0]+"x"+s[1]+" "+all.get(i)+" "+all.get(j),
                                both.setIntersect(all.get(i),all.get(j)) && both.width()>2 && both.height()>2);
                    }
                }
            }
        }
    }

    @Test public void thePicturesShowWhatPlayDraws(){
        for(int[] s:SCREENS)for(ArrowStart start:ArrowStart.values())for(ArrowStart base:new ArrowStart[]{ArrowStart.HANDHELD,ArrowStart.FULLSCREEN}){
            if(start!=ArrowStart.CUSTOM && base==ArrowStart.FULLSCREEN)continue;
            String label=start+" "+base+" "+s[0]+"x"+s[1];
            int percent=start.split(base)?57:50;
            FrameLayout window=new FrameLayout(a);
            View background=new View(a);window.addView(background,new FrameLayout.LayoutParams(-1,-1));
            StreamView stream=new StreamView(a);stream.setDesiredAspectRatio(16/9.);
            window.addView(stream,new FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
            window.layout(0,0,s[0],s[1]);
            ArrowStartPreview preview=new ArrowStartPreview(a).of(start,(split,share)->
                    ArrowPlayLayout.screen(window,split,share,16/9.,stream.automaticAspect(),stream.fills(),false));
            preview.show(base,percent);
            preview.prepare();
            // The same choice, made and played.
            ArrowProfiles p=new ArrowProfiles(a);
            p.createAndUse((label+" "+p.ids().size()),0,start,base,percent,false);
            ArrowToolbarSettings bar=new ArrowToolbarSettings(a);
            VirtualController[] pad=new VirtualController[1];
            ArrowPlayLayout play=new ArrowPlayLayout(window,stream,background,()->pad[0].refreshLayout());
            pad[0]=new VirtualController(null,play.controls(),a);
            boolean split=bar.xboxPreset() && p.padEnabled(true);
            for(int n=0;n<3;n++){measure(window,s);play.set(split,bar.videoPercent(),16/9.);idle();}
            measure(window,s);pad[0].refreshLayout();measure(window,s);
            // Play gives the stream its area and centers the picture in it.
            Rect picture=new Rect(stream.getLeft(),stream.getTop(),stream.getRight(),stream.getBottom());
            assertTrue(label+" "+picture+" "+preview.screen.automatic,Math.abs(picture.centerX()-preview.screen.automatic.centerX())<=1 &&
                    Math.abs(picture.width()-preview.screen.automatic.width())<=1 && Math.abs(picture.height()-preview.screen.automatic.height())<=1);
            List<RectF> live=new ArrayList<>();
            if(p.padEnabled(true))for(VirtualControllerElement e:pad[0].getElements())if(e.enabled){
                RectF r=new RectF(rect(e));r.offset(play.controls().getLeft(),play.controls().getTop());live.add(r);
            }
            assertEquals(label,live,preview.controls);
            play.close();
        }
    }
    private static void refresh(View v){
        v.forceLayout();
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)refresh(((ViewGroup)v).getChildAt(i));
    }
    private static void measure(View v,int[] s){
        refresh(v);
        v.measure(View.MeasureSpec.makeMeasureSpec(s[0],View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(s[1],View.MeasureSpec.EXACTLY));
        v.layout(0,0,s[0],s[1]);
    }

    /** For the eye: the chooser's picture above play itself, at a quarter of its size. Play has no video here, so its place is gray. */
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void drawPreviewsBesidePlay() throws Exception {
        for(int[] s:new int[][]{{2184,1968},{2520,1080},{1080,2520}})for(ArrowStart start:new ArrowStart[]{ArrowStart.FULLSCREEN,ArrowStart.HANDHELD,ArrowStart.DESKTOP}){
            int w=s[0]/4,h=s[1]/4;
            FrameLayout window=new FrameLayout(a);window.layout(0,0,s[0],s[1]);
            ArrowStartPreview preview=new ArrowStartPreview(a).of(start,(split,share)->ArrowPlayLayout.screen(window,split,share,16/9.,16/9.,false,false));
            preview.prepare();
            android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(w,h*2+12,android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c=new android.graphics.Canvas(b);c.drawColor(0xff4a3c48);
            preview.layout(0,0,w,h);preview.draw(c);
            ArrowProfiles p=new ArrowProfiles(a);
            p.createAndUse("Draw "+p.ids().size(),0,start,null,50,false);
            c.translate(0,h+12);c.clipRect(0,0,w,h);c.scale(.25f,.25f);c.drawColor(0xff000000);
            ArrowPicture.draw(c,new android.graphics.Paint(),new RectF(preview.screen.automatic),0,false);
            if(p.padEnabled(true)){
                Rect panel=preview.screen.panel;
                FrameLayout controls=new FrameLayout(a);controls.layout(0,0,panel.width(),panel.height());
                VirtualController pad=new VirtualController(null,controls,a);pad.refreshLayout();pad.show();
                measure(controls,new int[]{panel.width(),panel.height()});
                c.translate(panel.left,panel.top);controls.draw(c);
            }
            try(java.io.FileOutputStream f=new java.io.FileOutputStream("build/start-"+s[0]+"x"+s[1]+"-"+start+".png")){b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,f);}
        }
    }

    @Test public void foldingInSettingsKeepsTheWindowAndMakesNothing() throws Exception {
        upgradeFixture();
        ActivityController<ArrowProfileFiles> c=Robolectric.buildActivity(ArrowProfileFiles.class).setup().visible();
        Map<String,Map<String,?>> before=saved(a);
        AlertDialog form=form();
        pick(form,"CUSTOM");
        field(root(form)).setText("Half typed");
        android.content.pm.ActivityInfo info=c.get().getPackageManager().getActivityInfo(c.get().getComponentName(),0);
        int fold=android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE|android.content.pm.ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE|
                android.content.pm.ActivityInfo.CONFIG_SCREEN_LAYOUT|android.content.pm.ActivityInfo.CONFIG_ORIENTATION|android.content.pm.ActivityInfo.CONFIG_DENSITY;
        assertEquals("a fold doesn't restart this screen",fold,info.configChanges&fold);
        RuntimeEnvironment.setQualifiers("w411dp-h960dp-port-xhdpi");
        Configuration folded=new Configuration(a.getResources().getConfiguration());
        c.configurationChange(folded);idle();
        assertTrue(form.isShowing());
        assertEquals("Half typed",field(root(form)).getText().toString());
        assertTrue(root(form).findViewWithTag("start.CUSTOM").isSelected());
        assertEquals(before,saved(a));
        // Leaving the screen altogether makes nothing either, and closes the window with it.
        c.pause().stop().destroy();idle();
        assertFalse(form.isShowing());
        assertEquals(before,saved(a));
    }

    @Test public void customInSettingsOpensTheEditorAndDiscardKeepsTheProfile(){
        ArrowProfileFiles files=Robolectric.buildActivity(ArrowProfileFiles.class).setup().visible().get();
        AlertDialog form=form();
        pick(form,"CUSTOM");
        root(form).findViewWithTag("base.FULLSCREEN").performClick();
        assertFalse("nothing to divide",root(form).findViewWithTag("start.video").isShown());
        field(root(form)).setText("Mine");
        assertNull(Shadows.shadowOf(files).getNextStartedActivity());
        create(form);
        Intent next=Shadows.shadowOf(files).getNextStartedActivity();
        assertEquals(ArrowOfflineEditor.class.getName(),next.getComponent().getClassName());
        assertEquals("Mine",new ArrowProfiles(a).activeName());
        assertNotNull("the list waits behind it",ArrowEditingTest.find(root(latest()),"Mine  ·  In use"));
        Map<String,Map<String,?>> before=saved(a);
        ArrowOfflineEditor editor=Robolectric.buildActivity(ArrowOfflineEditor.class,next).setup().visible().get();idle();
        assertFalse("it starts without unsaved edits",editor.editor.board.dirty());
        assertFalse(editor.editor.board.xbox);
        editor.editor.board.item(3).opacity=30;
        assertTrue(editor.editor.board.dirty());
        editor.editor.dialog.onBackPressed();
        latest().getButton(-1).performClick();idle();
        assertTrue(editor.isFinishing());
        assertEquals("Discard drops the edits, not the profile",before,saved(a));
        assertEquals("Mine",new ArrowProfiles(a).activeName());
    }

    /** The order of saved controls has no meaning. */
    private static Object sorted(Object o) throws Exception {
        if(!(o instanceof JSONObject))return o.toString();
        Map<String,Object> out=new TreeMap<>();
        for(java.util.Iterator<String> i=((JSONObject)o).keys();i.hasNext();){String k=i.next();out.put(k,sorted(((JSONObject)o).get(k)));}
        return out;
    }
    @Test public void startsSurviveCopiesAndFiles() throws Exception {
        ArrowProfiles p=new ArrowProfiles(a);
        for(ArrowStart start:new ArrowStart[]{ArrowStart.DESKTOP,ArrowStart.FULLSCREEN,ArrowStart.HANDHELD}){
            String id=p.createAndUse("Out "+start,4,start,null,61,false);
            JSONObject file=new JSONObject(p.export(id).toString());
            String copy=p.copyIn(file,"In "+start);
            JSONObject again=p.export(copy);
            for(String part:new String[]{"classic","xbox","classicGrid","xboxGrid","cover","shortcuts","toolbar","xbox_preset","pad_enabled","video_percent","icon"})
                assertEquals(start+" "+part,sorted(file.get(part)),sorted(again.get(part)));
            p.activate(copy);
            assertEquals(start==ArrowStart.HANDHELD?61:50,new ArrowToolbarSettings(a).videoPercent());
            assertEquals(start!=ArrowStart.DESKTOP,p.padEnabled(start==ArrowStart.DESKTOP));
            assertEquals(start==ArrowStart.DESKTOP,new ArrowToolbarSettings(a).visible("mouse"));
        }
        // A file from Build 28 has no trace of a start, and none is added.
        String plain=p.ids().get(0);
        JSONObject old=p.export(plain);
        p.copyIn(old,"Old file");
        assertEquals("{\"extras\":[]}",p.export(p.ids().get(p.ids().size()-1)).getJSONObject("classic").toString().replaceAll("\"[a-z_0-9]+\":\\[]","\"extras\":[]"));
    }

    @Test public void theCardsWorkWithoutTouchAndFitLargeText(){
        for(Object[] s:new Object[][]{{"w832dp-h750dp-land-xhdpi",1f,4},{"w411dp-h960dp-port-xhdpi",1f,2},{"w411dp-h960dp-port-xhdpi",1.3f,2},
                {"w411dp-h960dp-port-xhdpi",2f,1},{"w320dp-h560dp-port-xhdpi",1.5f,1}}){
            RuntimeEnvironment.setQualifiers((String)s[0]);RuntimeEnvironment.setFontScale((float)s[1]);
            Activity host=Robolectric.buildActivity(Activity.class).setup().visible().get();
            host.setTheme(R.style.StreamTheme);
            float dp=host.getResources().getDisplayMetrics().density;
            int width=(int)(Math.min(560,host.getResources().getConfiguration().screenWidthDp*.92f-40)*dp);
            int[] changed={0};
            ArrowStartChooser cards=new ArrowStartChooser(host).show((split,percent)->StreamShape.screen(host,split,percent),()->changed[0]++);
            for(int n=0;n<2;n++){
                refresh(cards);
                cards.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                cards.layout(0,0,cards.getMeasuredWidth(),cards.getMeasuredHeight());
            }
            int side=0;
            for(int i=0;i<4;i++){
                ViewGroup card=(ViewGroup)cards.getChildAt(i);
                if(card.getTop()==0)side++;
                assertTrue(card.getHeight()>=48*dp && card.isFocusable() && card.isClickable());
                ViewGroup words=(ViewGroup)card.getChildAt(1);
                for(int k=0;k<2;k++){
                    TextView t=(TextView)words.getChildAt(k);
                    assertTrue(s[0]+" "+t.getText(),t.getLayout().getHeight()+t.getPaddingTop()+t.getPaddingBottom()<=t.getHeight()+1);
                    // No word is broken in two.
                    for(int line=0;line<t.getLineCount()-1;line++){
                        char last=t.getText().charAt(t.getLayout().getLineEnd(line)-1);
                        assertTrue(s[0]+" x"+s[1]+" splits "+t.getText(),last==' '||last==',');
                    }
                }
                assertTrue(words.getBottom()<=card.getHeight() && words.getRight()<=card.getWidth());
                assertTrue("the picture is large enough to tell",card.getChildAt(0).getHeight()>=44*dp);
            }
            assertEquals(s[0]+" x"+s[1],s[2],side);
            View desk=cards.findViewWithTag("start.DESKTOP");
            desk.performClick();
            assertEquals(1,changed[0]);
            for(ArrowStart start:ArrowStart.values()){
                AccessibilityNodeInfo info=cards.findViewWithTag("start."+start).createAccessibilityNodeInfo();
                assertEquals("android.widget.RadioButton",info.getClassName().toString());
                assertTrue(info.isCheckable());
                assertEquals(start==ArrowStart.DESKTOP,info.isChecked());
            }
            assertEquals("Desktop. No gamepad, just the toolbar",desk.getContentDescription().toString());
            host.finish();
        }
    }

    /** The stream's own screen, with a real layout and no PC. */
    private Game game(ControllerHandler host,ArrowKeySender keys){
        Game g=Robolectric.buildActivity(Game.class).create().get();
        ReflectionHelpers.setField(Activity.class,g,"mFinished",false);
        StreamView stream=g.findViewById(R.id.surfaceView);
        stream.setDesiredAspectRatio(16/9.);
        ReflectionHelpers.setField(g,"streamView",stream);
        ReflectionHelpers.setField(g,"rootView",stream.getParent());
        ReflectionHelpers.setField(g,"displayWidth",1920);ReflectionHelpers.setField(g,"displayHeight",1080);
        PreferenceConfiguration prefs=PreferenceConfiguration.readPreferences(g);
        // What onCreate does with the starred profile.
        prefs.onscreenController=new ArrowProfiles(g).padEnabled(prefs.onscreenController);
        ReflectionHelpers.setField(g,"prefConfig",prefs);
        ReflectionHelpers.setField(g,"controllerHandler",host);
        ReflectionHelpers.setField(g,"arrowKeySender",keys);
        ReflectionHelpers.setField(g,"inputCaptureProvider",mock(InputCaptureProvider.class));
        ((View)stream.getParent()).layout(0,0,2184,1968);
        return g;
    }
    private static VirtualController pad(Game g){return ReflectionHelpers.getField(g,"virtualController");}
    private static boolean shows(Game g){
        VirtualController pad=pad(g);
        if(pad==null)return false;
        for(VirtualControllerElement e:pad.getElements())if(e.getVisibility()==View.VISIBLE)return true;
        return false;
    }
    private static boolean split(Game g){
        ArrowPlayLayout l=ReflectionHelpers.getField(g,"arrowPlayLayout");
        return l!=null && l.active();
    }
    private void live(Game g,String name,String start){
        ReflectionHelpers.callInstanceMethod(g,"showArrowProfiles");
        AlertDialog form=form();
        pick(form,start);
        field(root(form)).setText(name);
        create(form);
        settle(g);
    }
    /** This screen isn't in a window, so its layout passes are made here. Afterwards play refreshes the controls. */
    private static void settle(Game g){
        View window=ReflectionHelpers.getField(g,"rootView");
        for(int n=0;n<2;n++){
            measure(window,new int[]{2184,1968});idle();
            ReflectionHelpers.callInstanceMethod(g,"refreshArrowPad");
        }
        measure(window,new int[]{2184,1968});idle();
    }
    private void leavePicker(){latest().getButton(-1).performClick();idle();}

    @Test public void duringPlayAChoiceTakesEffectAndLetsGoOfWhatWasHeld(){
        ControllerHandler host=mock(ControllerHandler.class);
        List<String> sent=new ArrayList<>();
        ArrowKeySender keys=new ArrowKeySender((k,d,m)->sent.add(k+":"+d));
        Game g=game(host,keys);
        live(g,"Hands","HANDHELD");leavePicker();
        assertTrue(shows(g));assertTrue(split(g));
        // Hold a stick and a key, then make a Desktop profile.
        pad(g).getControllerInputContext().leftStickX=12000;pad(g).sendControllerInputContext();
        keys.press(this,new short[]{160});
        live(g,"Desk","DESKTOP");
        assertEquals(0,pad(g).getControllerInputContext().leftStickX);
        assertEquals(Arrays.asList("160:3","160:4"),sent);
        assertFalse(shows(g));assertFalse("the video has the whole screen",split(g));
        leavePicker();
        g.toggleVirtualController();settle(g);
        assertTrue("the gamepad button brings it back",shows(g));
        assertFalse(split(g));
        assertTrue("and the profile remembers",new ArrowProfiles(a).padEnabled(false));
        g.toggleVirtualController();settle(g);
        assertFalse(shows(g));
        live(g,"Full","FULLSCREEN");leavePicker();
        assertTrue(shows(g));assertFalse(split(g));
        assertEquals(3,new ArrowProfiles(a).ids().size()-1);
        ReflectionHelpers.setField(Activity.class,g,"mFinished",true);
    }
    @Test public void aStreamStartedWithADesktopProfileCanShowItsGamepad(){
        ArrowProfiles p=new ArrowProfiles(a);
        String original=p.active(),desk=p.createAndUse("Desk",4,ArrowStart.DESKTOP,null,50,true);
        p.activate(original);
        // A new stream begins with the starred one, whatever was in use.
        Game g=game(mock(ControllerHandler.class),new ArrowKeySender((k,d,m)->{}));
        assertEquals(desk,new ArrowProfiles(a).active());
        assertNull(pad(g));
        g.toggleVirtualController();settle(g);
        assertTrue(shows(g));
        ReflectionHelpers.setField(Activity.class,g,"mFinished",true);
    }
    @Test public void customDuringPlayGoesStraightToTheEditor(){
        Game g=game(mock(ControllerHandler.class),new ArrowKeySender((k,d,m)->{}));
        live(g,"Mine","CUSTOM");
        assertEquals("Mine",new ArrowProfiles(a).activeName());
        assertNull("the list is closed",ReflectionHelpers.getField(g,"profileMenu"));
        ArrowLayoutEditor editor=ReflectionHelpers.getField(g,"frontEditor");
        assertNotNull(editor);assertTrue(editor.dialog.isShowing());
        assertEquals(new ArrowProfiles(a).active(),editor.board.profile);
        assertTrue(editor.board.xbox);assertFalse(editor.board.dirty());
        editor.dialog.onBackPressed();idle();
        assertFalse(editor.dialog.isShowing());
        assertEquals("Mine",new ArrowProfiles(a).activeName());
        ReflectionHelpers.setField(Activity.class,g,"mFinished",true);
    }
}
