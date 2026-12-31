package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;
import com.limelight.ui.ArrowCoverLayout.Mode;
import com.limelight.ui.ArrowCoverLayout.Pad;
import java.io.FileOutputStream;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

/** Colors, opacity, copies and whole-profile looks: what changes, what must not, and what play shows. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w1092dp-h984dp-land-xhdpi",
        shadows=com.limelight.shadows.ShadowMoonBridge.class)
public class ArrowStyleTest {
    private Activity a;
    private ArrowProfiles profiles;
    private ArrowToolbarSettings settings;

    @Before public void open(){
        a=Robolectric.buildActivity(Activity.class).setup().visible().get();
        com.limelight.preferences.PreferenceConfiguration.readPreferences(a);
        profiles=new ArrowProfiles(a);
        settings=new ArrowToolbarSettings(a);
    }
    @After public void close(){a.finish();idle();}
    private static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    private Map<String,Object> disk(){
        Map<String,Object> all=new TreeMap<>();
        all.put("index",new TreeMap<>(a.getSharedPreferences("arrow_profiles_v1",0).getAll()));
        all.put("shared",new TreeMap<>(a.getSharedPreferences("arrow_quick_controls",0).getAll()));
        for(String id:profiles.ids()){
            all.put(id,new TreeMap<>(profiles.controls(id).getAll()));
            for(boolean x:new boolean[]{false,true})all.put(id+x,new TreeMap<>(profiles.front(id,x).getAll()));
        }
        return all;
    }
    private SharedPreferences front(boolean xbox){return profiles.front(profiles.active(),xbox);}
    private ArrowBoard board(int w,int h){return new ArrowBoard(a,false,w,h,2);}
    private ArrowBoard cover(){return new ArrowBoard(a,true,720,1360,2);}
    private static void pick(ArrowBoard b,int... items){b.select(-1);for(int n:items)b.selection.add(n);}
    private static void slide(ArrowBoard b,int... steps){b.beginOpacity();for(int s:steps)b.dragOpacity(s);b.end(false);}
    private static int add(ArrowBoard b,String chord,Mode mode){
        ArrowBoard.Item i=b.newButton();
        i.behavior=mode;
        if(chord!=null)i.shortcut=new ArrowShortcut(chord,chord);
        b.applyButton(b.count(),i);
        return b.count()-1;
    }

    // Model

    @Test public void mixedValuesStayMixedUntilThatPropertyChanges(){
        ArrowBoard b=board(2184,984);
        pick(b,0);b.setColor(ArrowTint.ROSE);
        pick(b,1);slide(b,70);
        pick(b,0,1,2);
        assertNull(b.color());assertEquals(-1,b.opacity());
        int edits=b.undo.size();
        b.setColor(ArrowTint.TEAL);
        assertEquals(ArrowTint.TEAL,b.color());
        assertEquals("opacity is still mixed",-1,b.opacity());
        assertEquals(70,b.item(1).opacity);assertEquals(100,b.item(0).opacity);
        // A long drag is one step, and it leaves the color alone.
        slide(b,90,60,20,45);
        assertEquals(45,b.opacity());assertEquals(ArrowTint.TEAL,b.color());
        assertEquals(edits+2,b.undo.size());
        b.undo();assertEquals(-1,b.opacity());assertEquals(70,b.item(1).opacity);
        b.undo();assertNull(b.color());assertEquals(ArrowTint.ROSE,b.item(0).color);
        b.redo();b.redo();assertEquals(45,b.opacity());
        assertEquals("only the selection changes",ArrowTint.ORIGINAL,b.item(3).color);assertEquals(100,b.item(3).opacity);
        // A cancelled drag, one that returns, and the color it already has are no edits.
        edits=b.undo.size();
        b.beginOpacity();b.dragOpacity(10);b.end(true);assertEquals(45,b.opacity());
        slide(b,10,45);b.setColor(ArrowTint.TEAL);
        assertEquals(edits,b.undo.size());
        b.originalStyle();
        assertEquals(ArrowTint.ORIGINAL,b.color());assertEquals(100,b.opacity());
        assertEquals(edits+1,b.undo.size());
    }

    @Test public void undoDuringASliderDragDropsOnlyThatDrag(){
        ArrowBoard b=board(2184,984);
        pick(b,0);b.setColor(ArrowTint.BLUE);
        b.beginOpacity();b.dragOpacity(30);
        b.undo();
        assertEquals(ArrowTint.ORIGINAL,b.item(0).color);assertEquals(100,b.item(0).opacity);
        b.dragOpacity(20);b.end(false);
        assertEquals("the rest of the drag does nothing",100,b.item(0).opacity);
        assertFalse(b.dirty());
    }

    @Test public void aLookAloneNeverGivesAControlAPlace(){
        for(boolean xbox:new boolean[]{true,false}){
            settings.setXboxPreset(xbox);
            int open=xbox?984:1968,closed=xbox?1260:2520;
            ArrowBoard.State folded=board(1080,closed).state;
            ArrowBoard b=board(2184,open);
            pick(b,3,4);b.setColor(ArrowTint.AMBER);slide(b,60);
            int one=b.item(3).id,two=b.item(4).id;
            assertNull(b.save());
            assertEquals("[styles]",front(xbox).getAll().keySet().toString());
            // Defaults still follow the other screen, with the look.
            ArrowBoard other=board(1080,closed);
            for(int n=0;n<other.count();n++){
                assertTrue(folded.items.get(n).sameBox(other.item(n)));
                assertEquals(n==3||n==4?ArrowTint.AMBER:ArrowTint.ORIGINAL,other.item(n).color);
                assertEquals(n==3||n==4?60:100,other.item(n).opacity);
            }
            // Moving one of them saves its place and keeps the look. The other one is still only a look.
            b=board(2184,open);
            pick(b,3);b.begin(3);b.drag(-30,12);b.end(false);
            assertNull(b.save());
            assertEquals(new java.util.TreeSet<>(java.util.Arrays.asList(""+one,"styles")),new java.util.TreeSet<>(front(xbox).getAll().keySet()));
            ArrowStyles saved=ArrowStyles.load(front(xbox));
            assertEquals(ArrowTint.AMBER,saved.color(one));assertEquals("its entry has the opacity now",100,saved.opacity(one));
            assertEquals(60,saved.opacity(two));
            ArrowBoard again=board(2184,open);
            assertEquals(60,again.item(3).opacity);assertEquals(ArrowTint.AMBER,again.item(3).color);
            assertEquals(b.item(3).box.left,again.item(3).box.left,.51f);assertEquals(b.item(3).box.top,again.item(3).box.top,.51f);
            // Default style takes the entry away again.
            pick(again,3,4);again.originalStyle();assertNull(again.save());
            assertFalse(front(xbox).contains("styles"));
        }
    }

    @Test public void openingAndExportingAnOldProfileAddsNothing() throws Exception {
        ArrowBoard b=board(2184,984);
        add(b,"Shift",Mode.HOLD);b.begin(2);b.drag(9,9);b.end(false);assertNull(b.save());
        String file=profiles.export(profiles.active()).toString();
        assertFalse(file.contains("color")||file.contains("styles"));
        Map<String,Object> disk=disk();
        for(boolean xbox:new boolean[]{false,true}){
            assertFalse(board(2184,984).dirty());assertFalse(cover().dirty());
            FrameLayout panel=new FrameLayout(a);panel.layout(0,0,2184,984);
            new VirtualController(null,panel,a).refreshLayout();
        }
        assertEquals(disk,disk());
    }

    @Test public void looksSurviveCopiesAndNonsenseIsHarmless() throws Exception {
        ArrowBoard b=board(2184,984);
        int extra=add(b,null,Mode.TOGGLE);
        pick(b,0,extra);b.setColor(ArrowTint.PLUM);slide(b,35);assertNull(b.save());
        ArrowBoard c=cover();pick(c,2);c.setColor(ArrowTint.BLUE);assertNull(c.save());
        JSONObject file=new JSONObject(profiles.export(profiles.active()).toString(2));
        profiles.activate(profiles.copyIn(file,"Copy"));
        ArrowBoard copy=board(2184,984);
        for(int n:new int[]{0,extra}){assertEquals(ArrowTint.PLUM,copy.item(n).color);assertEquals(35,copy.item(n).opacity);}
        assertEquals(ArrowTint.BLUE,cover().item(2).color);
        // A color from a later version costs the color, not the button.
        JSONObject later=new JSONObject(file.toString());
        later.getJSONObject("classic").getJSONArray("custom_buttons").getJSONObject(0).put("color","neon");
        later.getJSONObject("classic").getJSONObject("styles").put("1",new JSONObject().put("color","neon")).put("99",new JSONObject().put("color","rose"));
        profiles.activate(profiles.copyIn(later,"Later"));
        copy=board(2184,984);
        assertEquals(extra+1,copy.count());assertEquals(ArrowTint.ORIGINAL,copy.item(extra).color);assertEquals(35,copy.item(extra).opacity);
        int count=profiles.ids().size();
        later.getJSONObject("classic").getJSONObject("styles").put("2",new JSONObject().put("opacity",400));
        try {profiles.copyIn(later,"Bad");fail();} catch(JSONException expected) {}
        assertEquals(count,profiles.ids().size());
        for(String bad:new String[]{"","[]","{\"1\":7}","{\"1\":{\"opacity\":-4}}","{\"1\":{\"color\":3}}"}){
            front(false).edit().putString("styles",bad).commit();
            Map<String,Object> disk=disk();
            ArrowBoard odd=board(2184,984);
            assertEquals(ArrowTint.ORIGINAL,odd.item(0).color);assertFalse(odd.dirty());
            assertEquals(disk,disk());
        }
        front(false).edit().putInt("styles",4).commit();
        assertFalse(board(2184,984).dirty());
    }

    // Copies

    @Test public void aCopyKeepsEverythingAndIsIndependent(){
        for(boolean xbox:new boolean[]{true,false}){
            settings.setXboxPreset(xbox);
            ArrowBoard b=board(2184,984);
            int n=add(b,"Ctrl+M",Mode.TOGGLE);
            ArrowBoard.Item from=b.item(n);
            b.edit(()->{b.item(n).caption="Map";b.item(n).symbol=7;b.item(n).round=false;b.item(n).square=true;b.item(n).opacity=45;
                b.item(n).color=ArrowTint.TEAL;b.item(n).box=ArrowSnap.fit(300,200,80,80,b.w,b.h);b.item(n).visible=false;});
            from=b.item(n).copy();
            int edits=b.undo.size();
            assertTrue(b.canDuplicate());assertTrue(b.duplicate());
            assertEquals(edits+1,b.undo.size());
            assertEquals("the copy is selected",n+1,b.first());assertEquals(1,b.selection.size());assertEquals(ArrowBoard.Mode.MOVE,b.mode);
            ArrowBoard.Item to=b.item(n+1);
            assertEquals(from.label(),to.label());assertEquals(from.symbol,to.symbol);assertEquals("Ctrl+M",to.shortcut.chord);
            assertEquals(Mode.TOGGLE,to.behavior);assertTrue(to.square);assertEquals(45,to.opacity);assertEquals(ArrowTint.TEAL,to.color);
            assertEquals(from.box.width(),to.box.width(),.01f);assertEquals(from.box.height(),to.box.height(),.01f);
            assertTrue("a copy of a hidden button can be seen",to.visible);
            for(int i=0;i<=n;i++)if(b.item(i).visible)assertFalse(b.item(i).label(),RectF.intersects(b.item(i).box,to.box));
            // Changing either one leaves the other alone.
            b.setColor(ArrowTint.ROSE);slide(b,90);b.begin(n+1);b.drag(24,0);b.end(false);
            b.edit(()->{to(b).caption="Two";to(b).key=Key.B;to(b).shortcut=null;to(b).behavior=Mode.HOLD;});
            assertTrue(from.same(b.item(n)));
            b.removeButton(n);
            assertEquals("Two",b.item(n).label());
            b.undo();
            assertNull(b.save());
            Pad[] saved=ArrowCoverLayout.loadExtras(a,xbox);
            assertEquals(2,saved.length);
            assertEquals("Ctrl+M",saved[0].shortcut.chord);assertNull(saved[1].shortcut);assertEquals(Key.B,saved[1].key);
            assertEquals(ArrowTint.TEAL,saved[0].color);assertEquals(ArrowTint.ROSE,saved[1].color);
        }
    }
    private static ArrowBoard.Item to(ArrowBoard b){return b.item(b.count()-1);}

    @Test public void duplicateFindsAnOffGridGapInACrowdedLayout(){
        ArrowBoard b=board(720,640);
        int n=add(b,null,Mode.HOLD);
        for(int i=2;i<n;i++)b.item(i).visible=false;
        // A 52 dp button fits at x=151..153, between the old 12 dp search steps.
        b.item(0).box=new RectF(0,0,151,b.h);
        b.item(1).box=new RectF(205,0,b.w,b.h);
        b.item(0).visible=b.item(1).visible=true;
        b.item(n).box=new RectF(151,80,203,132);
        pick(b,n);
        assertTrue(b.duplicate());
        RectF copy=to(b).box;
        assertEquals(52,copy.width(),.01f);
        assertTrue(copy.toString(),copy.left>=151 && copy.right<=205);
        assertFalse(RectF.intersects(copy,b.item(n).box));
    }

    @Test public void aFullLayoutSaysSoAndOnlyCustomFrontButtonsCopy(){
        ArrowBoard b=board(2184,984);
        pick(b,0);assertFalse(b.canDuplicate());assertFalse(b.duplicate());
        ArrowBoard c=cover();pick(c,0);assertFalse(c.canDuplicate());assertFalse(c.duplicate());assertEquals(8,c.count());
        int n=add(b,null,Mode.TAP);
        for(int i=1;i<ArrowCoverLayout.MAX_FRONT;i++){pick(b,n);assertTrue(b.duplicate());}
        assertEquals(n+ArrowCoverLayout.MAX_FRONT,b.count());
        ArrowBoard.State full=b.state.copy();
        pick(b,n);assertFalse(b.duplicate());assertTrue(full.same(b.state));
        b.removeButton(n+3);pick(b,n);assertTrue(b.duplicate());
        assertNull(b.save());

        ArrowLayoutEditor e=editor(false,2184,1968);
        e.board.select(n);click(e,"Move");e.board.select(n);
        tag(e,"duplicate").performClick();idle();
        assertEquals(full.items.size(),e.board.count());
        AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(d.isShowing());
        String help=((TextView)d.findViewById(android.R.id.message)).getText().toString();
        assertTrue(help,help.contains("Classic")&&help.contains("16")&&help.contains("Remove"));
        d.dismiss();e.dismiss();
    }

    // Whole profile

    /** Both fronts with moved, hidden, faded and custom controls, a cover, and a second profile. */
    private void furnish() throws Exception {
        for(boolean xbox:new boolean[]{true,false}){
            settings.setXboxPreset(xbox);
            ArrowBoard b=board(2184,984);
            b.begin(2);b.drag(-20,14);b.end(false);
            b.edit(()->{b.item(4).visible=false;b.item(5).opacity=30;});
            pick(b,6);b.setColor(ArrowTint.BLUE);
            add(b,"Shift",Mode.HOLD);slide(b,50);add(b,null,Mode.TOGGLE);
            assertNull(b.save());
            front(xbox).edit().putString("picture_open_land",new ArrowPicture(.2,.3,.6,1).text()).commit();
        }
        ArrowBoard c=cover();c.begin(1);c.drag(5,-9);c.end(false);assertNull(c.save());
        profiles.copyIn(profiles.export(profiles.active()),"Second");
    }
    /** Everything on disk with only the looks taken out. */
    private Object bare(String key,Object value) throws Exception {
        if(!(value instanceof String) || !((String)value).startsWith("{") && !key.equals("custom_buttons"))return value;
        String s=(String)value;
        if(key.equals("custom_buttons")){
            JSONArray all=new JSONArray(s);
            for(int i=0;i<all.length();i++)strip(all.getJSONObject(i));
            return all.toString();
        }
        JSONObject o=new JSONObject(s);
        if(o.has("pads"))for(int i=0;i<8;i++)strip(o.getJSONArray("pads").getJSONObject(i));
        strip(o);
        return new TreeMap<>(names(o)).toString();
    }
    private static Map<String,String> names(JSONObject o) throws Exception {
        Map<String,String> out=new TreeMap<>();
        for(java.util.Iterator<String> k=o.keys();k.hasNext();){String n=k.next();out.put(n,o.get(n).toString());}
        return out;
    }
    private static void strip(JSONObject o){o.remove("color");o.remove("opacity");o.remove("OPACITY");}
    @SuppressWarnings("unchecked")
    private Map<String,Object> places(Map<String,Object> disk) throws Exception {
        Map<String,Object> out=new TreeMap<>();
        for(Map.Entry<String,Object> file:disk.entrySet()){
            Map<String,Object> clean=new TreeMap<>();
            for(Map.Entry<String,Object> e:((Map<String,Object>)file.getValue()).entrySet())
                if(!e.getKey().equals("styles"))clean.put(e.getKey(),bare(e.getKey(),e.getValue()));
            out.put(file.getKey(),clean);
        }
        return out;
    }

    @Test public void aWholeProfileLookChangesLooksAndNothingElse() throws Exception {
        furnish();
        String id=profiles.active(),second=profiles.ids().get(1);
        for(boolean fromCover:new boolean[]{false,true}){
            Map<String,Object> disk=disk();
            ArrowBoard b=fromCover?cover():board(2184,984);
            pick(b,0);b.setColor(fromCover?ArrowTint.TEAL:ArrowTint.ROSE);slide(b,fromCover?55:80);
            ArrowBoard.State before=b.state.copy();
            int edits=b.undo.size();
            b.restyle(b.everywhere());
            assertEquals("one step",edits+1,b.undo.size());
            assertEquals("still a draft",disk,disk());
            for(int n=0;n<b.count();n++)assertTrue("only the look of "+n,before.items.get(n).sameUse(b.item(n)));
            b.undo();assertTrue(before.same(b.state));assertNull(b.state.others);
            b.redo();
            assertNull(b.save());assertTrue(b.restyled);
            assertEquals(places(disk).toString(),places(disk()).toString());
            assertEquals(disk.get(second),disk().get(second));assertEquals(disk.get(second+true),disk().get(second+true));
            assertEquals(id,profiles.startup());
            for(boolean xbox:new boolean[]{true,false}){
                settings.setXboxPreset(xbox);
                for(ArrowBoard.Item i:board(1080,1260).state.items){
                    assertEquals(i.label(),fromCover?ArrowTint.TEAL:ArrowTint.ROSE,i.color);
                    assertEquals(i.label(),fromCover?55:80,i.opacity);
                }
            }
            for(ArrowBoard.Item i:cover().state.items){
                assertEquals(fromCover?ArrowTint.TEAL:ArrowTint.ROSE,i.color);assertEquals(fromCover?55:80,i.opacity);
            }
        }
    }

    @Test public void aMixedPropertyStaysAsItIsInEveryLayout() throws Exception {
        furnish();
        ArrowBoard b=board(2184,984);
        pick(b,5,6); // 30% gray and 100% blue
        assertTrue(b.everywhere().empty());
        b.setColor(ArrowTint.AMBER);
        ArrowRestyle look=b.everywhere();
        assertEquals(ArrowTint.AMBER,look.color);assertEquals(-1,look.opacity);
        b.restyle(look);
        // A second whole-profile look adds to the first one.
        pick(b,0);slide(b,65);
        b.restyle(new ArrowRestyle(null,b.opacity()));
        assertEquals(ArrowTint.AMBER,b.state.others.color);assertEquals(65,b.state.others.opacity);
        b.undo();
        assertEquals(-1,b.state.others.opacity);
        // Resetting this layout keeps what waits for the others.
        b.reset();assertEquals(ArrowTint.AMBER,b.state.others.color);b.undo();
        assertNull(b.save());
        settings.setXboxPreset(true);
        ArrowBoard other=board(2184,984);
        assertEquals(30,other.item(5).opacity);assertEquals(100,other.item(6).opacity);assertEquals(ArrowTint.AMBER,other.item(6).color);
        Pad[] extras=ArrowCoverLayout.loadExtras(a,true);
        assertEquals("a faded custom button keeps its opacity",50,extras[0].opacity);assertEquals(ArrowTint.AMBER,extras[0].color);
    }

    @Test public void damagedLayoutsAreLeftForTheirOwner() throws Exception {
        front(true).edit().putString("6","{broken").putString("custom_buttons","[{\"key\":\"A\"}]").commit();
        profiles.current().edit().putString("cover_layout_v1","{\"pads\":4}").commit();
        ArrowBoard b=board(2184,984);
        pick(b,0);b.setColor(ArrowTint.ROSE);b.restyle(b.everywhere());assertNull(b.save());
        assertEquals("{broken",front(true).getString("6",""));
        assertEquals("[{\"key\":\"A\"}]",front(true).getString("custom_buttons",""));
        assertEquals("{\"pads\":4}",profiles.current().getString("cover_layout_v1",""));
        assertEquals(ArrowTint.ROSE,ArrowStyles.load(front(true)).color(6));
    }

    @Test public void looksAndHistoryFollowAFold() throws Exception {
        furnish();settings.setXboxPreset(true);
        ArrowBoard b=board(2184,984);
        pick(b,3);b.setColor(ArrowTint.LAVENDER);b.restyle(b.everywhere());
        slide(b,40);
        ArrowBoard.State open=b.state.copy();
        assertTrue(b.retarget(1080,1260,2));
        assertEquals(ArrowTint.LAVENDER,b.item(0).color);assertEquals(40,b.item(3).opacity);
        assertEquals(ArrowTint.LAVENDER,b.state.others.color);
        b.undo();assertEquals(100,b.item(3).opacity);
        b.undo();assertNull(b.state.others);assertEquals(ArrowTint.BLUE,b.item(6).color);
        b.redo();b.redo();
        assertTrue(b.retarget(2184,984,2));
        assertTrue(open.same(b.state));
    }

    // Editor

    private ArrowPlayLayout.Screen screen(int w,int h,boolean split){
        FrameLayout root=new FrameLayout(a);size(root,w,h);
        return ArrowPlayLayout.screen(root,split,50,16/9.,16/9.,false,false);
    }
    private ArrowLayoutEditor editor(boolean rear,int w,int h){
        ArrowLayoutEditor e=rear?new ArrowLayoutEditor(a,true,720,1360,2,()->{}):
                new ArrowLayoutEditor(a,screen(w,h,settings.xboxPreset()),2,()->{});
        e.show(()->{});idle();settle(e,w,h);
        return e;
    }
    private static View content(ArrowLayoutEditor e){return e.dialog.findViewById(android.R.id.content);}
    private static void refresh(View v){
        v.forceLayout();
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)refresh(((ViewGroup)v).getChildAt(i));
    }
    private static void size(View v,int w,int h){
        refresh(v);
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    private static void settle(ArrowLayoutEditor e,int w,int h){size(content(e),w,h);idle();size(content(e),w,h);}
    private static View tag(ArrowLayoutEditor e,String tag){View v=content(e).findViewWithTag(tag);assertNotNull(tag,v);return v;}
    private static void click(ArrowLayoutEditor e,String text){View v=ArrowEditingTest.find(content(e),text);assertNotNull(text,v);v.performClick();idle();}
    private static String text(ArrowLayoutEditor e,String tag){return ((TextView)tag(e,tag)).getText().toString();}
    private static void touch(View v,int action,float x,float y){
        MotionEvent e=MotionEvent.obtain(1,10,action,x,y,0);
        try {v.dispatchTouchEvent(e);} finally {e.recycle();}
    }

    @Test public void theStylePanelPreviewsLiveAndUndoesOneGesture(){
        settings.setXboxPreset(true);
        Map<String,Object> disk=disk();
        ArrowLayoutEditor e=editor(false,2184,1968);
        e.board.select(3);tag(e,"style").performClick();idle();settle(e,2184,1968);
        assertTrue(tag(e,"style.panel").isShown());assertFalse(tag(e,"style").isShown());
        assertTrue(text(e,"style.value").contains("100%"));
        assertFalse("nothing to restore yet",tag(e,"style.default").isEnabled());
        tag(e,"tint.TEAL").performClick();idle();
        assertEquals(ArrowTint.TEAL,e.board.item(3).color);assertTrue(tag(e,"tint.TEAL").isSelected());
        assertTrue(text(e,"style.value").contains("Teal"));
        android.widget.SeekBar s=(android.widget.SeekBar)tag(e,"style.opacity");
        int edits=e.board.undo.size();
        float y=s.getHeight()/2f,last=100;
        touch(s,MotionEvent.ACTION_DOWN,s.getWidth()*.9f,y);
        for(int i=8;i>=2;i--){
            touch(s,MotionEvent.ACTION_MOVE,s.getWidth()*i/10f,y);
            assertTrue("live",e.board.item(3).opacity<last);last=e.board.item(3).opacity;
            assertTrue(text(e,"style.value").contains((int)last+"%"));
        }
        // Another finger on the preview can't start a second edit now.
        touch(e.canvas,MotionEvent.ACTION_DOWN,e.canvas.getWidth()/2f,e.canvas.getHeight()/2f);
        touch(e.canvas,MotionEvent.ACTION_MOVE,20,20);touch(e.canvas,MotionEvent.ACTION_UP,20,20);
        touch(s,MotionEvent.ACTION_UP,s.getWidth()*.2f,y);idle();
        assertEquals(edits+1,e.board.undo.size());
        assertTrue(last<40 && last>=ArrowStylePanel.FAINTEST);
        assertEquals((int)last,e.board.item(3).opacity);
        click(e,"Undo");assertEquals(100,e.board.item(3).opacity);
        // Android can take the gesture away.
        touch(s,MotionEvent.ACTION_DOWN,s.getWidth()*.9f,y);touch(s,MotionEvent.ACTION_MOVE,s.getWidth()*.4f,y);
        touch(s,MotionEvent.ACTION_CANCEL,s.getWidth()*.4f,y);idle();
        assertEquals(100,e.board.item(3).opacity);assertEquals(edits,e.board.undo.size());
        // A fold in the middle of a drag drops that drag only.
        touch(s,MotionEvent.ACTION_DOWN,s.getWidth()*.9f,y);touch(s,MotionEvent.ACTION_MOVE,s.getWidth()*.4f,y);
        e.retarget(screen(1080,2520,true),2);
        touch(s,MotionEvent.ACTION_UP,s.getWidth()*.4f,y);idle();
        assertEquals(100,e.board.item(3).opacity);assertEquals(ArrowTint.TEAL,e.board.item(3).color);
        e.retarget(screen(2184,1968,true),2);
        // Keys and accessibility move it in steps.
        s.onKeyDown(KeyEvent.KEYCODE_DPAD_LEFT,new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_LEFT));idle();
        assertTrue(e.board.item(3).opacity<100);
        click(e,"Undo");assertEquals(100,e.board.item(3).opacity);
        int before=e.board.undo.size();
        assertTrue(s.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,null));idle();
        float stepped=e.board.item(3).opacity;
        assertTrue(stepped<100);assertEquals("one step, one undo",before+1,e.board.undo.size());
        assertTrue("the new value is spoken",s.getContentDescription().toString().contains((int)stepped+"%"));
        android.os.Bundle exact=new android.os.Bundle();
        exact.putFloat(android.view.accessibility.AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,40);
        assertTrue(s.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),exact));idle();
        assertEquals(40+ArrowStylePanel.FAINTEST,e.board.item(3).opacity);
        click(e,"Undo");click(e,"Undo");assertEquals(100,e.board.item(3).opacity);
        // Try shows the draft, sends nothing and returns to the panel.
        click(e,"Try");settle(e,2184,1968);
        assertFalse(tag(e,"style.panel").isShown());
        for(VirtualControllerElement v:e.trying.pad.getElements())
            if(v.controlId()==e.board.item(3).id)assertEquals(ArrowTint.TEAL,ArrowTint.from(e.board.item(3).color.wire));
        click(e,"Done");settle(e,2184,1968);
        assertTrue(tag(e,"style.panel").isShown());
        tag(e,"style.done").performClick();idle();
        assertTrue(tag(e,"style").isShown());
        // The picture tool has its own row.
        tag(e,"style").performClick();click(e,"Picture");
        assertFalse(tag(e,"style.panel").isShown());assertTrue(tag(e,"picture.auto").isShown());
        assertEquals(disk,disk());
        e.dismiss();
    }

    @Test public void hiddenAndOverlappedControlsCanBeStyledFromTheList(){
        ArrowBoard b=board(2184,1968);
        b.edit(()->{b.item(3).visible=false;b.item(4).box=new RectF(b.item(5).box);});
        assertNull(b.save());
        ArrowLayoutEditor e=editor(false,2184,1968);
        String hidden="× "+e.board.item(3).label();
        click(e,hidden);assertEquals(3,e.board.first());
        tag(e,"style").performClick();tag(e,"tint.ROSE").performClick();idle();
        assertEquals(ArrowTint.ROSE,e.board.item(3).color);assertFalse(e.board.item(3).visible);
        click(e,e.board.item(4).label());
        tag(e,"tint.BLUE").performClick();idle();
        assertEquals(ArrowTint.BLUE,e.board.item(4).color);assertEquals(ArrowTint.ORIGINAL,e.board.item(5).color);
        // A group from the list.
        click(e,"Select");assertFalse("pick something first",tag(e,"tint.TEAL").isEnabled());
        click(e,e.board.item(4).label());click(e,e.board.item(5).label());
        assertTrue(text(e,"style.value").startsWith("Mixed"));
        tag(e,"tint.TEAL").performClick();idle();
        assertEquals(ArrowTint.TEAL,e.board.item(4).color);assertEquals(ArrowTint.TEAL,e.board.item(5).color);
        assertEquals(ArrowTint.ROSE,e.board.item(3).color);
        e.dismiss();
    }

    @Test public void wholeProfileNamesEveryLayoutAndCanBeCancelled() throws Exception {
        furnish();settings.setXboxPreset(true);
        ArrowLayoutEditor e=editor(false,2184,1968);
        e.board.select(0);tag(e,"style").performClick();tag(e,"tint.PLUM").performClick();idle();
        ArrowBoard.State before=e.board.state.copy();
        tag(e,"style.all").performClick();idle();
        AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
        String help=((TextView)d.findViewById(android.R.id.message)).getText().toString();
        for(String s:new String[]{"Plum","100%","Classic, with 2 custom buttons","Xbox handheld, with 2 custom buttons  ·  open now","Cover","Positions","startup"})
            assertTrue(s+" in "+help,help.contains(s));
        d.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();idle();
        assertTrue(before.same(e.board.state));
        tag(e,"style.all").performClick();idle();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();idle();
        for(ArrowBoard.Item i:e.board.state.items)assertEquals(ArrowTint.PLUM,i.color);
        click(e,"Undo");assertTrue(before.same(e.board.state));
        e.dismiss();
    }

    @Test public void theEditorNamesItsProfileLayoutAndTheStartupProfile() throws Exception {
        settings.setXboxPreset(true);
        ArrowLayoutEditor e=editor(false,2184,1968);
        assertEquals("My controls  ·  Xbox handheld",text(e,"title"));
        assertEquals("My controls  ·  Xbox handheld, startup profile",tag(e,"title").getContentDescription());
        assertNull(ArrowEditingTest.find(content(e),"Streams start with My controls"));
        e.dismiss();
        profiles.activate(profiles.copyIn(profiles.export(profiles.active()),"Desk"));
        settings.setXboxPreset(false);
        e=editor(false,2184,1968);
        assertEquals("Desk  ·  Classic",text(e,"title"));assertNull(tag(e,"title").getContentDescription());
        assertTrue(hint(content(e)).contains("Streams start with My controls"));
        // A short window has no title, so the first label says it.
        settle(e,1280,640);
        assertFalse(tag(e,"title").isShown());assertTrue(tag(e,"scope").isShown());
        assertEquals("Desk  ·  Classic",text(e,"scope"));
        settle(e,2184,1968);assertFalse(tag(e,"scope").isShown());
        e.dismiss();
        e=editor(true,2184,1968);
        assertEquals("Desk  ·  Cover",text(e,"title"));
        e.dismiss();
        assertEquals("My controls",profiles.name(profiles.startup()));
    }
    private static String hint(View v){
        if(v instanceof TextView && ((TextView)v).getText().toString().contains("Streams start"))return ((TextView)v).getText().toString();
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){String s=hint(((ViewGroup)v).getChildAt(i));if(!s.isEmpty())return s;}
        return "";
    }

    // Drawing

    private static double light(int rgb){
        double[] c={(rgb>>16&255)/255.,(rgb>>8&255)/255.,(rgb&255)/255.};
        for(int i=0;i<3;i++)c[i]=c[i]<=.03928?c[i]/12.92:Math.pow((c[i]+.055)/1.055,2.4);
        return .2126*c[0]+.7152*c[1]+.0722*c[2];
    }
    private static double contrast(int x,int y){
        double p=light(x),q=light(y);
        return (Math.max(p,q)+.05)/(Math.min(p,q)+.05);
    }
    @Test public void everyColorIsReadableAtRestAndHeld(){
        for(ArrowTint t:ArrowTint.values()){
            if(t==ArrowTint.ORIGINAL)continue;
            assertTrue(t+" text "+contrast(0xeeeeee,t.rest),contrast(0xeeeeee,t.rest)>=4.5);
            assertTrue(t+" held text",contrast(ArrowStyle.SURFACE,t.pressed)>=7);
            assertTrue(t+" outline on black",contrast(t.line,0)>=4.5);assertTrue(t+" dark letters",contrast(t.line,0x202020)>=3);
            assertTrue(t+" held against rest",contrast(t.pressed,t.rest)>=3);
        }
    }
    private static Bitmap draw(View v){
        Bitmap b=Bitmap.createBitmap(Math.max(1,v.getWidth()),Math.max(1,v.getHeight()),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(0xff000000);
        c.saveLayerAlpha(0,0,v.getWidth(),v.getHeight(),Math.round(v.getAlpha()*255));
        v.draw(c);c.restore();
        return b;
    }
    private static void write(Bitmap b,String name) throws Exception {
        try(FileOutputStream f=new FileOutputStream("build/"+name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,f);}
    }
    /** Mean difference of the pixels that differ at all, over the whole area. */
    private static double apart(Bitmap a,Bitmap b){
        long sum=0;int w=a.getWidth(),h=a.getHeight();
        for(int y=0;y<h;y+=2)for(int x=0;x<w;x+=2){
            int p=a.getPixel(x,y),q=b.getPixel(x,y);
            sum+=Math.abs((p>>16&255)-(q>>16&255))+Math.abs((p>>8&255)-(q>>8&255))+Math.abs((p&255)-(q&255));
        }
        return sum/(w*h/4.);
    }
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void restHeldAndLatchedLookDifferentEvenWhenFaint(){
        ArrowButtonFace face=new ArrowButtonFace(a);
        for(ArrowTint t:ArrowTint.values())for(int opacity:new int[]{0,10,40,100}){
            Bitmap[] states=new Bitmap[4];
            for(int n=0;n<4;n++){
                Pad p=new Pad(Key.A,.5f,.5f,1,1);p.round=true;p.color=t;p.opacity=opacity;p.behavior=n<2?Mode.HOLD:Mode.TOGGLE;
                states[n]=Bitmap.createBitmap(160,160,Bitmap.Config.ARGB_8888);
                Canvas c=new Canvas(states[n]);c.drawColor(0xff000000);
                face.draw(c,p,new RectF(0,0,160,160),n%2==1,false);
            }
            assertTrue(t+" "+opacity+" held "+apart(states[0],states[1]),apart(states[0],states[1])>20);
            assertTrue(t+" "+opacity+" latched",apart(states[2],states[3])>20);
            assertTrue(t+" "+opacity+" held and latched",apart(states[1],states[3])>8);
        }
        for(boolean xbox:new boolean[]{true,false}){
            settings.setXboxPreset(xbox);
            FrameLayout panel=new FrameLayout(a);panel.layout(0,0,2184,984);
            VirtualController pad=new VirtualController(null,panel,a);pad.refreshLayout();size(panel,2184,984);
            for(VirtualControllerElement e:pad.getElements())for(ArrowTint t:ArrowTint.values())for(int opacity:new int[]{0,10,100}){
                e.setTint(t);e.setRestOpacity(opacity);
                Bitmap rest=draw(e);e.pose(true);Bitmap held=draw(e);e.pose(false);
                assertEquals(opacity,e.opacity());assertEquals(opacity/100f,e.getAlpha(),.001f);
                assertTrue(xbox+" "+e.controlId()+" "+t+" "+opacity+" "+apart(rest,held),apart(rest,held)>.5);
            }
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void tryAndPlayDrawTheSameLooks() throws Exception {
        ArrowTint[] all=ArrowTint.values();
        for(boolean xbox:new boolean[]{true,false}){
            settings.setXboxPreset(xbox);
            front(xbox).edit().clear().commit();
            int h=xbox?984:1968;
            ArrowBoard b=board(2184,h);
            add(b,"Shift",Mode.HOLD);b.duplicate();add(b,null,Mode.TOGGLE);
            b.edit(()->{for(int n=0;n<b.count();n++){b.item(n).color=all[n%all.length];b.item(n).opacity=n%3==0?100:n%3==1?60:25;}});
            ArrowTryPanel tried=new ArrowTryPanel(a,b,names->{});
            size(tried.front,2184,h);
            for(View v:new View[]{tried.front})v.setBackgroundColor(0xff000000);
            Bitmap draft=draw(tried.front);
            assertNull(b.save());
            FrameLayout panel=new FrameLayout(a);panel.layout(0,0,2184,h);panel.setBackgroundColor(0xff000000);
            VirtualController pad=new VirtualController(null,panel,a);
            pad.setKeySender(new ArrowKeySender((k,d,m)->{}));pad.refreshLayout();size(panel,2184,h);
            for(int n=0;n<panel.getChildCount();n++){
                View v=panel.getChildAt(n);
                if("Edit gamepad".contentEquals(String.valueOf(v.getContentDescription())))v.setVisibility(View.INVISIBLE);
            }
            Bitmap live=draw(panel);
            assertTrue("same pixels "+xbox,draft.sameAs(live));
            write(live,"a4-play-"+(xbox?"handheld":"classic"));
        }
        ArrowBoard c=cover();
        c.edit(()->{for(int n=0;n<4;n++){c.item(n).color=all[n+1];c.item(n).opacity=100-n*25;}});
        ArrowTryPanel tried=new ArrowTryPanel(a,c,names->{});
        size(tried.cover,720,1360);
        Bitmap draft=draw(tried.cover);
        assertNull(c.save());
        ArrowCoverPad live=new ArrowCoverPad(a,(m,n,x)->{},s->{},ArrowCoverLayout.load(a),null,false);
        size(live,720,1360);
        assertTrue(draft.sameAs(draw(live)));
        write(draft,"a4-play-cover");
        ArrowLayoutEditor e=editor(true,2184,1968);
        e.board.select(1);tag(e,"style").performClick();idle();settle(e,2184,1968);
        write(draw(content(e)),"a4-style-cover");
        e.dismiss();
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test public void theToolsFitEveryWindowWithLargeText() throws Exception {
        Object[][] cases={{"unfolded",2184,1968,true,1f},{"folded",1080,2520,true,1f},{"landscape",2520,1080,false,1f},{"narrow",720,1280,true,1f},
                {"large",1080,2520,true,1.5f},{"large-landscape",1280,720,false,1.5f}};
        for(Object[] c:cases){
            String name=(String)c[0];int w=(int)c[1],h=(int)c[2];
            RuntimeEnvironment.setFontScale((float)c[4]);
            a=Robolectric.buildActivity(Activity.class).setup().visible().get();
            settings=new ArrowToolbarSettings(a);
            settings.setXboxPreset((boolean)c[3]);
            front((boolean)c[3]).edit().clear().commit();
            ArrowLayoutEditor e=editor(false,w,h);
            int n=add(e.board,"Shift",Mode.HOLD);
            e.board.select(n);click(e,"Move");e.board.select(n);
            tag(e,"duplicate").performClick();idle();settle(e,w,h);
            assertEquals(n+1,e.board.first());
            write(draw(content(e)),"a4-actions-"+name);
            tag(e,"style").performClick();idle();
            tag(e,"tint.ROSE").performClick();idle();
            pick(e.board,6,7,8,9);tag(e,"tint.TEAL").performClick();idle();
            pick(e.board,3,4,5);tag(e,"tint.LAVENDER").performClick();idle();
            settle(e,w,h);
            write(draw(content(e)),"a4-style-"+name);
            // The preview stays useful and the slider, Done and Save are on screen.
            assertTrue(name+" canvas "+e.canvas.getHeight(),e.canvas.getHeight()>=h*.3f);
            for(View v:new View[]{tag(e,"style.opacity"),tag(e,"style.done"),tag(e,"tint.ORIGINAL"),ArrowEditingTest.find(content(e),"Save")}){
                Rect0 r=new Rect0(v,content(e));
                assertTrue(name+" "+v.getTag()+" "+r,r.left>=0&&r.top>=0&&r.right<=w&&r.bottom<=h);
                assertTrue(name+" "+v.getTag()+" "+r,r.right-r.left>=72&&r.bottom-r.top>=72);
            }
            click(e,"Try");settle(e,w,h);
            write(draw(content(e)),"a4-try-"+name);
            click(e,"Done");
            e.dismiss();
        }
        RuntimeEnvironment.setFontScale(1);
    }
    private static final class Rect0 {
        final int left,top,right,bottom;
        Rect0(View v,View root){
            android.graphics.Rect r=new android.graphics.Rect(0,0,v.getWidth(),v.getHeight());
            ((ViewGroup)root).offsetDescendantRectToMyCoords(v,r);
            left=r.left;top=r.top;right=r.right;bottom=r.bottom;
        }
        @Override public String toString(){return left+","+top+" "+right+","+bottom;}
    }
}
