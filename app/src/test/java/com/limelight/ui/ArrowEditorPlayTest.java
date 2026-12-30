package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;
import java.io.File;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;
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
import static org.junit.Assert.*;

/** The editor, Try mode and play must agree on space and positions, and only Save may write. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w1092dp-h984dp-land-xhdpi",
        shadows=com.limelight.shadows.ShadowMoonBridge.class)
public class ArrowEditorPlayTest {
    /** Fold7 inner both ways, its cover both ways and a narrow phone. */
    private static final int[][] SCREENS={{2184,1968},{1968,2184},{2520,1080},{1080,2520},{720,1280}};
    private static final Insets NONE=Insets.NONE,BARS=Insets.of(0,90,0,48),SIDE=Insets.of(0,0,95,0),TOP=Insets.of(0,95,0,0);
    private Activity activity;

    @Before public void open(){
        activity=Robolectric.buildActivity(Activity.class).setup().visible().get();
        // The first read of the app settings creates their file. That happens before any editor opens.
        com.limelight.preferences.PreferenceConfiguration.readPreferences(activity);
    }
    @After public void close(){activity.finish();idle();}
    private static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    private static void layout(View v,int w,int h){
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }

    /** The stream screen's views with real layout code and chosen system insets. */
    private static final class Play {
        WindowInsets insets;
        final FrameLayout root;
        final View background;
        final StreamView stream;
        final ArrowPlayLayout layout;
        VirtualController pad;
        Play(Activity a,Insets bars,Insets cutout){
            set(bars,cutout);
            root=new FrameLayout(a){@Override public WindowInsets getRootWindowInsets(){return insets;}};
            background=new View(a);root.addView(background,new FrameLayout.LayoutParams(-1,-1));
            stream=new StreamView(a);root.addView(stream,new FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
            layout=new ArrowPlayLayout(root,stream,background,()->pad.refreshLayout());
            pad=new VirtualController(null,layout.controls(),a);
            pad.setKeySender(new ArrowKeySender((k,d,m)->fail("Play test sent a key")));
        }
        void set(Insets bars,Insets cutout){
            insets=new WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.statusBars(),bars)
                    .setInsets(WindowInsetsCompat.Type.displayCutout(),cutout).build().toWindowInsets();
        }
        void show(int w,int h,boolean split){
            for(int n=0;n<3;n++){layout(root,w,h);layout.set(split,50,2.4);idle();}
            layout(root,w,h);pad.refreshLayout();layout(root,w,h);
        }
        Point size(){return new Point(layout.controls().getWidth(),layout.controls().getHeight());}
    }
    private void windowed(boolean on){Shadows.shadowOf(activity).setInMultiWindowMode(on);}

    @Test public void hiddenGamepadPreviewUsesTheSpaceThatPlayUses(){
        for(boolean window:new boolean[]{false,true}){
            windowed(window);
            for(int[] s:SCREENS)for(Insets bars:new Insets[]{NONE,BARS})for(Insets cutout:new Insets[]{NONE,SIDE,TOP}){
                String label=s[0]+"x"+s[1]+" bars "+bars+" cutout "+cutout+" window "+window;
                Play play=new Play(activity,bars,cutout);
                play.show(s[0],s[1],true);
                Point live=play.size();
                play.show(s[0],s[1],false);
                assertEquals(label,live,ArrowPlayLayout.controlsSize(play.root,true,50));
                // Full-screen play hides the bars, so they may not change its space.
                Insets counted=window?Insets.max(bars,cutout):cutout;
                int height=s[1]-counted.top-counted.bottom;
                assertEquals(label,new Point(s[0]-counted.left-counted.right,height-height*50/100),live);
                // The classic overlay covers the whole stream.
                assertEquals(label,new Point(s[0],s[1]),play.size());
                assertEquals(label,play.size(),ArrowPlayLayout.controlsSize(play.root,false,50));
                play.layout.close();
            }
        }
    }

    @Test public void pictureStaysCenteredAndMatchesItsTouchAreaBesideACamera(){
        for(int[] s:SCREENS)for(Insets cutout:new Insets[]{NONE,SIDE,Insets.of(95,0,0,0),TOP}){
            Play play=new Play(activity,NONE,cutout);
            play.show(s[0],s[1],true);
            float picture=(play.stream.getLeft()+play.stream.getRight())/2f,area=(play.background.getLeft()+play.background.getRight())/2f;
            assertEquals(s[0]+" "+cutout,area,picture,1f);
            assertTrue(play.stream.getLeft()>=play.background.getLeft()-1 && play.stream.getRight()<=play.background.getRight()+1);
            assertEquals(play.background.getTop(),play.stream.getTop());
            assertEquals(play.background.getBottom(),play.layout.controls().getTop());
            assertEquals(play.background.getLeft(),play.layout.controls().getLeft());
            play.layout.close();
        }
    }

    @Test public void splitWindowFollowsBarsThatChangeWithoutAResize(){
        windowed(true);
        Play play=new Play(activity,NONE,NONE);
        activity.setContentView(play.root);
        play.show(2184,1968,true);
        assertEquals(984,play.size().y);
        play.set(BARS,NONE);
        play.layout.controls().dispatchApplyWindowInsets(play.insets);
        idle();layout(play.root,2184,1968);idle();
        assertEquals(915,play.size().y);
        assertEquals(play.size(),ArrowPlayLayout.controlsSize(play.root,true,50));
        play.layout.close();
    }

    private void profile(boolean xbox){new ArrowToolbarSettings(activity).setXboxPreset(xbox);}
    private ArrowBoard board(int w,int h){return new ArrowBoard(activity,false,w,h,2);}
    private void assertPlayMatches(String label,ArrowBoard b,Play play){
        for(VirtualControllerElement e:play.pad.getElements()){
            FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)e.getLayoutParams();
            ArrowBoard.Item i=null;
            for(ArrowBoard.Item x:b.state.items)if(!x.custom && x.id==e.controlId())i=x;
            assertNotNull(label,i);
            RectF r=new RectF(p.leftMargin/2f,p.topMargin/2f,(p.leftMargin+p.width)/2f,(p.topMargin+p.height)/2f);
            String where=label+" "+i.label()+" play "+r+" preview "+i.box;
            assertEquals(where,r.left,i.box.left,.51f);assertEquals(where,r.top,i.box.top,.51f);
            assertEquals(where,r.width(),i.box.width(),.51f);assertEquals(where,r.height(),i.box.height(),.51f);
            assertEquals(where,e.enabled,i.visible);
        }
    }
    private void addCustom(ArrowBoard b){
        ArrowBoard.Item i=b.newButton();
        i.key=Key.B;i.behavior=ArrowCoverLayout.Mode.HOLD;
        b.applyButton(b.freeSlot(),i);
    }

    @Test public void foldingMidEditShowsWhatPlayWillShowAndComesBackExactly(){
        for(boolean xbox:new boolean[]{false,true})for(boolean savedBefore:new boolean[]{false,true}){
            String kind="xbox "+xbox+" saved "+savedBefore;
            profile(xbox);
            new ArrowProfiles(activity).front(new ArrowProfiles(activity).active(),xbox).edit().clear().commit();
            if(savedBefore){
                ArrowBoard first=board(2184,984);
                first.begin(0);first.drag(40,20);first.end(false);assertNull(first.save());
            }
            ArrowBoard b=board(2184,984);
            addCustom(b);
            b.select(3);b.begin(3);b.drag(-60,14);b.end(false);
            b.edit(()->b.item(5).visible=false);
            b.undo();
            ArrowBoard.State before=b.state.copy();
            Map<String,Object> disk=disk();
            for(int[] s:SCREENS){
                int h=s[1]/2;
                assertTrue(b.retarget(s[0],h,2)|(s[0]==2184&&h==984));
                assertEquals(kind,disk,disk());
                assertEquals(1,b.redo.size());assertEquals(2,b.undo.size());
                assertTrue(b.dirty());
            }
            b.retarget(2184,984,2);
            assertTrue(kind,before.same(b.state));
            b.redo();assertFalse(b.item(5).visible);b.undo();
            b.undo();b.undo();
            assertFalse(kind,b.dirty());
            b.redo();b.redo();
            assertTrue(kind,before.same(b.state));

            // What the folded preview shows is what play draws after saving.
            b.retarget(1080,1260,2);
            assertNull(b.save());
            Play play=new Play(activity,NONE,NONE);
            play.pad=new VirtualController(null,play.layout.controls(),activity);
            layout(play.layout.controls(),1080,1260);
            play.pad.refreshLayout();
            assertPlayMatches(kind,b,play);
            play.layout.close();
        }
    }

    @Test public void untouchedDraftOnAnyScreenMatchesAFreshlyOpenedEditor(){
        for(boolean xbox:new boolean[]{false,true}){
            profile(xbox);
            ArrowBoard b=board(2184,984);
            for(int[] s:SCREENS){
                b.retarget(s[0],s[1]/2,2);
                assertTrue(b.state.same(board(s[0],s[1]/2).state));
                assertFalse(b.dirty());
            }
        }
    }

    /** Every preference file, so nothing can be written unnoticed. */
    private Map<String,Object> disk(){
        Map<String,Object> all=new TreeMap<>();
        ArrowProfiles p=new ArrowProfiles(activity);
        all.put("index",new TreeMap<>(activity.getSharedPreferences("arrow_profiles_v1",0).getAll()));
        all.put("quick",new TreeMap<>(activity.getSharedPreferences("arrow_quick_controls",0).getAll()));
        for(String id:p.ids()){
            all.put(id,new TreeMap<>(p.controls(id).getAll()));
            for(boolean x:new boolean[]{false,true})all.put(id+x,new TreeMap<>(p.front(id,x).getAll()));
        }
        File[] files=new File(activity.getApplicationInfo().dataDir,"shared_prefs").listFiles();
        if(files!=null)for(File f:files)all.put("file "+f.getName(),f.length());
        return all;
    }
    private static String raw(int left,int top,int w,int h,boolean panel) throws Exception {
        JSONObject o=new JSONObject().put("LEFT",left).put("TOP",top).put("WIDTH",w).put("HEIGHT",h).put("ENABLED",true);
        if(panel)o.put("PANEL_W",2184).put("PANEL_H",984).put("LOCK",true).put("OPACITY",80);
        return o.toString();
    }
    /** Profiles as 0.5 to 1.0.0 left them, plus one damaged entry. */
    private void upgraded() throws Exception {
        ArrowProfiles p=new ArrowProfiles(activity);
        String classic=p.create("Edited classic",1,false),xbox=p.create("Edited Xbox",2,true);
        p.front(classic,false).edit().putString("6",raw(1700,700,190,190,false)).putString("12",raw(90,80,400,400,true))
                .putString("9","{broken").commit();
        p.front(xbox,true).edit().putString("6",raw(1500,300,170,170,true)).putString("13",raw(1200,480,410,410,true))
                .putString("8","{\"LEFT\":1,\"TOP\":1,\"WIDTH\":9,\"HEIGHT\":9,\"ENABLED\":true}").commit();
        ArrowCoverLayout.Pad pad=new ArrowCoverLayout.Pad(Key.OFF,.5f,.5f,.1f,.1f);
        pad.shortcut=new ArrowShortcut("Copy","Ctrl+C");pad.behavior=ArrowCoverLayout.Mode.TOGGLE;pad.caption="Clip";
        p.front(xbox,true).edit().putString(ArrowCoverLayout.EXTRAS,new JSONArray().put(ArrowCoverLayout.writePad(pad)).toString()).commit();
        p.controls(xbox).edit().putString("shortcuts","[{\"label\":\"Copy\",\"chord\":\"Ctrl+C\",\"symbol\":3}]").commit();
        p.setStartup(xbox);
    }
    private ArrowLayoutEditor editor(boolean rear,int w,int h){
        ArrowLayoutEditor e=new ArrowLayoutEditor(activity,rear,w,h,rear?1:2,()->{});
        e.show(()->{});idle();
        layout(e.dialog.findViewById(android.R.id.content),1700,1500);
        return e;
    }
    private static View tag(ArrowLayoutEditor e,String tag){return e.dialog.findViewById(android.R.id.content).findViewWithTag(tag);}
    private static void click(ArrowLayoutEditor e,String text){
        ArrowEditingTest.find(e.dialog.findViewById(android.R.id.content),text).performClick();idle();
    }

    @Test public void openingTryingFoldingAndCancellingWriteNothing() throws Exception {
        upgraded();
        ArrowProfiles p=new ArrowProfiles(activity);
        for(String id:p.ids()){
            p.activate(id);
            Map<String,Object> before=disk();
            for(boolean rear:new boolean[]{false,true}){
                ArrowLayoutEditor e=editor(rear,rear?720:2184,rear?1360:984);
                assertFalse(e.board.dirty());
                click(e,"Try");
                tag(e,"try").performClick();
                e.retarget(1080,1260,2);
                e.board.edit(()->e.board.item(0).visible=false);
                assertTrue(e.board.dirty());
                click(e,"Try");
                e.dialog.onBackPressed();
                assertNull(e.trying);
                e.dialog.onBackPressed();
                AlertDialog ask=ShadowAlertDialog.getLatestAlertDialog();
                ask.getButton(AlertDialog.BUTTON_POSITIVE).performClick();idle();
                assertFalse(e.dialog.isShowing());assertFalse(e.committed());
                ArrowLayoutEditor clean=editor(rear,rear?720:2184,rear?1360:984);
                click(clean,"Save");
                assertFalse(clean.committed());assertFalse(clean.dialog.isShowing());
            }
            assertEquals(p.name(id),before,disk());
        }
    }

    @Test public void editingOneControlOnTheCoverLeavesTheOthersExactlyAsSaved() throws Exception {
        upgraded();
        ArrowProfiles p=new ArrowProfiles(activity);
        String xbox=p.startup(),classic=p.ids().get(1);
        for(String id:new String[]{xbox,classic}){
            boolean x=id.equals(xbox);
            p.activate(id);
            Map<String,Object> index=new TreeMap<>(activity.getSharedPreferences("arrow_profiles_v1",0).getAll());
            Map<String,Object> options=new TreeMap<>(p.controls(id).getAll());
            String a=p.front(id,x).getString("6",null),other=p.front(id,x).getString(x?"13":"12",null);
            ArrowBoard b=board(1080,1260);
            int lt=-1;
            for(int n=0;n<b.count();n++)if(b.item(n).id==2)lt=n;
            b.begin(lt);b.drag(0,60);b.end(false);
            int face=-1;
            for(int n=0;n<b.count();n++)if(b.item(n).id==6)face=n;
            final int at=face;
            b.edit(()->b.item(at).opacity=33);
            assertNull(b.save());
            assertEquals(other,p.front(id,x).getString(x?"13":"12",null));
            JSONObject was=new JSONObject(a),now=new JSONObject(p.front(id,x).getString("6",null));
            for(String k:new String[]{"LEFT","TOP","WIDTH","HEIGHT"})assertEquals(was.getInt(k),now.getInt(k));
            assertEquals(was.optInt("PANEL_W"),now.optInt("PANEL_W"));
            assertEquals(33,now.getInt("OPACITY"));
            assertEquals(options,new TreeMap<>(p.controls(id).getAll()));
            assertEquals(index,new TreeMap<>(activity.getSharedPreferences("arrow_profiles_v1",0).getAll()));
            ArrowBoard again=board(1080,1260);
            assertEquals(b.item(lt).box.top,again.item(lt).box.top,.51f);
            if(x){
                ArrowBoard.Item custom=again.item(again.count()-1);
                assertEquals("Ctrl+C",custom.shortcut.chord);assertEquals("Clip",custom.label());
                assertEquals(ArrowCoverLayout.Mode.TOGGLE,custom.behavior);
            }
            // Saving a damaged entry repairs it with the default the preview showed.
            assertNotNull(new JSONObject(p.front(id,x).getString(x?"8":"9",null)).getString("WIDTH"));
        }
    }

    @Test public void onlyRealChangesCountAsEdits(){
        ArrowBoard b=board(2184,984);
        b.begin(3);b.drag(40,0);b.drag(0,0);
        b.state.grid=b.state.grid.copy();
        b.end(true);
        b.edit(()->{});
        assertTrue(b.undo.isEmpty());assertFalse(b.dirty());
        b.edit(()->b.item(0).opacity=40);
        b.edit(()->b.item(0).opacity=100);
        assertEquals(2,b.undo.size());assertFalse(b.dirty());
        b.undo();assertTrue(b.dirty());b.edit(()->{});assertEquals(1,b.redo.size());
    }

    private static void touch(View v,int action,float x,float y){
        MotionEvent e=MotionEvent.obtain(1,10,action,x,y,0);
        try {v.dispatchTouchEvent(e);} finally {e.recycle();}
    }
    /** A point on the preview for the middle of one control. */
    private static float[] at(ArrowLayoutEditor e,int n){
        View canvas=e.canvas;
        float[] f=ArrowEditorCanvas.fit(canvas.getWidth(),canvas.getHeight(),e.board,2);
        RectF b=e.board.item(n).box;
        return new float[]{f[1]+b.centerX()*f[0],f[2]+b.centerY()*f[0]};
    }

    @Test public void tryAnswersAtThePreviewedPlaceWithoutSendingOrChangingAnything(){
        for(boolean xbox:new boolean[]{true,false}){
            profile(xbox);
            ArrowLayoutEditor e=editor(false,2184,xbox?984:1968);
            ArrowBoard b=e.board;
            int a=-1;
            for(int n=0;n<b.count();n++)if(b.item(n).id==6)a=n;
            b.select(a);b.begin(a);b.drag(-90,30);b.end(false);
            ArrowBoard.Item extra=b.newButton();
            extra.key=Key.OFF;extra.shortcut=new ArrowShortcut("Copy","Ctrl+C");extra.behavior=ArrowCoverLayout.Mode.TOGGLE;
            int custom=b.freeSlot();b.applyButton(custom,extra);
            ArrowBoard.State draft=b.state.copy();
            Map<String,Object> disk=disk();
            int history=b.undo.size();
            click(e,"Try");
            layout(e.dialog.findViewById(android.R.id.content),1700,1500);idle();
            layout(e.dialog.findViewById(android.R.id.content),1700,1500);
            TextView held=(TextView)tag(e,"held");
            assertTrue(held.isShown());assertFalse(ArrowEditingTest.find(e.dialog.findViewById(android.R.id.content),"Save").isShown());
            float[] p=at(e,a);
            touch(e.trying,MotionEvent.ACTION_DOWN,p[0],p[1]);
            assertEquals("Held · A",held.getText().toString());
            touch(e.trying,MotionEvent.ACTION_UP,p[0],p[1]);
            assertEquals("Released · A",held.getText().toString());
            p=at(e,custom);
            touch(e.trying,MotionEvent.ACTION_DOWN,p[0],p[1]);touch(e.trying,MotionEvent.ACTION_UP,p[0],p[1]);
            assertEquals("Held · Copy",held.getText().toString());
            // Losing the window lets go, even of a switched-on toggle.
            e.trying.onWindowFocusChanged(false);
            assertEquals("Released · Copy",held.getText().toString());
            assertTrue(e.trying.pad.held().isEmpty());
            p=at(e,a);
            touch(e.trying,MotionEvent.ACTION_DOWN,p[0],p[1]);
            e.pause();
            assertTrue(e.trying.pad.held().isEmpty());
            touch(e.trying,MotionEvent.ACTION_CANCEL,p[0],p[1]);
            touch(e.trying,MotionEvent.ACTION_DOWN,p[0],p[1]);
            ArrowTryPanel open=e.trying;
            e.dialog.onBackPressed();
            assertTrue(e.dialog.isShowing());assertNull(e.trying);
            assertTrue(open.pad.held().isEmpty());
            assertTrue(draft.same(b.state));assertEquals(history,b.undo.size());assertEquals(disk,disk());
            e.dismiss();idle();
        }
    }

    @Test public void foldingWhileHoldingInTryLetsGoAndKeepsTrying(){
        profile(true);
        ArrowLayoutEditor e=editor(false,2184,984);
        click(e,"Try");
        View content=e.dialog.findViewById(android.R.id.content);
        layout(content,1700,1500);
        float[] p=at(e,3);
        touch(e.trying,MotionEvent.ACTION_DOWN,p[0],p[1]);
        ArrowTryPanel old=e.trying;
        assertEquals(1,old.pad.held().size());
        e.retarget(1080,1260,2);
        assertTrue(old.pad.held().isEmpty());
        assertNotNull(e.trying);assertNotSame(old,e.trying);
        layout(content,800,1500);
        assertEquals(1080,e.trying.front.getWidth());assertEquals(1260,e.trying.front.getHeight());
        e.dismiss();idle();
        assertTrue(e.trying==null);
    }

    @Test public void foldWaitsForAnOpenDialogSoItsNumbersStayValid(){
        profile(true);
        ArrowLayoutEditor e=editor(false,2184,984);
        click(e,"Properties");
        AlertDialog box=ShadowAlertDialog.getLatestAlertDialog();
        e.retarget(1080,1260,2);
        assertEquals(1092,e.board.w,.01f);
        ArrowEditingTest.find(box.findViewById(android.R.id.content),"Visible").performClick();
        box.getButton(AlertDialog.BUTTON_POSITIVE).performClick();idle();
        assertEquals(540,e.board.w,.01f);
        assertFalse(e.board.item(0).visible);
        e.board.undo();assertTrue(e.board.item(0).visible);
        e.dismiss();
    }

    @Test public void coverTryUsesTheGripViewAndReleases(){
        ArrowLayoutEditor e=editor(true,720,1360);
        click(e,"Try");
        layout(e.dialog.findViewById(android.R.id.content),1700,1500);
        float[] p=at(e,0);
        touch(e.trying,MotionEvent.ACTION_DOWN,p[0],p[1]);
        assertEquals("Held · L1",((TextView)tag(e,"held")).getText().toString());
        e.trying.onWindowFocusChanged(false);
        assertTrue(e.trying.cover.held().isEmpty());
        e.dismiss();
    }

    @Test public void aControllerWithAStreamCannotShowADraft(){
        VirtualController live=new VirtualController(org.mockito.Mockito.mock(ControllerHandler.class),new FrameLayout(activity),activity);
        assertThrows(IllegalStateException.class,()->live.preview(new ArrowTryLayout(true,false),()->{}));
    }

    @Test public void offlineEditorNeedsNoPcAndOnlySaveChangesTheProfile() throws Exception {
        profile(true);
        Activity files=Robolectric.buildActivity(ArrowProfileFiles.class).setup().visible().get();
        idle();
        View row=ShadowAlertDialog.getLatestAlertDialog().findViewById(android.R.id.content).findViewWithTag("edit.layout");
        row.performClick();
        Intent next=Shadows.shadowOf(files).getNextStartedActivity();
        assertEquals(ArrowOfflineEditor.class.getName(),next.getComponent().getClassName());
        assertFalse(activity.getPackageManager().getActivityInfo(next.getComponent(),0).exported);
        files.finish();
        for(boolean save:new boolean[]{false,true}){
            Map<String,Object> before=disk();
            ActivityController<ArrowOfflineEditor> c=Robolectric.buildActivity(ArrowOfflineEditor.class).setup().visible();
            ArrowOfflineEditor a=c.get();idle();
            assertNotNull(a.editor);
            View root=((FrameLayout)a.findViewById(android.R.id.content)).getChildAt(0);
            Point area=ArrowPlayLayout.controlsSize(root,true,50);
            assertEquals(area.x/2f,a.editor.board.w,.01f);assertEquals(area.y/2f,a.editor.board.h,.01f);
            ArrowBoard b=a.editor.board;
            b.begin(0);b.drag(30,10);b.end(false);
            Configuration turned=new Configuration(a.getResources().getConfiguration());
            a.onConfigurationChanged(turned);idle();
            layout(root,1080,2520);idle();
            assertEquals(540,b.w,.01f);assertEquals(630,b.h,.01f);assertTrue(b.dirty());
            layout(root,2184,1968);idle();
            c.pause().stop();
            assertEquals(before,disk());
            c.start().resume();
            if(save)click(a.editor,"Save");
            else {
                a.editor.dialog.onBackPressed();
                ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            }
            idle();
            assertTrue(a.isFinishing());
            assertEquals(!save,before.equals(disk()));
            c.destroy();
        }
    }

    private static android.graphics.Bitmap draw(View v){
        android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(v.getWidth(),v.getHeight(),android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c=new android.graphics.Canvas(b);
        c.drawColor(0xff000000);v.draw(c);
        return b;
    }
    private static void write(android.graphics.Bitmap b,String name) throws Exception {
        try(java.io.FileOutputStream out=new java.io.FileOutputStream("build/"+name+".png")){
            b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);
        }
    }
    /** Pixel by pixel. The saved pictures are the visual comparison in VALIDATION.md. */
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test public void tryDrawsExactlyWhatPlayDrawsAfterSaving() throws Exception {
        profile(true);
        Object[][] cases={{"unfolded",2184,1968,SIDE},{"folded",1080,2520,TOP},{"narrow",720,1280,NONE}};
        for(Object[] c:cases){
            int w=(int)c[1],h=(int)c[2];
            new ArrowProfiles(activity).front(new ArrowProfiles(activity).active(),true).edit().clear().commit();
            Play play=new Play(activity,NONE,(Insets)c[3]);
            play.show(w,h,false);
            Point area=ArrowPlayLayout.controlsSize(play.root,true,50);
            ArrowLayoutEditor e=new ArrowLayoutEditor(activity,false,area.x,area.y,2,()->{});
            e.show(()->{});idle();
            View content=e.dialog.findViewById(android.R.id.content);
            layout(content,w,h);
            ArrowBoard b=e.board;
            b.select(3);b.begin(3);b.drag(-24,30);b.end(false);
            addCustom(b);
            click(e,"Move");
            layout(content,w,h);idle();layout(content,w,h);
            write(draw(content),"a2-edit-"+c[0]);
            click(e,"Try");
            layout(content,w,h);idle();layout(content,w,h);
            android.graphics.Bitmap tried=draw(e.trying.front);
            float[] p=at(e,3);
            touch(e.trying,MotionEvent.ACTION_DOWN,p[0],p[1]);
            layout(content,w,h);
            write(draw(content),"a2-try-"+c[0]);
            touch(e.trying,MotionEvent.ACTION_UP,p[0],p[1]);
            click(e,"Done");
            click(e,"Save");
            assertTrue(e.committed());
            play.show(w,h,true);
            View panel=play.layout.controls();
            for(int n=0;n<play.layout.controls().getChildCount();n++){
                View v=play.layout.controls().getChildAt(n);
                if("Edit gamepad".contentEquals(String.valueOf(v.getContentDescription())))v.setVisibility(View.INVISIBLE);
            }
            assertEquals(area,play.size());
            assertTrue(c[0]+" differs from play",tried.sameAs(draw(panel)));
            play.background.setBackgroundColor(0xff30303a);
            write(draw(play.root),"a2-play-"+c[0]);
            play.layout.close();
        }
    }
}
