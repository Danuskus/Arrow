package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.limelight.R;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.FileOutputStream;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w860dp-h780dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowToolbarOrderTest {
    private Activity ui;
    private ArrowToolbarSettings bar;
    private ArrowProfiles profiles;
    @Before public void setup(){
        ui=Robolectric.buildActivity(Activity.class).setup().visible().get();
        profiles=new ArrowProfiles(ui);
        bar=new ArrowToolbarSettings(ui);
    }
    @After public void done(){ui.finish();}
    @Test public void profileSwitchDeletionAndTransferPreserveOrderSymbolVisibilityAndOpacity() throws Exception {
        String first=profiles.active();
        bar.save(Arrays.asList(new ArrowShortcut("First","A",3),new ArrowShortcut("Second","C"),
                new ArrowShortcut("Third","B",6)));
        bar.setVisible("slot0",false);bar.setVisible("slot1",false);
        bar.setVisible("performance",true);bar.setVisible("profiles",false);
        bar.reorder(Arrays.asList("slot2","zoom","slot0","performance"));
        bar.setAppearance(0,56);bar.setAppearance(1,65);bar.setAppearance(2,19);
        bar.delete(1);
        assertEquals("Third",bar.shortcuts().get(1).label);
        assertEquals("slot1",bar.pins(2).get(0));assertFalse(bar.visible("slot0"));
        assertEquals("zoom",bar.pins(2).get(1));
        List<String> order=bar.pins(2);
        String empty=profiles.create("Fresh",0,false);
        profiles.activate(empty);assertTrue(bar.visible("profiles"));assertFalse(bar.visible("performance"));
        assertTrue(bar.shortcuts().isEmpty());assertEquals(48,bar.appearance(0));
        profiles.activate(first);JSONObject data=profiles.export(first);
        String next=profiles.copyIn(data,"Copy");profiles.activate(next);
        assertEquals(order,bar.pins(2));assertEquals(6,bar.shortcuts().get(1).symbol);
        assertEquals(56,bar.appearance(0));assertEquals(65,bar.appearance(1));assertEquals(19,bar.appearance(2));
        bar.setVisible("profiles",true);profiles.activate(first);assertFalse(bar.visible("profiles"));
    }
    @Test public void oldFormatLoadsAndMalformedToolbarDoesNotRegisterAProfile()throws Exception{
        JSONObject data=profiles.export(profiles.active());data.remove("toolbar");
        String id=profiles.copyIn(data,"Legacy");
        profiles.activate(id);assertEquals(48,bar.appearance(0));
        data=profiles.export(id);data.getJSONObject("toolbar").put("size",900);
        try{profiles.copyIn(data,"Oversize");fail();}catch(JSONException expected){}
        assertEquals(2,profiles.ids().size());
        data.getJSONObject("toolbar").put("size",52).getJSONArray("layout")
                .put(new JSONObject().put("id","quit").put("show",true));
        String clean=profiles.copyIn(data,"Safe");profiles.activate(clean);
        assertFalse(bar.pins(0).contains("quit"));assertEquals(52,bar.appearance(0));
    }
    private void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    private void motion(View v,int kind,float y,long time){
        MotionEvent e=MotionEvent.obtain(10,time,kind,10,y,0);
        try{v.dispatchTouchEvent(e);}finally{e.recycle();}
    }
    @Test public void dragReordersOnlyOnReleaseAndArrowsAreAnAlternative(){
        ScrollView scroller=new ScrollView(ui);
        ArrowToolbarOrder arrangement=new ArrowToolbarOrder(ui,bar,()->{},scroller);
        scroller.addView(arrangement.items);ui.setContentView(scroller);
        arrangement.refresh();idle();
        ViewGroup first=(ViewGroup)arrangement.items.getChildAt(0);
        View grip=first.getChildAt(0);
        motion(grip,0,12,10);motion(grip,2,121,14);motion(grip,3,121,20);
        assertEquals("keyboard",bar.pins(0).get(0));
        motion(grip,0,12,30);motion(grip,2,121,34);motion(grip,1,121,40);idle();
        assertEquals("keyboard",bar.pins(0).get(2));
        ViewGroup moved=(ViewGroup)arrangement.items.getChildAt(2);
        moved.getChildAt(3).performClick();
        assertEquals("keyboard",bar.pins(0).get(1));
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void iconsHaveAccessibleNamesAndGripUsesIndependentOpacity()throws Exception{
        bar.setVisible("gamepad",true);bar.setVisible("performance",true);
        bar.save(Arrays.asList(ArrowActions.monitor(1),ArrowActions.monitor(2),new ArrowShortcut("Map","M",7)));
        bar.setAppearance(0,56);bar.setAppearance(1,85);bar.setAppearance(2,22);
        FrameLayout parent=new FrameLayout(ui);
        ArrowQuickControls strip=new ArrowQuickControls(ui);
        parent.addView(strip,new FrameLayout.LayoutParams(-2,-2));ui.setContentView(parent);
        strip.mark("gamepad",true);strip.mark("cover",true);idle();
        assertEquals(56,strip.getHeight());assertEquals(.85f,strip.getAlpha(),.01f);
        assertTrue(strip.findViewById(R.id.arrow_profiles) instanceof ImageButton);
        assertTrue(strip.findViewById(R.id.arrow_gamepad) instanceof ImageButton);
        assertTrue(strip.findViewWithTag("M") instanceof ImageButton);
        assertTrue(strip.findViewWithTag("M").getContentDescription().toString().contains("Map"));
        LinearLayout actions=(LinearLayout)strip.findViewById(R.id.arrow_gamepad).getParent();
        for(int i=0;i<actions.getChildCount();i++){
            assertTrue(actions.getChildAt(i) instanceof ImageButton);
            assertNotNull(actions.getChildAt(i).getContentDescription());
        }
        Bitmap b=Bitmap.createBitmap(strip.getWidth()+32,strip.getHeight()+32,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);canvas.drawColor(0xff120d12);canvas.translate(16,16);strip.draw(canvas);
        try(FileOutputStream stream=new FileOutputStream("build/arrow-toolbar.png")){
            b.compress(Bitmap.CompressFormat.PNG,100,stream);
        }
        strip.findViewById(R.id.arrow_control_handle).performLongClick();idle();
        assertEquals(56,strip.getWidth());assertEquals(.22f,strip.getAlpha(),.01f);
    }
}
