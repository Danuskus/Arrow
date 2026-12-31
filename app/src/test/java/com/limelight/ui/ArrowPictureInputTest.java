package com.limelight.ui;

import android.app.Application;
import android.graphics.Rect;
import android.os.Looper;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.WindowInsetsCompat;
import com.limelight.Game;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.binding.input.capture.InputCaptureProvider;
import com.limelight.binding.input.touch.AbsoluteTouchContext;
import com.limelight.binding.input.touch.TouchContext;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;
import com.limelight.nvstream.NvConnection;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.PanZoomHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real touches through the stream screen's own views, up to what the PC is told. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w1092dp-h984dp-land-xhdpi",
        shadows=com.limelight.shadows.ShadowMoonBridge.class)
public class ArrowPictureInputTest {
    private Game game;
    private NvConnection pc;
    private PreferenceConfiguration prefs;
    private FrameLayout root;
    private View background;
    private StreamView stream;
    private ArrowPlayLayout layout;
    private VirtualController pad;
    private Insets cutout=Insets.NONE;
    /** Everything sent, in order. Positions are fractions of the picture. */
    private final List<String> sent=new ArrayList<>();
    private float[] at;
    private long time=1000;
    private ArrowPicture place;
    private PanZoomHandler zoom;
    private final ArrowPlayLayout.Places places=new ArrowPlayLayout.Places(){
        @Override public ArrowPicture at(String screen){return place;}
        @Override public void placed(boolean placed){zoom.setPlaced(placed);}
    };

