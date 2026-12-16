package com.limelight.ui;

import android.app.Activity;
import android.app.Application;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.ui.ArrowCoverLayout.Mode;
import com.limelight.ui.ArrowCoverLayout.Pad;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w860dp-h780dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowCustomButtonsTest {
    private Activity a;
    private ArrowToolbarSettings settings;
    private ArrowProfiles profiles;
    private final List<String> sent=new ArrayList<>();
    private ArrowKeySender sender;
    @Before public void setup(){
        a=Robolectric.buildActivity(Activity.class).setup().visible().get();
        settings=new ArrowToolbarSettings(a);
        profiles=new ArrowProfiles(a);
        sender=new ArrowKeySender((key,direction,modifiers)->sent.add(key+":"+direction+":"+modifiers));
    }
    @After public void close(){sender.releaseAll();a.finish();}
    private static void layout(View v,int w,int h){
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    private void advance(long ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));}
    private void touch(View v,int action,float x,float y){
        MotionEvent e=MotionEvent.obtain(10,12,action,x,y,0);
        try{assertTrue(v.dispatchTouchEvent(e));}finally{e.recycle();}
    }
    private void center(View v,int action){touch(v,action,v.getWidth()/2f,v.getHeight()/2f);}
    private ArrowBoard front(){return new ArrowBoard(a,false,860,390,1);}
    private void add(ArrowBoard b,String chord,Key key,Mode mode){
        ArrowBoard.Item item=b.newButton();
        item.key=key;item.behavior=mode;
        if(chord!=null)item.shortcut=new ArrowShortcut(chord,chord);
        b.applyButton(b.count(),item);
    }
    @Test public void defaultIsPlayableAndBothLayoutsKeepIndependentButtons()throws Exception{
        profiles.startStream();
        assertEquals("My controls",profiles.activeName());
        assertTrue(settings.visible("gamepad"));
        assertEquals(0,ArrowCoverLayout.loadExtras(a,false).length);
        assertEquals(0,ArrowCoverLayout.loadExtras(a,true).length);
        assertEquals(Key.LB,new ArrowCoverLayout().pads[0].key);
        for(boolean split:new boolean[]{true,false}){
            settings.setXboxPreset(split);
            ArrowBoard board=front();
            add(board,split?"Shift":"Ctrl+M",Key.OFF,split?Mode.HOLD:Mode.TOGGLE);
            assertNull(board.save());
        }
        JSONObject copy=profiles.export(profiles.active());
        String id=profiles.copyIn(copy,"Road trip");
        profiles.activate(id);
        Pad p=ArrowCoverLayout.loadExtras(a,true)[0];
        assertEquals("Shift",p.shortcut.chord);assertEquals(Mode.HOLD,p.mode());
        assertEquals(Mode.TOGGLE,ArrowCoverLayout.loadExtras(a,false)[0].mode());
        settings.setXboxPreset(true);
        ArrowBoard board=front();board.reset();assertNull(board.save());
        assertEquals(0,ArrowCoverLayout.loadExtras(a,true).length);
        profiles.startStream();assertEquals(1,ArrowCoverLayout.loadExtras(a,true).length);
    }
    @Test public void oldProfileHasNoExtrasAndDamagedImportsAreRejectedAtomically()throws Exception{
        JSONObject legacy=profiles.export(profiles.active());
        legacy.getJSONObject("classic").remove("custom_buttons");
        legacy.getJSONObject("xbox").remove("custom_buttons");
        JSONObject first=legacy.getJSONObject("cover").getJSONArray("pads").getJSONObject(0);
        for(String key:new String[]{"symbol","square","caption","mode"})first.remove(key);
        first.put("label","Map").put("chord","M");
        profiles.activate(profiles.copyIn(legacy,"Imported"));
        ArrowCoverLayout old=ArrowCoverLayout.load(a);
        assertEquals(Mode.TAP,old.pads[0].mode());assertEquals(Mode.HOLD,old.pads[1].mode());
        assertEquals(0,ArrowCoverLayout.loadExtras(a,true).length);
        for(String bad:new String[]{"mode","symbol","shape","too many"}){
            JSONObject test=new JSONObject(legacy.toString());
            JSONObject pad=new JSONObject(first.toString());
            JSONArray extra=new JSONArray().put(pad);
            test.getJSONObject("classic").put("custom_buttons",extra);
            if(bad.equals("mode"))pad.put("mode","STICK");
            if(bad.equals("symbol"))pad.put("symbol",90);
            if(bad.equals("shape"))pad.put("round",true).put("square",true);
            if(bad.equals("too many"))for(int i=0;i<16;i++)extra.put(pad);
            try{profiles.copyIn(test,"Invalid");fail(bad);}catch(IllegalArgumentException|JSONException wanted){}
            assertEquals(2,profiles.ids().size());
        }
    }
    @Test public void sharedModifierOutlivesTapAndOtherHoldsAcrossScreens(){
        Pad shift=new Pad(Key.OFF,.5f,.5f,.25f,.25f);
        shift.shortcut=new ArrowShortcut("Run","Shift");shift.behavior=Mode.HOLD;
        Pad combo=new Pad(Key.OFF,.5f,.5f,.25f,.25f);
        combo.shortcut=new ArrowShortcut("Map","Shift+M");combo.behavior=Mode.TOGGLE;
        ArrowButtonInput front=new ArrowButtonInput(new Pad[]{shift},sender,s->fail(),()->{});
        ArrowButtonInput back=new ArrowButtonInput(new Pad[]{combo},sender,s->fail(),()->{});
        front.touch(0,true);back.touch(0,true);back.touch(0,false);
        assertTrue(back.active(0));
        sender.tap(ArrowShortcut.parse("Shift+F"));advance(80);
        front.touch(0,false);assertEquals(4,sent.size());
        back.touch(0,true);back.touch(0,false);
        assertEquals(Arrays.asList("160:3:0","77:3:1","70:3:1","70:4:1","77:4:1","160:4:0"),sent);
    }
    @Test public void controllerPulseLatchAndHoldNeverClobberEachOther(){
        ArrowCoverLayout layout=new ArrowCoverLayout();
        Pad[] pads=layout.pads;
        pads[0].behavior=Mode.TAP;pads[1].behavior=Mode.TOGGLE;pads[2].behavior=Mode.HOLD;
        pads[1].key=Key.LB;
        ArrowButtonInput engine=new ArrowButtonInput(pads,sender,s->fail(),()->{});
        engine.touch(0,true);engine.touch(0,false);assertEquals(1,engine.mask());
        advance(54);assertTrue(engine.active(0));
        engine.touch(1,true);engine.touch(1,false);engine.touch(2,true);advance(20);
        assertFalse(engine.active(0));assertEquals(5,engine.mask());
        engine.touch(1,true);engine.touch(1,false);assertEquals(4,engine.mask());
        engine.touch(0,true);engine.clear();advance(500);assertEquals(0,engine.mask());
    }
    @Test public void freshContactsOnlyToggleOnceAndCoverCancellationReleasesKeyboard(){
        ArrowCoverLayout layout=new ArrowCoverLayout();
        layout.pads[0].behavior=Mode.TOGGLE;layout.pads[0].shortcut=new ArrowShortcut("Run","Shift");
        layout.pads[1].behavior=Mode.TOGGLE;
        int[] output={0};
        ArrowCoverPad pad=new ArrowCoverPad(a,(m,e,max)->output[0]=m,s->fail(),layout,sender);
        pad.layout(0,0,400,400);
        touch(pad,0,300,100);touch(pad,2,100,100);touch(pad,1,100,100);
        assertEquals(0,output[0]);assertEquals(Collections.singletonList("160:3:0"),sent);
        touch(pad,0,100,100);touch(pad,1,100,100);assertEquals(2,output[0]);
        touch(pad,0,300,300);touch(pad,3,300,300);
        assertEquals(0,output[0]);assertEquals(Arrays.asList("160:3:0","160:4:0"),sent);
    }
    @Test public void newFrontViewsContributeToRealControllerPacketsAndClearWhenHidden(){
        settings.setXboxPreset(true);
        ArrowBoard b=front();
        add(b,null,Key.A,Mode.TOGGLE);add(b,"Shift",Key.OFF,Mode.HOLD);
        assertNull(b.save());
        FrameLayout panel=new FrameLayout(a);a.setContentView(panel);layout(panel,860,390);
        ControllerHandler host=mock(ControllerHandler.class);
        VirtualController pad=new VirtualController(host,panel,a);
        pad.setKeySender(sender);pad.refreshLayout();pad.show();layout(panel,860,390);
        View game=panel.findViewWithTag("custom.0"),keyboard=panel.findViewWithTag("custom.1");
        center(game,0);center(game,1);assertTrue(game.isSelected());
        center(keyboard,0);
        pad.getControllerInputContext().leftStickX=14000;
        pad.sendControllerInputContext();
        verify(host,atLeastOnce()).reportOscState(eq((int)ControllerPacket.A_FLAG),eq((short)14000),anyShort(),anyShort(),anyShort(),anyByte(),anyByte());
        pad.hide();advance(150);
        assertFalse(game.isSelected());assertEquals(View.GONE,game.getVisibility());
        assertEquals(Arrays.asList("160:3:0","160:4:0"),sent);
        verify(host,atLeastOnce()).reportOscState(eq(0),eq((short)0),anyShort(),anyShort(),anyShort(),anyByte(),anyByte());
    }
}
