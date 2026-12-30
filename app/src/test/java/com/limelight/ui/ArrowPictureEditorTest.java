package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import com.limelight.binding.input.virtual_controller.VirtualController;
import java.io.FileOutputStream;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.json.JSONException;
import org.json.JSONObject;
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

/** Placing the video: the draft, both previews and play agree, and nothing else in the profile changes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w1092dp-h984dp-land-xhdpi",
        shadows=com.limelight.shadows.ShadowMoonBridge.class)
public class ArrowPictureEditorTest {
    private static final double WIDE=16/9.;
    private Activity activity;

    @Before public void open(){
        activity=Robolectric.buildActivity(Activity.class).setup().visible().get();
        com.limelight.preferences.PreferenceConfiguration.readPreferences(activity);
    }
    @After public void close(){activity.finish();idle();}
    private static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}

    /** A window with chosen insets and the views of the stream screen. */
    private final class Play {
        final FrameLayout root;
        final StreamView stream;
        final ArrowPlayLayout layout;
        final VirtualController pad;
        ArrowPlayLayout.Places places=new ArrowPlayLayout.Places(){
            public ArrowPicture at(String screen){return new ArrowToolbarSettings(activity).picture(screen);}
            public void placed(boolean placed){}
        };
        Play(Insets camera){
            WindowInsets insets=new WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.displayCutout(),camera).build().toWindowInsets();
            root=new FrameLayout(activity){@Override public WindowInsets getRootWindowInsets(){return insets;}};
            root.setBackgroundColor(0xff000000);
            View background=new View(activity);root.addView(background,new FrameLayout.LayoutParams(-1,-1));
            stream=new StreamView(activity);stream.setDesiredAspectRatio(WIDE);
            root.addView(stream,new FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
            VirtualController[] made=new VirtualController[1];
            layout=new ArrowPlayLayout(root,stream,background,()->made[0].refreshLayout());
            pad=made[0]=new VirtualController(null,layout.controls(),activity);
        }
        void show(int w,int h,boolean split){
            for(int n=0;n<3;n++){size(root,w,h);layout.set(split,50,WIDE,places);idle();}
            size(root,w,h);pad.refreshLayout();size(root,w,h);
        }
        Rect picture(){return new Rect(stream.getLeft(),stream.getTop(),stream.getRight(),stream.getBottom());}
    }
    private static void refresh(View v){
        v.forceLayout();
        if(v instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)v).getChildCount();i++)refresh(((android.view.ViewGroup)v).getChildAt(i));
    }
    private static void size(View v,int w,int h){
        refresh(v);
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    private ArrowPlayLayout.Screen screen(int w,int h,boolean split,Insets camera,String key){
        Play p=new Play(camera);size(p.root,w,h);
        ArrowPlayLayout.Screen s=ArrowPlayLayout.screen(p.root,split,50,WIDE,WIDE,false,false);
        p.layout.close();
        return key==null?s:new ArrowPlayLayout.Screen(s.width,s.height,s.area,s.panel,s.automatic,s.split,s.aspect,key);
    }
    private ArrowPlayLayout.Screen screen(int w,int h,boolean split){return screen(w,h,split,Insets.NONE,null);}
    private void handheld(boolean on){new ArrowToolbarSettings(activity).setXboxPreset(on);}
    private Map<String,Object> disk(){
        Map<String,Object> all=new TreeMap<>();
        ArrowProfiles p=new ArrowProfiles(activity);
        all.put("index",new TreeMap<>(activity.getSharedPreferences("arrow_profiles_v1",0).getAll()));
        for(String id:p.ids()){
            all.put(id,new TreeMap<>(p.controls(id).getAll()));
            for(boolean x:new boolean[]{false,true})all.put(id+x,new TreeMap<>(p.front(id,x).getAll()));
        }
        return all;
    }
    private Map<String,Object> front(boolean xbox){
        ArrowProfiles p=new ArrowProfiles(activity);
        return new TreeMap<>(p.front(p.active(),xbox).getAll());
    }
    private static void drag(ArrowBoard b,int corner,float dx,float dy){b.beginPicture(corner);b.dragPicture(dx,dy);b.end(false);}
    private static void snapping(ArrowBoard b,boolean on){b.state.grid.centers=b.state.grid.edges=on;}
    private static Rect px(ArrowBoard b){return b.screen.picture(b.picture());}

    @Test public void automaticPreviewIsWherePlayDrawsOnEveryScreen(){
        for(int[] s:new int[][]{{2184,1968},{1968,2184},{2520,1080},{1080,2520},{720,1280}})for(boolean split:new boolean[]{false,true})
            for(Insets camera:new Insets[]{Insets.NONE,Insets.of(95,0,0,0),Insets.of(0,95,0,0),Insets.of(0,0,95,0)}){
                Play p=new Play(camera);p.show(s[0],s[1],split);
                assertEquals(s[0]+" "+split+" "+camera,p.picture(),screen(s[0],s[1],split,camera,null).automatic);
                p.layout.close();
            }
        // The other two scale modes and the top position in Classic.
        for(int mode=0;mode<3;mode++){
            FrameLayout root=new FrameLayout(activity);
            StreamView v=new StreamView(activity);
            if(mode!=1)v.setDesiredAspectRatio(WIDE);
            v.setFillDisplay(mode==0);
            root.addView(v,new FrameLayout.LayoutParams(-1,-1,mode==2?android.view.Gravity.TOP|android.view.Gravity.CENTER_HORIZONTAL:android.view.Gravity.CENTER));
            size(root,2184,1968);
            assertEquals(new Rect(v.getLeft(),v.getTop(),v.getRight(),v.getBottom()),
                    ArrowPlayLayout.screen(root,false,50,WIDE,v.automaticAspect(),v.fills(),mode==2).automatic);
        }
    }

    @Test public void draggingSnapsKeepsTheShapeAndStaysOnTheScreen(){
        for(boolean split:new boolean[]{false,true}){
            handheld(split);
            ArrowPlayLayout.Screen s=screen(2184,1968,split);
            ArrowBoard b=new ArrowBoard(activity,s,2);
            assertNull(b.picture());assertEquals(s.automatic,px(b));
            drag(b,0,-300,-300);
            Rect r=px(b);
            assertEquals(WIDE,r.width()/(double)r.height(),.005);
            assertEquals(s.automatic.left,r.left,1);assertEquals(s.automatic.top,r.top,1);
            // Close to the middle it lines up, and says where.
            float toMiddle=(s.area.centerX()-r.centerX())/2f+3;
            b.beginPicture(ArrowPicture.BODY);b.dragPicture(toMiddle,0);
            assertEquals(s.area.exactCenterX(),px(b).exactCenterX(),1);
            assertEquals(s.area.exactCenterX()/2,b.pictureGuideX,.01f);
            b.end(false);
            assertTrue(Float.isNaN(b.pictureGuideX));
            snapping(b,false);
            int before=px(b).left;
            drag(b,ArrowPicture.BODY,3,0);
            assertEquals(before+6,px(b).left,1);
            // Any pull ends inside the screen, at least a fifth of the largest size.
            Random random=new Random(7);
            for(int n=0;n<400;n++){
                b.setFreeShape(n%5==0);
                drag(b,random.nextInt(5)-1,random.nextInt(3000)-1500,random.nextInt(3000)-1500);
                Rect p=px(b);
                assertTrue(p+" in "+s.area,s.area.contains(p));
                assertTrue(p.width()>50&&p.height()>50);
                if(!b.freeShape)assertEquals(WIDE,p.width()/(double)p.height(),.02);
            }
        }
    }

    @Test public void handheldSnapsToTheTopOfThePad(){
        handheld(true);
        ArrowPlayLayout.Screen s=screen(1080,2520,true);
        ArrowBoard b=new ArrowBoard(activity,s,2);
        drag(b,0,-100,-60);
        float gap=(s.panel.top-px(b).bottom)/2f;
        drag(b,ArrowPicture.BODY,0,gap-4);
        assertEquals(s.panel.top,px(b).bottom,1);
        // It can also sit right over the controls, which stay exactly where they were.
        ArrowBoard.State controls=b.state.copy();
        drag(b,ArrowPicture.BODY,0,400);
        assertTrue(px(b).bottom>s.panel.top+100);
        for(int i=0;i<b.count();i++)assertTrue(controls.items.get(i).same(b.item(i)));
        assertNull(b.save());
        ArrowProfiles p=new ArrowProfiles(activity);
        assertEquals("[picture_"+s.key+"]",front(true).keySet().toString());
        assertTrue(p.front(p.active(),false).getAll().isEmpty());
    }

    @Test public void savingOnOneScreenLeavesUntouchedDefaultsToTheOther(){
        handheld(true);
        ArrowPlayLayout.Screen open=screen(2184,1968,true),closed=screen(1080,2520,true);
        ArrowBoard.State first=new ArrowBoard(activity,closed,2).state;
        ArrowBoard b=new ArrowBoard(activity,open,2);
        b.begin(3);b.drag(-40,20);b.end(false);
        assertNull(b.save());
        assertEquals("["+b.item(3).id+"]",front(true).keySet().toString());
        ArrowBoard after=new ArrowBoard(activity,closed,2);
        for(int i=0;i<after.count();i++)if(i!=3)assertTrue(first.items.get(i).same(after.item(i)));
    }

    @Test public void historyResetAndDiscardTreatThePictureLikeAnyEdit(){
        ArrowPlayLayout.Screen s=screen(2184,1968,false);
        Map<String,Object> disk=disk();
        ArrowBoard b=new ArrowBoard(activity,s,2);
        drag(b,0,-200,-200);
        Rect one=px(b);
        b.begin(3);b.drag(-60,40);b.end(false);
        drag(b,ArrowPicture.BODY,100,100);
        Rect two=px(b);
        assertEquals(3,b.undo.size());
        b.undo();assertEquals(one,px(b));b.undo();b.undo();
        assertNull(b.picture());assertFalse(b.dirty());
        b.redo();b.redo();b.redo();assertEquals(two,px(b));
        // Only the picture returns to automatic.
        RectF moved=new RectF(b.item(3).box);
        b.automaticPicture();
        assertNull(b.picture());assertEquals(moved,b.item(3).box);assertTrue(b.dirty());
        b.undo();assertEquals(two,px(b));
        b.reset();assertNull(b.picture());
        b.undo();assertEquals(two,px(b));
        // Cancelled and pointless drags aren't edits.
        int edits=b.undo.size();
        b.beginPicture(ArrowPicture.BODY);b.dragPicture(-300,0);b.end(true);
        assertEquals(two,px(b));
        b.beginPicture(0);b.dragPicture(-90,-90);b.dragPicture(0,0);b.end(false);
        assertEquals(edits,b.undo.size());
        assertEquals(disk,disk());
        ArrowBoard fresh=new ArrowBoard(activity,s,2);
        snapping(fresh,false);
        fresh.beginPicture(ArrowPicture.BODY);fresh.dragPicture(40,40);fresh.dragPicture(0,0);fresh.end(false);
        assertNull(fresh.picture());
        assertTrue(fresh.undo.isEmpty());
    }

    @Test public void eachScreenKeepsItsOwnPictureThroughFoldsWithoutDrift(){
        handheld(true);
        ArrowPlayLayout.Screen open=screen(2184,1968,true,Insets.NONE,"open_land"),closed=screen(1080,2520,true,Insets.NONE,"closed_port"),
                split=screen(1090,1968,true,Insets.NONE,"open_port"),side=screen(2184,1968,true,Insets.of(95,0,0,0),"open_land");
        ArrowBoard b=new ArrowBoard(activity,open,2);
        drag(b,0,-133,-77);drag(b,ArrowPicture.BODY,61,37);
        Rect at=px(b);
        ArrowPicture exact=b.picture();
        for(int n=0;n<50;n++){
            for(ArrowPlayLayout.Screen s:new ArrowPlayLayout.Screen[]{closed,split,side}){
                assertTrue(b.retarget(s,2));
                assertTrue(s.area.contains(px(b)));
                assertEquals(s==side,b.picture()!=null);
            }
            b.retarget(open,2);
        }
        assertSame(exact,b.picture());assertEquals(at,px(b));assertEquals(2,b.undo.size());
        b.retarget(closed,2);
        drag(b,0,-50,-50);
        Rect folded=px(b);
        b.retarget(open,2);assertEquals(at,px(b));
        assertNull(b.save());
        // Moving the picture there and back again ends on the same pixel.
        snapping(b,false);
        for(int n=0;n<200;n++){drag(b,ArrowPicture.BODY,7.3f,3.1f);drag(b,ArrowPicture.BODY,-7.3f,-3.1f);}
        assertEquals(at,px(b));
        ArrowBoard again=new ArrowBoard(activity,closed,2);
        assertEquals(folded,px(again));
        // A reset on this screen leaves the other one alone.
        again.reset();assertNull(again.save());
        assertEquals("[open_land]",ArrowPicture.loadAll(new ArrowProfiles(activity).front(new ArrowProfiles(activity).active(),true)).keySet().toString());
    }

    @Test public void theScreenNameFollowsTheDeviceNotTheKeyboard(){
        assertEquals("open_land",screen(2184,1968,false).key);
        assertEquals("open_land",screen(2184,700,false).key);
        assertEquals("open_land",screen(900,1968,false).key);
    }
    @Config(qualifiers="w540dp-h1260dp-port-xhdpi")
    @Test public void aFoldedPortraitScreenHasItsOwnName(){assertEquals("closed_port",screen(1080,2520,false).key);}
    @Config(qualifiers="w1260dp-h540dp-land-xhdpi")
    @Test public void aFoldedLandscapeScreenHasItsOwnName(){assertEquals("closed_land",screen(2520,1080,false).key);}

    @Test public void damagedPlacesAreAutomaticAndStayUntilSomethingReplacesThem(){
        ArrowPlayLayout.Screen s=screen(2184,1968,false);
        ArrowProfiles p=new ArrowProfiles(activity);
        String key="picture_"+s.key;
        for(String bad:new String[]{"","{","[]","{\"X\":0}","{\"X\":2,\"Y\":0,\"SIZE\":1,\"STRETCH\":1}","{\"X\":0,\"Y\":0,\"SIZE\":0,\"STRETCH\":1}",
                "{\"X\":\"NaN\",\"Y\":0,\"SIZE\":1,\"STRETCH\":1}","{\"X\":0,\"Y\":0,\"SIZE\":1,\"STRETCH\":1e9}"}){
            p.front(p.active(),false).edit().putString(key,bad).commit();
            Map<String,Object> disk=disk();
            Play play=new Play(Insets.NONE);play.show(2184,1968,false);
            assertEquals(bad,s.automatic,play.picture());play.layout.close();
            ArrowBoard b=new ArrowBoard(activity,s,2);
            assertNull(b.picture());assertFalse(b.dirty());
            assertEquals(disk,disk());
            drag(b,0,-100,-100);assertNull(b.save());
            assertTrue(new ArrowToolbarSettings(activity).picture(s.key).same(b.picture()));
        }
        p.front(p.active(),false).edit().remove(key).putInt(key,3).commit();
        assertNull(new ArrowToolbarSettings(activity).picture(s.key));
    }

    @Test public void copiesKeepPicturesAndOlderFilesStillImport() throws Exception {
        ArrowProfiles p=new ArrowProfiles(activity);
        String id=p.active();
        assertFalse(p.export(id).getJSONObject("classic").has("pictures"));
        String old=p.copyIn(p.export(id),"From 1.0");
        assertTrue(ArrowPicture.loadAll(p.front(old,false)).isEmpty());
        ArrowPicture a=new ArrowPicture(1/3.,2/7.,.613,1),b=new ArrowPicture(1,0,.2,1.5);
        p.front(id,false).edit().putString("picture_open_land",a.text()).putString("picture_closed_port","{broken").commit();
        p.front(id,true).edit().putString("picture_closed_port",b.text()).commit();
        JSONObject file=new JSONObject(p.export(id).toString(2));
        String copy=p.copyIn(file,"Copy");
        assertEquals("[picture_open_land]",ArrowPicture.loadAll(p.front(copy,false)).keySet().toString().replace("[","[picture_"));
        ArrowPicture back=ArrowPicture.load(p.front(copy,false),"open_land");
        assertEquals(a.x,back.x,0);assertEquals(a.y,back.y,0);assertEquals(a.size,back.size,0);
        assertTrue(b.same(ArrowPicture.load(p.front(copy,true),"closed_port")));
        int profiles=p.ids().size();
        file.getJSONObject("xbox").getJSONObject("pictures").getJSONObject("closed_port").put("SIZE",9);
        try {p.copyIn(file,"Bad");fail("accepted a broken picture");} catch(JSONException expected) {}
        assertEquals(profiles,p.ids().size());
    }

    private ArrowLayoutEditor editor(ArrowPlayLayout.Screen s,int w,int h){
        ArrowLayoutEditor e=new ArrowLayoutEditor(activity,s,2,()->{});
        e.show(()->{});idle();
        settle(e,w,h);
        return e;
    }
    private static View content(ArrowLayoutEditor e){return e.dialog.findViewById(android.R.id.content);}
    private static void settle(ArrowLayoutEditor e,int w,int h){size(content(e),w,h);idle();size(content(e),w,h);}
    private static void click(ArrowLayoutEditor e,String text){ArrowEditingTest.find(content(e),text).performClick();idle();}
    private static View tag(ArrowLayoutEditor e,String tag){return content(e).findViewWithTag(tag);}
    private static void touch(View v,int action,float x,float y){
        MotionEvent e=MotionEvent.obtain(1,10,action,x,y,0);
        try {v.dispatchTouchEvent(e);} finally {e.recycle();}
    }
    /** Pulls a point of the picture across the preview, in window pixels. */
    private static void pull(ArrowLayoutEditor e,float fx,float fy,float dx,float dy){
        float[] f=ArrowEditorCanvas.fit(e.canvas.getWidth(),e.canvas.getHeight(),e.board,2);
        RectF b=e.board.pictureBox();
        float x=f[1]+(b.left+b.width()*fx)*f[0],y=f[2]+(b.top+b.height()*fy)*f[0];
        touch(e.canvas,MotionEvent.ACTION_DOWN,x,y);
        touch(e.canvas,MotionEvent.ACTION_MOVE,x+dx/2*f[0],y+dy/2*f[0]);
        touch(e.canvas,MotionEvent.ACTION_UP,x+dx/2*f[0],y+dy/2*f[0]);
    }

    @Test public void theToolWorksByTouchAndCancelWritesNothing(){
        handheld(true);
        ArrowPlayLayout.Screen s=screen(2184,1968,true);
        Map<String,Object> disk=disk();
        ArrowLayoutEditor e=editor(s,2184,1968);
        e.board.item(3);
        click(e,"Picture");settle(e,2184,1968);
        assertTrue(((TextView)tag(e,"scope")).getText().toString().endsWith("landscape"));
        assertTrue(((TextView)tag(e,"scope")).getText().toString().contains("Xbox handheld"));
        assertFalse(tag(e,"picture.auto").isEnabled());
        ArrowBoard.State controls=e.board.state.copy();
        pull(e,1,1,-400,-225);
        Rect small=px(e.board);
        assertEquals(s.automatic.width()-400,small.width(),6);
        assertEquals(s.automatic.left,small.left,1);
        pull(e,.5f,.5f,200,500);
        assertEquals(small.width(),px(e.board).width());
        assertEquals(small.left+200,px(e.board).left,6);assertEquals(small.top+500,px(e.board).top,6);
        // Touching beside the picture does nothing, even on a control.
        int edits=e.board.undo.size();
        touch(e.canvas,MotionEvent.ACTION_DOWN,3,3);touch(e.canvas,MotionEvent.ACTION_MOVE,300,300);touch(e.canvas,MotionEvent.ACTION_UP,300,300);
        assertEquals(edits,e.board.undo.size());
        for(int i=0;i<e.board.count();i++)assertTrue(controls.items.get(i).same(e.board.item(i)));
        // A second finger or a fold drops an unfinished drag.
        Rect kept=px(e.board);
        float[] f=ArrowEditorCanvas.fit(e.canvas.getWidth(),e.canvas.getHeight(),e.board,2);
        RectF b=e.board.pictureBox();
        touch(e.canvas,MotionEvent.ACTION_DOWN,f[1]+b.centerX()*f[0],f[2]+b.centerY()*f[0]);
        touch(e.canvas,MotionEvent.ACTION_MOVE,f[1]+b.centerX()*f[0]-90,f[2]+b.centerY()*f[0]);
        assertNotEquals(kept,px(e.board));
        e.retarget(screen(1080,2520,true,Insets.NONE,"closed_port"),2);
        e.retarget(s,2);
        assertEquals(kept,px(e.board));
        // Stretching is a choice, and one tap brings the video's own shape back.
        tag(e,"picture.shape").performClick();
        pull(e,1,1,-300,0);
        assertTrue(Math.abs(e.board.picture().stretch-1)>.05);
        tag(e,"picture.shape").performClick();
        assertEquals(1,e.board.picture().stretch,0);
        click(e,"Try");settle(e,2184,1968);click(e,"Done");
        e.dialog.onBackPressed();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();idle();
        assertFalse(e.dialog.isShowing());assertFalse(e.committed());
        assertEquals(disk,disk());
    }

    @Test public void theCoverHasNoPictureTool(){
        ArrowLayoutEditor e=new ArrowLayoutEditor(activity,true,720,1360,1,()->{});
        e.show(()->{});idle();
        assertFalse(ArrowEditingTest.find(content(e),"Picture").isShown());
        e.dismiss();
    }

    @Test public void playFollowsANewWindowOnItsOwn(){
        // Inside a real window, so the change made during layout has to settle without help.
        ArrowProfiles p=new ArrowProfiles(activity);
        ArrowPicture place=new ArrowPicture(1,1,.5,1);
        p.front(p.active(),true).edit().putString("picture_open_land",place.text()).commit();
        handheld(true);
        Play play=new Play(Insets.NONE);
        FrameLayout window=new FrameLayout(activity);
        window.addView(play.root,new FrameLayout.LayoutParams(1600,1400));
        activity.setContentView(window);idle();
        play.layout.set(true,50,WIDE,play.places);idle();
        for(int[] s:new int[][]{{1600,1400},{900,1800},{1600,1400},{1700,700}}){
            play.root.setLayoutParams(new FrameLayout.LayoutParams(s[0],s[1]));
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(100,java.util.concurrent.TimeUnit.MILLISECONDS);
            if(play.root.getWidth()!=s[0]||play.root.getHeight()!=s[1])continue; // The test display is smaller.
            Rect r=play.picture();
            assertEquals(s[0],r.right);assertEquals(s[1],r.bottom);
            assertEquals(play.root.getHeight(),play.layout.controls().getBottom());
        }
        play.layout.close();
    }

    private static Bitmap draw(View v){
        Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }
    private static void write(Bitmap b,String name) throws Exception {
        try(FileOutputStream f=new FileOutputStream("build/"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,f);}
    }
    private static int differs(Bitmap a,Bitmap b){
        assertEquals(a.getWidth(),b.getWidth());assertEquals(a.getHeight(),b.getHeight());
        int n=0,w=a.getWidth(),h=a.getHeight();
        int[] x=new int[w*h],y=new int[w*h];
        a.getPixels(x,0,w,0,0,w,h);b.getPixels(y,0,w,0,0,w,h);
        for(int i=0;i<x.length;i++)if(x[i]!=y[i])n++;
        return n;
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test public void editTryAndPlayShowTheSamePictureAndControls() throws Exception {
        Object[][] cases={{"unfolded",2184,1968,true,Insets.of(0,0,95,0)},{"folded",1080,2520,true,Insets.of(0,95,0,0)},
                {"narrow",720,1280,true,Insets.NONE},{"classic",2184,1968,false,Insets.NONE}};
        for(Object[] c:cases){
            String name=(String)c[0];int w=(int)c[1],h=(int)c[2];boolean split=(boolean)c[3];Insets camera=(Insets)c[4];
            handheld(split);
            ArrowProfiles p=new ArrowProfiles(activity);
            p.front(p.active(),split).edit().clear().commit();
            ArrowPlayLayout.Screen s=screen(w,h,split,camera,null);
            ArrowLayoutEditor e=editor(s,w,h);
            click(e,"Picture");settle(e,w,h);
            pull(e,1,1,-w*.12f,-w*.12f*9/16);
            pull(e,.5f,.5f,split?w*.05f:w*.2f,split?h*.24f:-h*.1f);
            settle(e,w,h);
            write(draw(content(e)),"a3-edit-"+name);
            click(e,"Try");settle(e,w,h);
            View world=e.trying.getChildAt(0);
            assertEquals(w,world.getWidth());assertEquals(h,world.getHeight());
            Bitmap tried=draw(world);
            write(draw(content(e)),"a3-try-"+name);
            click(e,"Done");
            Rect drafted=px(e.board);
            click(e,"Save");assertTrue(e.committed());
            Play play=new Play(camera);play.show(w,h,split);
            assertEquals(name,drafted,play.picture());
            assertEquals(new Rect(play.layout.controls().getLeft(),play.layout.controls().getTop(),play.layout.controls().getRight(),
                    play.layout.controls().getBottom()),s.panel);
            for(int n=0;n<play.layout.controls().getChildCount();n++){
                View v=play.layout.controls().getChildAt(n);
                if("Edit gamepad".contentEquals(String.valueOf(v.getContentDescription())))v.setVisibility(View.INVISIBLE);
            }
            play.stream.setBackgroundColor(0xff30303a);
            Bitmap live=draw(play.root);
            write(live,"a3-play-"+name);
            assertEquals(name+" differs from play",0,differs(tried,live));
            play.layout.close();
        }
    }
}
