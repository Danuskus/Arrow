package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import com.limelight.R;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.ui.ArrowCoverLayout.Pad;
import com.limelight.ui.ArrowCoverLayout.Mode;
import java.io.FileOutputStream;
import java.util.Collections;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w860dp-h780dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowButtonEditorTest {
    private Activity a;
    private ArrowToolbarSettings settings;
    @Before public void setup(){
        a=Robolectric.buildActivity(Activity.class).setup().visible().get();
        settings=new ArrowToolbarSettings(a);
        settings.setXboxPreset(true);
    }
    @After public void close(){a.finish();}
    private static void layout(View v,int w,int h){
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    private void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    private void snap(View view,String file)throws Exception{
        Bitmap bitmap=Bitmap.createBitmap(view.getWidth(),view.getHeight(),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(bitmap);c.drawColor(ArrowStyle.BG);view.draw(c);
        try(FileOutputStream stream=new FileOutputStream("build/"+file+".png")){
            bitmap.compress(Bitmap.CompressFormat.PNG,100,stream);
        }
    }
    private View named(View v,String name){
        View target=ArrowEditingTest.find(v,name);
        assertNotNull(name,target);return target;
    }
    private EditText field(View v,int id){
        if(v instanceof EditText && a.getString(id).contentEquals(v.getContentDescription()))return (EditText)v;
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){
            EditText match=field(((ViewGroup)v).getChildAt(i),id);if(match!=null)return match;
        }
        return null;
    }
    private View show(ArrowLayoutEditor editor){
        editor.show(()->{});idle();
        View root=editor.dialog.findViewById(android.R.id.content);
        layout(root,860,780);
        return root;
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void createUsingSavedKeyThenUndoRedoAndCommit()throws Exception{
        settings.save(Collections.singletonList(new ArrowShortcut("Sprint","Shift")));
        ArrowLayoutEditor editor=new ArrowLayoutEditor(a,false,860,390,1,()->{});
        View root=show(editor);int count=editor.board.count();
        root.findViewWithTag("add.button").performClick();idle();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        View body=dialog.findViewById(android.R.id.content);
        named(body,"Keyboard").performClick();
        named(body,"Sprint").performClick();
        named(body,"Square").performClick();named(body,"Hold").performClick();
        idle();snap(body,"arrow-button-settings");
        dialog.getButton(-1).performClick();idle();
        assertEquals(count+1,editor.board.count());
        assertTrue(editor.board.item(count).square);assertEquals(Mode.HOLD,editor.board.item(count).behavior);
        named(root,"Undo").performClick();assertEquals(count,editor.board.count());
        assertEquals(-1,editor.board.first());
        named(root,"Redo").performClick();assertEquals(count+1,editor.board.count());
        editor.board.select(count);named(root,"Move").performClick();idle();layout(root,860,780);
        snap(root,"arrow-buttons-editor");
        named(root,"Save").performClick();idle();
        settings.delete(0);
        Pad custom=ArrowCoverLayout.loadExtras(a,true)[0];
        assertTrue(custom.square);
        assertEquals("Shift",custom.shortcut.chord);assertEquals("Sprint",custom.label());
        assertTrue(editor.committed());
    }
    @Test public void invalidChordDoesNotChangeDraftAndCancelDoesNotLeakEdits(){
        ArrowLayoutEditor editor=new ArrowLayoutEditor(a,false,640,360,1,()->{});
        View root=show(editor);int count=editor.board.count();
        root.findViewWithTag("add.button").performClick();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        View body=dialog.findViewById(android.R.id.content);
        named(body,"Keyboard").performClick();
        EditText code=field(body,R.string.ar_key_example);
        code.setText("Bogus");dialog.getButton(-1).performClick();
        assertTrue(dialog.isShowing());assertNotNull(code.getError());assertEquals(count,editor.board.count());
        code.setText("Ctrl+M");dialog.getButton(-1).performClick();
        assertEquals(count+1,editor.board.count());
        named(root,"Cancel").performClick();idle();
        assertFalse(editor.committed());assertEquals(0,ArrowCoverLayout.loadExtras(a,true).length);
    }
    @Test public void addCoverButtonAndSaveAfterFit(){
        ArrowLayoutEditor editor=new ArrowLayoutEditor(a,true,340,620,1,()->{});
        View root=show(editor);
        root.findViewWithTag("add.button").performClick();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        View body=dialog.findViewById(android.R.id.content);
        named(body,"Keyboard").performClick();
        field(body,R.string.ar_key_example).setText("Tab");
        field(body,R.string.ar_caption).setText("Map");
        named(body,"Toggle").performClick();named(body,"Circle").performClick();
        dialog.getButton(-1).performClick();idle();
        named(root,"Fit pads").performClick();named(root,"Save").performClick();idle();
        assertTrue(editor.committed());
        Pad pad=ArrowCoverLayout.load(a).pads[4];
        assertTrue(pad.round);assertTrue(pad.visible);
        assertEquals("Map",pad.label());assertEquals("Tab",pad.shortcut.chord);
        assertEquals(Mode.TOGGLE,pad.mode());
    }
    @Test public void deleteAndUndoRestoreExactlyTheSelectedSymbol(){
        ArrowBoard board=new ArrowBoard(a,false,860,390,1);
        for(int i=0;i<ArrowCoverLayout.MAX_FRONT;i++){
            ArrowBoard.Item next=board.newButton();assertNotNull(next);
            next.symbol=7;next.caption="Map";next.opacity=48;
            board.applyButton(board.count(),next);
        }
        assertNull(board.newButton());
        int i=board.count()-1;
        board.removeButton(i);assertNotNull(board.newButton());board.undo();
        assertEquals(7,board.item(i).symbol);assertEquals(48,board.item(i).opacity);
        assertNull(board.save());assertEquals(7,ArrowCoverLayout.loadExtras(a,true)[0].symbol);
    }
    @Test public void customGeometryScalesAcrossNarrowScreensTabletAndFoldShapes(){
        for(boolean split:new boolean[]{true,false}){
            settings.setXboxPreset(split);
            ArrowBoard b=new ArrowBoard(a,false,860,390,1);
            ArrowBoard.Item next=b.newButton();
            next.box=new RectF(790,320,840,370);
            b.applyButton(b.count(),next);assertNull(b.save());
            for(int[] size:new int[][]{{320,640},{640,320},{860,780},{2184,1968},{1968,2184},{2560,1600},{1840,2208},{1080,2520}}){
                for(float density:new float[]{1f,2.625f,3f}){
                    int h=split?Math.round(size[1]*.35f):size[1];
                    ArrowBoard resized=new ArrowBoard(a,false,size[0],h,density);
                    ArrowBoard.Item last=resized.item(resized.count()-1);
                    assertTrue(last.custom);assertTrue(last.round);
                    RectF r=last.box;
                    assertTrue(r.left>=-.01 && r.top>=-.01 && r.right<=resized.w+.01 && r.bottom<=resized.h+.01);
                    assertEquals(r.width(),r.height(),.01f);
                    assertTrue(r.width()>0);
                }
            }
        }
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void editorKeepsAddAndSaveReachableOnPhone()throws Exception{
        ArrowLayoutEditor edit=new ArrowLayoutEditor(a,false,640,320,1,()->{});
        View root=show(edit);
        for(int[] size:new int[][]{{320,640},{640,320},{900,380},{860,780},{600,500}}){
            layout(root,size[0],size[1]);
            if(size[0]==640)snap(root,"arrow-phone-editor");
            assertTrue("Canvas height "+edit.canvas.getHeight(),edit.canvas.getHeight()>=100);
            for(View v:new View[]{root.findViewWithTag("add.button"),named(root,"Save"),edit.canvas}){
                android.graphics.Rect r=new android.graphics.Rect(0,0,v.getWidth(),v.getHeight());
                ((ViewGroup)root).offsetDescendantRectToMyCoords(v,r);
                assertTrue(r.toString(),r.left>=0 && r.top>=0 && r.right<=size[0] && r.bottom<=size[1]);
                assertTrue(r.toString(),r.height()>=36 && r.width()>=36);
            }
        }
        edit.dismiss();
    }

    @Test public void cancelProtectsBothLayoutDrafts() {
        for (boolean rear : new boolean[]{false,true}) {
            ArrowLayoutEditor editor=new ArrowLayoutEditor(a,rear,860,390,1,()->{});
            View root=show(editor);
            editor.board.edit(()->editor.board.state.haptics=!editor.board.state.haptics);
            assertTrue(editor.board.dirty());
            named(root,"Cancel").performClick();idle();
            assertTrue("Cancel should ask before losing a layout",editor.dialog.isShowing());
            AlertDialog prompt=ShadowAlertDialog.getLatestAlertDialog();
            assertTrue(prompt.isShowing());
            prompt.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();idle();
            assertTrue(editor.dialog.isShowing());
            assertTrue(editor.board.dirty());
            named(root,"Cancel").performClick();idle();
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();idle();
            assertFalse(editor.dialog.isShowing());
            assertFalse(editor.committed());
        }
    }

    @Test public void backCanKeepAnEditAndCancelAfterUndoNeedsNoPrompt(){
        ArrowLayoutEditor editor=new ArrowLayoutEditor(a,false,860,390,1,()->{});
        View root=show(editor);
        editor.board.edit(()->editor.board.state.haptics=!editor.board.state.haptics);
        editor.dialog.onBackPressed();idle();
        AlertDialog prompt=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(prompt.isShowing());
        prompt.cancel();idle();
        assertTrue(editor.dialog.isShowing());
        editor.board.undo();
        assertFalse(editor.board.dirty());
        named(root,"Cancel").performClick();idle();
        assertFalse(editor.dialog.isShowing());
    }
}