    @Before public void open(){
        game=Robolectric.buildActivity(Game.class).create().get();
        prefs=PreferenceConfiguration.readPreferences(game);
        prefs.ignoreSynthEvents=false;prefs.enableMultiTouchScreen=false;prefs.touchscreenTrackpad=false;
        pc=mock(NvConnection.class);
        doAnswer(i->{
            at=new float[]{i.<Short>getArgument(0)/(float)i.<Short>getArgument(2),i.<Short>getArgument(1)/(float)i.<Short>getArgument(3)};
            sent.add("move");return null;}).when(pc).sendMousePosition(anyShort(),anyShort(),anyShort(),anyShort());
        doAnswer(i->{sent.add("down"+i.getArgument(0));return null;}).when(pc).sendMouseButtonDown(anyByte());
        doAnswer(i->{sent.add("up"+i.getArgument(0));return null;}).when(pc).sendMouseButtonUp(anyByte());
        root=new FrameLayout(game){@Override public WindowInsets getRootWindowInsets(){
            return new WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.displayCutout(),cutout).build().toWindowInsets();}};
        background=new View(game);root.addView(background,new FrameLayout.LayoutParams(-1,-1));
        background.setOnTouchListener(game);
        stream=new StreamView(game);stream.setDesiredAspectRatio(16/9.);
        root.addView(stream,new FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER));
        layout=new ArrowPlayLayout(root,stream,background,()->pad.refreshLayout());
        pad=new VirtualController(null,layout.controls(),game);
        zoom=new PanZoomHandler(game,game,stream,prefs);
        set("panZoomHandler",zoom);
        InputCaptureProvider capture=mock(InputCaptureProvider.class);
        when(capture.isCapturingActive()).thenReturn(true);
        set("streamView",stream);set("rootView",root);set("prefConfig",prefs);set("conn",pc);set("grabbedInput",true);
        set("controllerHandler",mock(ControllerHandler.class));set("inputCaptureProvider",capture);
        TouchContext[] contexts=ReflectionHelpers.getField(game,"touchContextMap");
        for(int i=0;i<contexts.length;i++)contexts[i]=new AbsoluteTouchContext(pc,i,stream,false);
    }
    private void set(String field,Object value){ReflectionHelpers.setField(game,field,value);}
    private static void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    /** These views aren't in a window, which would repeat a request made during layout. Every pass starts fresh instead. */
    private static void refresh(View v){
        v.forceLayout();
        if(v instanceof android.view.ViewGroup)for(int i=0;i<((android.view.ViewGroup)v).getChildCount();i++)refresh(((android.view.ViewGroup)v).getChildAt(i));
    }
    private void measure(int w,int h){
        refresh(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        root.layout(0,0,w,h);
    }
    private void show(int w,int h,boolean handheld){
        new ArrowToolbarSettings(game).setXboxPreset(handheld);
        for(int i=0;i<3;i++){measure(w,h);layout.set(handheld,50,16/9.,places);idle();}
        measure(w,h);pad.refreshLayout();pad.show();measure(w,h);
        for(int i=0;i<layout.controls().getChildCount();i++)assertTrue(layout.controls().getChildAt(i).getWidth()>0);
    }

    /** ids and points: {id,x,y}. index is the finger this action is about. */
    private void send(int action,int index,int tool,int buttons,float[]... fingers){
        MotionEvent.PointerProperties[] p=new MotionEvent.PointerProperties[fingers.length];
        MotionEvent.PointerCoords[] c=new MotionEvent.PointerCoords[fingers.length];
        for(int i=0;i<fingers.length;i++){
            p[i]=new MotionEvent.PointerProperties();p[i].id=(int)fingers[i][0];p[i].toolType=tool;
            c[i]=new MotionEvent.PointerCoords();c[i].x=fingers[i][1];c[i].y=fingers[i][2];c[i].pressure=1;c[i].size=1;
        }
        time+=10;
        MotionEvent e=event(action,index,tool,buttons,p,c);
        root.dispatchTouchEvent(e);e.recycle();
    }
    private MotionEvent event(int action,int index,int tool,int buttons,MotionEvent.PointerProperties[] p,MotionEvent.PointerCoords[] c){
        return MotionEvent.obtain(1000,time,action|index<<MotionEvent.ACTION_POINTER_INDEX_SHIFT,p.length,p,c,0,buttons,1,1,
                0,0,tool==MotionEvent.TOOL_TYPE_MOUSE?InputDevice.SOURCE_MOUSE:InputDevice.SOURCE_TOUCHSCREEN,0);
    }
    private void finger(int action,int index,float[]... fingers){send(action,index,MotionEvent.TOOL_TYPE_FINGER,0,fingers);}
    private static float[] f(int id,float x,float y){return new float[]{id,x,y};}
    private void wait(int ms){time+=ms;Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
    private void tap(float x,float y){
        wait(1000);sent.clear();at=null;
        finger(MotionEvent.ACTION_DOWN,0,f(0,x,y));finger(MotionEvent.ACTION_UP,0,f(0,x,y));
        wait(200);
    }
    private Rect picture(){return new Rect(stream.getLeft(),stream.getTop(),stream.getRight(),stream.getBottom());}
    private void assertAt(float x,float y){
        assertNotNull("nothing sent",at);
        assertEquals(x,at[0],.002f);assertEquals(y,at[1],.002f);
    }
    private VirtualControllerElement control(int id){
        for(VirtualControllerElement e:pad.getElements())if(e.controlId()==id)return e;
        throw new AssertionError("no control "+id);
    }
    private float[] middle(int finger,View v){
        View panel=layout.controls();
        return f(finger,panel.getLeft()+v.getLeft()+v.getWidth()/2f,panel.getTop()+v.getTop()+v.getHeight()/2f);
    }

    @Test public void handheldTapsLandUnderTheFingerBesideACamera(){
        for(Insets camera:new Insets[]{Insets.NONE,Insets.of(95,0,0,0),Insets.of(0,95,0,0),Insets.of(0,0,95,0)}){
            cutout=camera;
            show(2184,1968,true);
            Rect p=picture();
            for(float x:new float[]{.1f,.5f,.9f})for(float y:new float[]{.1f,.5f,.9f}){
                tap(p.left+x*p.width(),p.top+y*p.height());
                assertAt(x,y);
            }
        }
    }

    @Test public void blackBarsNeverClickTheDesktop(){
        show(2184,1968,false);
        Rect p=picture();
        assertTrue(p.top>100);
        tap(1000,p.top-20);assertEquals("[]",sent.toString());
        tap(1000,p.bottom+20);assertEquals("[]",sent.toString());
        tap(1000,p.bottom-1);assertEquals("[move, down1, up1]",sent.toString());
    }

    @Test public void aFingerOnTheVideoStaysOnTheVideoWhileAButtonIsHeld(){
        show(2184,1968,false);
        float[] a=middle(0,control(6));
        finger(MotionEvent.ACTION_DOWN,0,a);
        assertEquals("[A]",pad.held().toString());
        Rect p=picture();
        float[] on=f(1,p.left+p.width()*.5f,p.top+p.height()*.25f);
        finger(MotionEvent.ACTION_POINTER_DOWN,1,a,on);
        finger(MotionEvent.ACTION_POINTER_UP,1,a,on);
        wait(200);
        assertAt(.5f,.25f);
        assertEquals("[move, down1, up1]",sent.toString());
        assertEquals("[A]",pad.held().toString());
        finger(MotionEvent.ACTION_UP,0,a);
        assertEquals("[]",pad.held().toString());
    }

    @Test public void aMouseDragUsesTheZoomedPicture(){
        show(2184,1968,false);
        stream.setPivotX(0);stream.setPivotY(0);
        stream.setScaleX(2);stream.setScaleY(2);stream.setX(-500);stream.setY(-300);
        send(MotionEvent.ACTION_DOWN,0,MotionEvent.TOOL_TYPE_MOUSE,MotionEvent.BUTTON_PRIMARY,f(0,1000,900));
        assertAt(1500f/2/stream.getWidth(),1200f/2/stream.getHeight());
    }

    private static final Insets[] CAMERAS={Insets.NONE,Insets.of(95,0,0,0),Insets.of(0,95,0,0),Insets.of(0,0,95,0)};
    private static final ArrowPicture[] PLACES={new ArrowPicture(0,0,.5,1),new ArrowPicture(1,1,.3,1),new ArrowPicture(.5,.5,.8,1),
            new ArrowPicture(.3,.9,.62,1.4),new ArrowPicture(.123,.456,.777,.7)};

    @Test public void clicksMatchThePlacedPictureToItsLastPixel(){
        for(int[] s:new int[][]{{2184,1968},{1080,2520},{2520,1080},{720,1280}})for(boolean handheld:new boolean[]{false,true})
            for(Insets camera:CAMERAS)for(ArrowPicture where:PLACES){
                cutout=camera;place=where;
                show(s[0],s[1],handheld);
                pad.hide(); // Only the picture is under test here.
                Rect p=picture();
                String label=s[0]+"x"+s[1]+" handheld "+handheld+" "+camera+" "+where.text();
                ArrowPlayLayout.Screen screen=screen(handheld);
                assertEquals(label,screen.picture(where),p);
                assertTrue(label,screen.area.contains(p));
                float[][] spots={{p.left,p.top},{p.right-1,p.top},{p.left,p.bottom-1},{p.right-1,p.bottom-1},{p.exactCenterX(),p.exactCenterY()}};
                for(float[] t:spots){
                    tap(t[0],t[1]);
                    assertEquals(label,"[move, down1, up1]",sent.toString());
                    assertEquals(label,(t[0]-p.left)/p.width(),at[0],1f/p.width());
                    assertEquals(label,(t[1]-p.top)/p.height(),at[1],1f/p.height());
                }
                for(float[] t:new float[][]{{p.left-1,p.centerY()},{p.right,p.centerY()},{p.centerX(),p.top-1},{p.centerX(),p.bottom}}){
                    if(t[0]<0||t[1]<0||t[0]>=s[0]||t[1]>=s[1])continue;
                    tap(t[0],t[1]);
                    assertEquals(label+" beside at "+t[0]+","+t[1],"[]",sent.toString());
                }
            }
    }
    private ArrowPlayLayout.Screen screen(boolean handheld){
        return ArrowPlayLayout.screen(root,handheld,50,16/9.,16/9.,false,false);
    }

    @Test public void aHeldButtonOverTheVideoKeepsItsFingerAndTheVideoKeepsIts(){
        for(boolean handheld:new boolean[]{false,true}){
            place=new ArrowPicture(.5,.5,1,1);
            show(2184,1968,handheld);
            Rect p=picture();
            float[] a=middle(0,control(6));
            assertTrue(p.contains((int)a[1],(int)a[2]));
            sent.clear();
            finger(MotionEvent.ACTION_DOWN,0,a);
            assertEquals("[A]",pad.held().toString());
            // The first finger slides from the button onto open video, the second from the video onto the button.
            float[] open=f(0,p.left+30,p.top+30),video=f(1,p.left+60,p.top+60),over=middle(1,control(6));
            finger(MotionEvent.ACTION_POINTER_DOWN,1,a,video);
            wait(150);
            assertEquals("[move, down1]",sent.toString());
            finger(MotionEvent.ACTION_MOVE,0,open,over);
            assertEquals((over[1]-p.left)/p.width(),at[0],.002f);
            sent.clear();
            finger(MotionEvent.ACTION_POINTER_UP,1,open,over);
            assertEquals("[up1]",sent.toString());
            sent.clear();
            finger(MotionEvent.ACTION_UP,0,open);
            assertEquals("[]",pad.held().toString());assertEquals("[]",sent.toString());
        }
    }

    @Test public void pressingAButtonDoesNotEndADragOnTheVideo(){
        show(2184,1968,false);
        Rect p=picture();
        float[] video=f(0,p.left+60,p.top+60),a=middle(1,control(6));
        finger(MotionEvent.ACTION_DOWN,0,video);
        wait(150);
        finger(MotionEvent.ACTION_POINTER_DOWN,1,video,a);
        assertEquals("[A]",pad.held().toString());assertEquals("[move, down1]",sent.toString());
        video=f(0,p.left+300,p.top+200);
        finger(MotionEvent.ACTION_MOVE,0,video,a);
        assertEquals(300f/p.width(),at[0],.002f);assertEquals(200f/p.height(),at[1],.002f);
        finger(MotionEvent.ACTION_POINTER_UP,1,video,a);
        assertEquals("[]",pad.held().toString());assertFalse(sent.contains("up1"));
        finger(MotionEvent.ACTION_UP,0,video);
        assertEquals("up1",sent.get(sent.size()-1));
    }

    @Test public void cancellingLetsGoOfBothSides(){
        show(2184,1968,false);
        Rect p=picture();
        float[] a=middle(0,control(6)),video=f(1,p.left+60,p.top+60);
        finger(MotionEvent.ACTION_DOWN,0,a);
        finger(MotionEvent.ACTION_POINTER_DOWN,1,a,video);
        wait(150);
        finger(MotionEvent.ACTION_CANCEL,0,a,video);
        assertEquals("[move, down1, up1]",sent.toString());
        assertEquals("[]",pad.held().toString());
        // The next touch starts clean.
        tap(p.centerX(),p.top+60);
        assertEquals("[move, down1, up1]",sent.toString());
    }

    @Test public void aFingerBesideThePictureDoesNotDisturbADrag(){
        place=new ArrowPicture(0,0,.5,1);
        show(2184,1968,false);pad.hide();
        Rect p=picture();
        float[] beside=f(4,p.right+200,p.bottom+200),on=f(7,p.left+100,p.top+100);
        finger(MotionEvent.ACTION_DOWN,0,beside);
        finger(MotionEvent.ACTION_POINTER_DOWN,1,beside,on);
        wait(150);
        assertEquals("[move, down1]",sent.toString());
        assertEquals(100f/p.width(),at[0],.002f);
        on=f(7,p.left+400,p.top+300);
        finger(MotionEvent.ACTION_MOVE,0,beside,on);
        assertEquals(400f/p.width(),at[0],.002f);assertEquals(300f/p.height(),at[1],.002f);
        finger(MotionEvent.ACTION_POINTER_UP,0,beside,on);
        // Leaving the picture holds the cursor at its edge, and lifting there still lets go.
        on=f(7,p.right+500,p.top+300);
        finger(MotionEvent.ACTION_MOVE,0,on);
        assertEquals(1,at[0],.002f);
        finger(MotionEvent.ACTION_UP,0,on);
        assertEquals("up1",sent.get(sent.size()-1));
        assertEquals(1,java.util.Collections.frequency(sent,"down1"));
    }

    @Test public void batchedPositionsUseTheSamePicture(){
        place=new ArrowPicture(1,.4,.5,1);
        show(2184,1968,false);
        Rect p=picture();
        float[] button=middle(0,control(12));
        assertFalse(p.contains((int)button[1],(int)button[2]));
        finger(MotionEvent.ACTION_DOWN,0,button);
        finger(MotionEvent.ACTION_POINTER_DOWN,1,button,f(1,p.left+100,p.top+100));
        wait(150);
        List<Float> xs=new ArrayList<>();
        doAnswer(i->{xs.add(i.<Short>getArgument(0)/(float)i.<Short>getArgument(2));return null;})
                .when(pc).sendMousePosition(anyShort(),anyShort(),anyShort(),anyShort());
        MotionEvent.PointerProperties[] pp={new MotionEvent.PointerProperties(),new MotionEvent.PointerProperties()};
        MotionEvent.PointerCoords[] c={new MotionEvent.PointerCoords(),new MotionEvent.PointerCoords()};
        for(int i=0;i<2;i++){pp[i].id=i;pp[i].toolType=MotionEvent.TOOL_TYPE_FINGER;}
        c[0].x=button[1];c[0].y=button[2];c[1].x=p.left+200;c[1].y=p.top+100;
        time+=10;MotionEvent e=event(MotionEvent.ACTION_MOVE,0,MotionEvent.TOOL_TYPE_FINGER,0,pp,c);
        c[1].x=p.left+300;e.addBatch(time+=5,c,0);
        c[1].x=p.left+400;e.addBatch(time+=5,c,0);
        root.dispatchTouchEvent(e);e.recycle();
        assertEquals(3,xs.size());
        for(int i=0;i<3;i++)assertEquals((200+100*i)/(float)p.width(),xs.get(i),.002f);
    }

    @Test public void nativeTouchKeepsFingerNumbersAndSkipsMargins(){
        prefs.enableMultiTouchScreen=true;
        place=new ArrowPicture(0,1,.5,1);
        show(2184,1968,false);pad.hide();
        Rect p=picture();
        List<String> touches=new ArrayList<>();
        doAnswer(i->{touches.add(i.getArgument(0)+":"+i.getArgument(1)+String.format(java.util.Locale.US,"@%.2f,%.2f",i.<Float>getArgument(2),i.<Float>getArgument(3)));return 0;})
                .when(pc).sendTouchEvent(anyByte(),anyInt(),anyFloat(),anyFloat(),anyFloat(),anyFloat(),anyFloat(),anyShort());
        float[] out=f(2,p.right+50,p.top+50),in=f(5,p.left+p.width()*.25f,p.top+p.height()*.75f);
        finger(MotionEvent.ACTION_DOWN,0,out);
        finger(MotionEvent.ACTION_POINTER_DOWN,1,out,in);
        finger(MotionEvent.ACTION_MOVE,0,out,in);
        finger(MotionEvent.ACTION_POINTER_UP,1,out,in);
        finger(MotionEvent.ACTION_UP,0,out);
        assertEquals(3,touches.size());
        for(String t:touches)assertTrue(t,t.endsWith(":5@0.25,0.75"));
        assertTrue(sent.isEmpty());
    }

    @Test public void handheldKeepsMissedButtonsAwayFromTheVideo(){
        place=new ArrowPicture(.5,0,.4,1);
        show(2184,1968,true);
        Rect p=picture();
        View panel=layout.controls();
        TouchContext[] contexts=ReflectionHelpers.getField(game,"touchContextMap");
        contexts[0]=mock(TouchContext.class);
        for(int i=1;i<contexts.length;i++)contexts[i]=mock(TouchContext.class);
        prefs.touchscreenTrackpad=true;
        // The trackpad works beside the picture, but not between the buttons.
        assertTrue(p.right+50<2184 && p.bottom<panel.getTop());
        finger(MotionEvent.ACTION_DOWN,0,f(0,p.right+50,p.top+50));finger(MotionEvent.ACTION_CANCEL,0,f(0,p.right+50,p.top+50));
        verify(contexts[0]).touchDownEvent(anyInt(),anyInt(),anyLong(),eq(true));
        clearInvocations(contexts[0]);
        pad.hide();
        finger(MotionEvent.ACTION_DOWN,0,f(0,1000,panel.getTop()+400));
        verify(contexts[0],never()).touchDownEvent(anyInt(),anyInt(),anyLong(),anyBoolean());
    }

    @Test public void mouseButtonsAndPensBesideThePictureStayAway(){
        place=new ArrowPicture(.5,.5,.5,1);
        show(2184,1968,false);pad.hide();
        Rect p=picture();
        int mouse=MotionEvent.TOOL_TYPE_MOUSE,pen=MotionEvent.TOOL_TYPE_STYLUS,left=MotionEvent.BUTTON_PRIMARY;
        float[] out=f(0,p.left-40,p.top+50),in=f(0,p.left+50,p.top+50);
        send(MotionEvent.ACTION_DOWN,0,mouse,left,out);send(MotionEvent.ACTION_MOVE,0,mouse,left,in);send(MotionEvent.ACTION_UP,0,mouse,0,in);
        assertFalse(sent.toString(),sent.contains("down1")||sent.contains("up1"));
        send(MotionEvent.ACTION_DOWN,0,mouse,left,in);send(MotionEvent.ACTION_MOVE,0,mouse,left,out);send(MotionEvent.ACTION_UP,0,mouse,0,out);
        assertEquals(1,java.util.Collections.frequency(sent,"down1"));assertEquals("up1",sent.get(sent.size()-1));
        for(boolean host:new boolean[]{true,false}){
            sent.clear();wait(1000);
            List<Float> pens=new ArrayList<>();
            doAnswer(i->{if(host)pens.add(i.<Float>getArgument(3));return host?0:com.limelight.nvstream.jni.MoonBridge.LI_ERR_UNSUPPORTED;})
                    .when(pc).sendPenEvent(anyByte(),anyByte(),anyByte(),anyFloat(),anyFloat(),anyFloat(),anyFloat(),anyFloat(),anyShort(),anyByte());
            send(MotionEvent.ACTION_DOWN,0,pen,0,out);send(MotionEvent.ACTION_MOVE,0,pen,0,in);send(MotionEvent.ACTION_UP,0,pen,0,in);
            assertTrue(sent.isEmpty()&&pens.isEmpty());
            send(MotionEvent.ACTION_DOWN,0,pen,0,in);send(MotionEvent.ACTION_UP,0,pen,0,in);
            if(host){assertEquals(2,pens.size());assertEquals(50f/p.width(),pens.get(0),.002f);}
            else assertEquals("[move, down1, up1]",sent.toString().replace("down1, move","down1"));
        }
    }

    /** Pinches at one point until the picture is about this many times its size. */
    private void pinch(float x,float y,float from,float to){
        finger2(MotionEvent.ACTION_DOWN,0,f(0,x-from,y));
        finger2(MotionEvent.ACTION_POINTER_DOWN,1,f(0,x-from,y),f(1,x+from,y));
        for(int i=1;i<=40;i++){float d=from+(to-from)*i/40;finger2(MotionEvent.ACTION_MOVE,0,f(0,x-d,y),f(1,x+d,y));}
        finger2(MotionEvent.ACTION_POINTER_UP,1,f(0,x-to,y),f(1,x+to,y));finger2(MotionEvent.ACTION_UP,0,f(0,x-to,y));
    }
    private void finger2(int action,int index,float[]... f){finger(action,index,f);}

    @Test public void zoomStartsAndEndsAtThePlacedPictureAndTapsFollowIt(){
        place=new ArrowPicture(1,.2,.5,1);
        show(2184,1968,false);pad.hide();
        Rect home=picture();
        set("isPanZoomMode",true);
        pinch(home.centerX(),home.centerY(),100,300);
        set("isPanZoomMode",false);
        float scale=stream.getScaleX();
        assertTrue(""+scale,scale>1.3f);
        assertTrue(stream.getX()<=home.left+.5f && stream.getX()+home.width()*scale>=home.right-.5f);
        assertTrue(stream.getY()<=home.top+.5f && stream.getY()+home.height()*scale>=home.bottom-.5f);
        // Beside the picture's own place, but on the zoomed video.
        float x=Math.max(1,stream.getX()+20),y=home.centerY();
        assertTrue(x<home.left);
        tap(x,y);
        assertEquals((x-stream.getX())/scale/home.width(),at[0],.002f);
        assertEquals((y-stream.getY())/scale/home.height(),at[1],.002f);
        set("isPanZoomMode",true);
        pinch(home.centerX(),home.centerY(),400,60);
        assertEquals(1,stream.getScaleX(),0);
        assertEquals(home.left,stream.getX(),.01f);assertEquals(home.top,stream.getY(),.01f);
        // Back to automatic leaves nothing behind.
        place=null;show(2184,1968,false);
        assertEquals(1,stream.getScaleX(),0);assertEquals(0,stream.getTranslationX(),0);assertEquals(0,stream.getTranslationY(),0);
        assertEquals(screen(false).automatic,picture());
    }

    @Test public void theKeyboardMovesTheScreenWithoutMovingTheClicksOrThePlace(){
        place=new ArrowPicture(.5,1,.5,1);
        show(2184,1968,false);pad.hide();
        Rect p=picture();
        // Android lifts the whole window for the keyboard. Its views keep their places and events arrive in them.
        FrameLayout window=new FrameLayout(game);window.addView(root,new FrameLayout.LayoutParams(-1,-1));
        window.layout(0,0,2184,1968);measure(2184,1968);
        for(int lift:new int[]{0,700,0}){
            window.scrollTo(0,lift);
            wait(1000);sent.clear();
            float x=p.left+p.width()*.3f,y=p.bottom-20;
            for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
                time+=10;
                MotionEvent e=MotionEvent.obtain(time,time,action,x,y-lift,0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                window.dispatchTouchEvent(e);e.recycle();
            }
            wait(200);
            assertEquals("[move, down1, up1]",sent.toString());
            assertEquals(.3f,at[0],.002f);assertEquals((p.height()-20f)/p.height(),at[1],.002f);
            assertEquals(p,picture());
        }
        // Some windows shrink instead. The place is the same share of what is left, and comes back exactly.
        window.removeView(root);
        for(int i=0;i<5;i++){
            measure(2184,1100);idle();measure(2184,1100);
            Rect small=picture();
            assertEquals(1100,small.bottom);assertEquals(screen(false).picture(place),small);
            tap(small.left+small.width()*.3f,small.bottom-20);
            assertEquals(.3f,at[0],.002f);
            measure(2184,1968);idle();measure(2184,1968);
            assertEquals(p,picture());
        }
        assertTrue(ArrowPicture.loadAll(new ArrowProfiles(game).front(new ArrowProfiles(game).active(),false)).isEmpty());
    }

    @Test public void hidingTheGamepadAndPictureInPictureChooseTheRightPicture(){
        set("arrowPlayLayout",layout);set("displayWidth",1920);set("displayHeight",1080);
        for(boolean handheld:new boolean[]{false,true}){
            new ArrowToolbarSettings(game).setXboxPreset(handheld);
            ArrowProfiles profiles=new ArrowProfiles(game);
            measure(2184,1968);
            String key=screen(handheld).key;
            ArrowPicture saved=new ArrowPicture(.2,.1,.4,1);
            profiles.front(profiles.active(),handheld).edit().putString("picture_"+key,saved.text()).commit();
            Rect there=screen(handheld).picture(saved),full=screen(false).automatic;
            for(int round=0;round<2;round++){
                assertEquals(there,after(true,false));
                assertEquals(handheld?full:there,after(false,false));
                assertEquals(full,after(true,true));
            }
            assertEquals(there,after(true,false));
            assertEquals(1,stream.getScaleX(),0);
        }
    }
    private Rect after(boolean gamepad,boolean hidden){
        prefs.onscreenController=gamepad;set("isHidingOverlays",hidden);
        ReflectionHelpers.callInstanceMethod(game,"updateArrowLayout");
        measure(2184,1968);idle();measure(2184,1968);
        return picture();
    }
    /** Android ends the app when a small window's shape is outside its own limits, so a stretched picture must not decide it. */
    @Test @Config(sdk={33,35}) public void aStretchedPictureStaysWithinAndroidsLimitsForTheSmallWindow(){
        android.content.res.Resources system=android.content.res.Resources.getSystem();
        float min=system.getFloat(system.getIdentifier("config_pictureInPictureMinAspectRatio","dimen","android"));
        float max=system.getFloat(system.getIdentifier("config_pictureInPictureMaxAspectRatio","dimen","android"));
        assertTrue(min>0 && max>2);
        prefs.videoScaleMode=PreferenceConfiguration.ScaleMode.FIT;
        // Across the top, down the side, and one that Android takes as it is.
        double[][] pictures={{1,3},{.3,.1},{1,1}};
        float[] shapes=new float[3];
        for(int i=0;i<3;i++){
            place=new ArrowPicture(.5,0,pictures[i][0],pictures[i][1]);
            show(2184,1968,false);
            shapes[i]=stream.getWidth()/(float)stream.getHeight();
            android.app.PictureInPictureParams small=ReflectionHelpers.callInstanceMethod(game,"getPictureInPictureParams",
                    ReflectionHelpers.ClassParameter.from(boolean.class,true));
            float asked=small.getAspectRatio().floatValue();
            assertTrue(asked+" for "+shapes[i],Float.compare(min,asked)<=0 && Float.compare(asked,max)<=0);
            if(i==2)assertEquals(shapes[i],asked,0);
        }
        assertTrue(shapes[0]>max && shapes[1]<min);
    }
    @Test public void cancelledMouseDragReleasesEvenWhenAndroidKeepsButtonBits(){
        place=new ArrowPicture(.5,.5,.5,1);
        show(2184,1968,false);pad.hide();
        Rect p=picture();
        int mouse=MotionEvent.TOOL_TYPE_MOUSE,left=MotionEvent.BUTTON_PRIMARY;
        float[] in=f(0,p.centerX(),p.centerY()),out=f(0,p.left-20,p.centerY());
        send(MotionEvent.ACTION_DOWN,0,mouse,left,in);
        send(MotionEvent.ACTION_CANCEL,0,mouse,left,out);
        assertAt(.5f,.5f); // No cursor jump to the cancellation coordinates.
        assertEquals(sent.toString(),1,java.util.Collections.frequency(sent,"up1"));
        send(MotionEvent.ACTION_DOWN,0,mouse,left,in);
        send(MotionEvent.ACTION_UP,0,mouse,0,in);
        assertEquals(2,java.util.Collections.frequency(sent,"down1"));
        assertEquals(2,java.util.Collections.frequency(sent,"up1"));
        sent.clear();
        send(MotionEvent.ACTION_DOWN,0,mouse,left,out);
        send(MotionEvent.ACTION_CANCEL,0,mouse,left,in);
        assertFalse(sent.contains("down1") || sent.contains("up1"));
    }

    /** Adds custom buttons to the current layout. Boxes are in dp of the 2184 × 1968 panel. */
    private void custom(ArrowCoverLayout.Mode mode,String chord,float[]... centers){
        ArrowBoard b=new ArrowBoard(game,false,2184,1968,2);
        for(float[] at:centers){
            ArrowBoard.Item i=b.newButton();
            i.behavior=mode;i.box=ArrowSnap.fit(at[0],at[1],60,60,b.w,b.h);
            if(chord!=null)i.shortcut=new ArrowShortcut(chord,chord);
            b.applyButton(b.count(),i);
        }
        assertNull(b.save());
    }
    private final List<String> typed=new ArrayList<>();
    /** Custom buttons only answer when they are really on screen. */
    private void keys(){
        if(root.getParent()==null){
            FrameLayout window=new FrameLayout(game);
            window.addView(root,new FrameLayout.LayoutParams(2184,1968));
            Robolectric.buildActivity(android.app.Activity.class).setup().visible().get().setContentView(window);idle();
        }
        pad.setKeySender(new ArrowKeySender((key,direction,modifiers)->typed.add(key+(direction==3?"down":"up"))));
    }
    private float[] button(int finger,int n){return middle(finger,layout.controls().findViewWithTag("custom."+n));}

    @Test public void twoButtonsWithOneBindingLetGoSeparately(){
        for(String chord:new String[]{null,"Shift"}){
            new ArrowProfiles(game).front(new ArrowProfiles(game).active(),false).edit().clear().commit();
            custom(ArrowCoverLayout.Mode.HOLD,chord,new float[]{500,250},new float[]{600,250});
            keys();show(2184,1968,false);
            float[] one=button(0,0),two=button(1,1),builtIn=middle(2,control(6));
            finger(MotionEvent.ACTION_DOWN,0,one);
            finger(MotionEvent.ACTION_POINTER_DOWN,1,one,two);
            finger(MotionEvent.ACTION_POINTER_DOWN,2,one,two,builtIn);
            assertEquals(java.util.Arrays.toString(one)+java.util.Arrays.toString(two)+java.util.Arrays.toString(builtIn)+pad.held(),3,pad.held().size());
            finger(MotionEvent.ACTION_POINTER_UP,0,one,two,builtIn);
            assertEquals(2,pad.held().size());
            finger(MotionEvent.ACTION_POINTER_UP,1,two,builtIn);
            assertTrue(pad.held().contains(chord==null?"A":chord));
            finger(MotionEvent.ACTION_UP,0,two);
            assertEquals("[]",pad.held().toString());
            if(chord!=null)assertEquals("one press and one release","[160down, 160up]",typed.toString());
        }
    }

    @Test public void theEmptyCornerOfARoundButtonNeverHoldsAnotherControl(){
        custom(ArrowCoverLayout.Mode.HOLD,null,new float[]{500,250});
        keys();show(2184,1968,false);
        View round=layout.controls().findViewWithTag("custom.0");
        float[] a=middle(0,control(6)),corner=f(1,layout.controls().getLeft()+round.getLeft()+4,layout.controls().getTop()+round.getTop()+4);
        finger(MotionEvent.ACTION_DOWN,0,a);
        assertEquals("[A]",pad.held().toString());
        finger(MotionEvent.ACTION_POINTER_DOWN,1,a,corner);
        assertEquals("[A]",pad.held().toString());
        finger(MotionEvent.ACTION_POINTER_UP,0,a,corner);
        assertEquals("A is still held after its finger lifted","[]",pad.held().toString());
        finger(MotionEvent.ACTION_UP,0,corner);
    }
}
