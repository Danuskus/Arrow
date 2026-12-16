package com.limelight;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import com.limelight.binding.input.GameInputDevice;
import com.limelight.ui.*;
import java.io.FileOutputStream;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w860dp-h780dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class GameMenuTest {
    private Activity ui;
    private Game game;
    private GameMenu menu;
    private Dialog dialog;
    private View root;
    private final Set<String> toggles=new HashSet<>();
    private ArrowToolbarSettings bar;
    @Before public void setup() {
        ui=Robolectric.buildActivity(Activity.class).setup().visible().get();
        game=mock(Game.class);
        when(game.streamReady()).thenReturn(true);
        when(game.displayModeAllowed(anyInt())).thenReturn(true);
        when(game.menuState(anyString())).thenAnswer(i->toggles.contains(i.getArgument(0,String.class)));
        doAnswer(i->{String key=i.getArgument(0,String.class); if(!toggles.remove(key))toggles.add(key);return null;})
                .when(game).menuAction(anyString());
        bar=new ArrowToolbarSettings(ui);
        menu=new GameMenu(game,ui);
    }
    @After public void close(){menu.hideMenu();ui.finish();}
    private void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    private void open(){open(null);}
    private void open(GameInputDevice device){
        menu.showMenu(device);idle();
        dialog=ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());
        root=dialog.getWindow().getDecorView().findViewWithTag("menu.root");
        layout(root,860,780);idle();
    }
    private void layout(View v,int w,int h){
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    private View find(String tag){
        View v=root.findViewWithTag(tag);
        assertNotNull(tag,v);return v;
    }
    private void tap(String id){View v=find(id);assertTrue(id,v.isClickable());v.performClick();idle();}
    private void send(int key){
        dialog.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));
        dialog.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));idle();
    }
    private void snap(View v,String name) throws Exception {
        Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(0xff120d12);v.draw(c);
        try(FileOutputStream stream=new FileOutputStream("build/"+name+".png")){
            b.compress(Bitmap.CompressFormat.PNG,100,stream);
        }
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void splitPreservesVideoAndResizesWithController() throws Exception {
        FrameLayout screen=new FrameLayout(ui);
        View lower=new View(ui);screen.addView(lower,new FrameLayout.LayoutParams(860,390,Gravity.BOTTOM));
        ui.setContentView(screen);idle();
        when(game.menuLowerPanel()).thenReturn(lower);
        toggles.add("gamepad");toggles.add("cover");bar.setXboxPreset(true);bar.setVisible("gamepad",true);
        open();
        View panel=find("menu.panel");
        assertEquals(860,panel.getWidth());
        assertEquals(390,panel.getHeight());
        assertEquals(0,dialog.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        assertEquals(R.style.ArrowInstant,dialog.getWindow().getAttributes().windowAnimations);
        snap(panel,"arrow-handheld-menu");
        lower.getLayoutParams().height=305;lower.requestLayout();idle();
        assertEquals(305,panel.getHeight());
        when(game.menuLowerPanel()).thenReturn(null);menu.refresh();idle();
        assertEquals(392,panel.getWidth());
        assertEquals(780,panel.getHeight());
        tap("tab.display");idle();
        snap(panel,"arrow-side-menu");
    }
    @Test public void liveSwitchPinAndBackKeepStreamOpen(){
        open();
        verify(game).pauseArrowEditing(true);
        tap("tab.display");tap("switch.performance");
        assertTrue(((Switch)find("switch.performance")).isChecked());
        assertTrue(menu.isMenuOpen());assertFalse(bar.visible("performance"));
        tap("pin.performance");assertTrue(bar.visible("performance"));
        verify(game,times(1)).menuAction("performance");
        verify(game).updateToolbar();
        tap("row.monitors");
        assertNotNull(find("row.monitor12"));
        tap("pin.monitor2");assertTrue(bar.visible("monitor2"));assertTrue(bar.shortcuts().isEmpty());
        verify(game,never()).sendKeys(any());
        send(KeyEvent.KEYCODE_BACK);
        assertNotNull(find("row.monitors"));assertTrue(menu.isMenuOpen());
        send(KeyEvent.KEYCODE_BUTTON_B);assertFalse(menu.isMenuOpen());
        verify(game).pauseArrowEditing(false);
        open();assertTrue(find("tab.display").isSelected());
        tap("row.monitors");tap("row.monitor2");
        verify(game).sendKeys(new short[]{162,164,160,113});
        assertFalse(menu.isMenuOpen());
    }
    @Test public void gamepadButtonsNavigateAndOnlyExecuteSelectedRow() {
        GameInputDevice input=mock(GameInputDevice.class);
        open(input);
        find("row.controller_mouse").requestFocusFromTouch();
        send(KeyEvent.KEYCODE_BUTTON_A);
        verify(input).toggleMouseEmulation();
        send(KeyEvent.KEYCODE_BUTTON_R1);
        assertTrue(find("tab.typing").isSelected());
        send(KeyEvent.KEYCODE_BUTTON_L1);
        assertTrue(find("tab.controls").isSelected());
        tap("row.mouse");tap("row.mode3");verify(game).setMouseModeIndex(3);
        assertNotNull(find("row.mouse"));
        tap("resume");assertFalse(menu.isMenuOpen());
    }
    @Test public void duplicateHostLabelsAreDispatchedByIndexAndNullIsSafe(){
        when(game.getServerCmds()).thenReturn(null);
        open();tap("tab.session");tap("row.commands");
        assertTrue(menu.isMenuOpen());verify(game,never()).sendExecServerCmd(anyInt());
        when(game.getServerCmds()).thenReturn(new ArrayList<>(Arrays.asList("Same","Same")));
        menu.refresh();idle();tap("row.host1");verify(game).sendExecServerCmd(1);
        verify(game,never()).sendExecServerCmd(0);
    }
    @Test public void blockedPanZoomAndExitActionsCannotBePinned(){
        when(game.menuBlockReason("zoom")).thenReturn(R.string.ar_blocked);
        open();tap("tab.display");
        assertFalse(find("row.zoom").isEnabled());
        assertFalse(find("switch.zoom").isEnabled());
        assertTrue(find("row.zoom").getContentDescription().toString().contains("Hide the gamepad"));
        assertNull(root.findViewWithTag("pin.quit")); assertNull(root.findViewWithTag("pin.disconnect"));
        tap("quit");verify(game).quit();verify(game,never()).disconnect();
    }
    @Test public void sameNamedShortcutsSendDifferentKeysAndBrokenImportsDoNotHideOtherRows(){
        ui.getSharedPreferences(GameMenu.PREF_NAME,0).edit().putString(GameMenu.KEY_NAME,
             "{data:[{name:'Bad',keys:['VK_NONEXISTENT']},{name:'Esc',keys:['0x42']}]}").apply();
        bar.save(Arrays.asList(new ArrowShortcut("Esc","A")));
        open();tap("tab.typing");tap("row.shortcuts");tap("row.import.1");
        verify(game).sendKeys(new short[]{66});
        open();tap("row.shortcuts");tap("row.slot0");
        verify(game).sendKeys(new short[]{65});
        open();tap("row.shortcuts");tap("row.key.Win+Alt+B");
        verify(game).sendKeys(new short[]{91,164,66});
    }
    @Test public void actionsRemainAccessibleInSmallWindowsAndOutsideTapResumes(){
        open();
        // Keep the dialog at the compact size through the requested Android layout pass.
        dialog.getWindow().setLayout(310,285);
        idle();
        assertEquals(310,root.getWidth());
        assertEquals(310,find("menu.panel").getWidth());
        assertTrue(find("quit").getContentDescription().length()>0);
        assertTrue(find("row.gamepad").getHeight()>0);
        tap("menu.root");
        assertFalse(menu.isMenuOpen());verify(game,never()).disconnect();verify(game,never()).quit();
    }
    @Test public void controllerDpadMovesFocusBetweenTabs(){
        open();find("tab.controls").requestFocusFromTouch();
        send(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertTrue(find("tab.typing").isFocused());
        send(KeyEvent.KEYCODE_BUTTON_A);
        assertTrue(find("tab.typing").isSelected());
    }
    @Test public void externalDisplayKeepsSupportedInputsWithoutPhoneOnlyControls(){
        when(game.isOnExternalDisplay()).thenReturn(true);
        open();
        assertNull(root.findViewWithTag("row.gamepad"));
        assertNull(root.findViewWithTag("row.cover"));
        assertNull(root.findViewWithTag("pin.sensitivity"));
        tap("tab.display");assertNull(root.findViewWithTag("row.rotate"));
        assertNotNull(find("row.performance"));
    }

    @Test public void tappingMonitorHotSwitchCyclesButOpeningPickerDoesNotSend(){
        menu.perform("monitors");idle();
        verify(game,never()).sendKeys(any());
        menu.hideMenu();
        menu.perform("cycle");menu.perform("cycle");menu.perform("monitor1");
        org.mockito.InOrder order=inOrder(game);
        order.verify(game).sendKeys(new short[]{162,164,160,113});
        order.verify(game,times(2)).sendKeys(new short[]{162,164,160,112});
        assertEquals(2,menu.nextMonitor());
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void monitorCycleConfigurationDoesNotExecuteACommand()throws Exception{
        open();tap("tab.display");tap("row.monitors");idle();
        snap(find("menu.panel"),"arrow-monitors");
        tap("row.cycle_options");
        android.app.AlertDialog picker=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        ListView choices=picker.getListView();
        choices.performItemClick(null,0,0);
        assertFalse(picker.getButton(-1).isEnabled());
        choices.performItemClick(null,2,2);
        assertTrue(picker.getButton(-1).isEnabled());
        picker.getButton(-1).performClick();idle();
        verify(game,never()).sendKeys(any());
        assertTrue(menu.isMenuOpen());assertEquals(2,menu.nextMonitor());
        tap("row.monitor2");assertEquals(3,menu.nextMonitor());
    }
    @Test public void keyboardEditorCreatesUnpinnedAndSupportsLaterEdits(){
        open();tap("tab.typing");tap("row.shortcuts");tap("row.add");
        android.app.AlertDialog editor=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        List<EditText> fields=new ArrayList<>();
        fields(editor.findViewById(android.R.id.content),fields);
        fields.get(0).setText("Sprint");fields.get(1).setText("Shift");
        editor.getButton(-1).performClick();idle();
        assertEquals("Sprint",bar.shortcuts().get(0).label);
        assertFalse(bar.visible("slot0"));
        tap("edit.slot0");editor=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        fields.clear();fields(editor.findViewById(android.R.id.content),fields);
        fields.get(0).setText("Run");editor.getButton(-1).performClick();idle();
        assertEquals("Run",bar.shortcuts().get(0).label);tap("pin.slot0");
        assertTrue(bar.visible("slot0"));verify(game,never()).sendKeys(any());
    }
    private void fields(View v,List<EditText> list){
        if(v instanceof EditText)list.add((EditText)v);
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)
            fields(((ViewGroup)v).getChildAt(i),list);
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void narrowWindowDistinguishesDisconnectFromQuit() throws Exception {
        open();
        checkSessionActions(320,"arrow-stream-narrow");
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void largerTypeKeepsSessionActionNames() throws Exception {
        org.robolectric.RuntimeEnvironment.setFontScale(1.45f);
        open();
        checkSessionActions(300,"arrow-stream-large-text");
    }

    private void checkSessionActions(int width,String name) throws Exception {
        dialog.getWindow().setLayout(width,568);idle();
        assertEquals(width,find("menu.panel").getWidth());
        View panel=find("menu.panel");
        snap(panel,name);
        for(String target:new String[]{"resume","disconnect","quit"}) {
            ViewGroup button=(ViewGroup)find(target);
            TextView text=(TextView)button.getChildAt(1);
            assertTrue("Visible action name for "+target,text.isShown());
            assertEquals(0,text.getLayout().getEllipsisCount(0));
        }
    }
}
