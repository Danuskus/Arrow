package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import org.robolectric.shadows.ShadowAlertDialog;
import android.app.Application;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.limelight.binding.input.ArrowControllerOverlay.Key;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;
import java.io.FileOutputStream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=Application.class,qualifiers="w820dp-h680dp-land-mdpi",
        shadows={com.limelight.shadows.ShadowMoonBridge.class})
public class ArrowEditingTest {
    private Activity activity;
    private FrameLayout panel;
    private VirtualController controller;
    private Button gear;

    @Before public void init() {
        activity = Robolectric.buildActivity(Activity.class).setup().visible().get();
        ArrowToolbarSettings settings = new ArrowToolbarSettings(activity);
        settings.prefs.edit().clear().commit();
        settings.setXboxPreset(true);
        panel = new FrameLayout(activity);
        layout(panel,1000,600);
        controller = new VirtualController(null,panel,activity);
        controller.refreshLayout();
        layout(panel,1000,600);
        for (int i=0;i<panel.getChildCount();i++) if(panel.getChildAt(i) instanceof Button) gear = (Button)panel.getChildAt(i);
    }

    @After public void close() {activity.finish();}
    private void layout(View v,int w,int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    private void touch(View v,int action,float x,float y) {
        MotionEvent event = MotionEvent.obtain(1,10,action,x,y,0);
        try {v.dispatchTouchEvent(event);} finally {event.recycle();}
    }
    private void tap(View v,float x,float y) {touch(v,0,x,y);touch(v,1,x,y);}
    private void snapshot(View v,String name) throws Exception {
        Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.drawColor(0xff000000);v.draw(c);
        try(FileOutputStream stream=new FileOutputStream("build/"+name+".png")){
            b.compress(Bitmap.CompressFormat.PNG,100,stream);
        }
    }

    @Test public void foldingWhileEditingPreservesUndoAndCancelsOnlyTheUnfinishedDrag() {
        for(boolean rear : new boolean[]{false,true}) {
            ArrowLayoutEditor editor=open(rear);
            ArrowBoard board=editor.board;
            View root=editor.dialog.findViewById(android.R.id.content);
            layout(root,860,780);
            int id=rear?0:3;
            board.setMode(ArrowBoard.Mode.MOVE);
            RectF original=new RectF(board.item(id).box);
            board.select(id); board.begin(id); board.drag(42,32); board.end(false);
            RectF moved=new RectF(board.item(id).box);
            assertFalse(original.equals(moved));
            assertTrue(board.dirty());
            ArrowEditorCanvas canvas=editor.canvas;
            float scale=Math.min((canvas.getWidth()-12)/board.w,(canvas.getHeight()-12)/board.h);
            float x=canvas.getWidth()/2f+(moved.centerX()-board.w/2f)*scale;
            float y=canvas.getHeight()/2f+(moved.centerY()-board.h/2f)*scale;
            touch(canvas,MotionEvent.ACTION_DOWN,x,y);
            touch(canvas,MotionEvent.ACTION_MOVE,x-35,y-25);
            assertFalse(moved.equals(board.item(id).box));
            layout(root,360,710);
            touch(canvas,MotionEvent.ACTION_UP,x-35,y-25);
            assertEquals(moved,board.item(id).box);
            layout(root,800,370);
            layout(root,860,780);
            assertEquals(moved,board.item(id).box);
            board.undo();
            assertEquals(original,board.item(id).box);
            assertFalse(board.dirty());
            editor.dismiss();
        }
    }

    @Test public void groupDragClampsToBoardAndLockedRoundUsesShorterSide() {
        ArrowBoard b=new ArrowBoard(activity,false,1000,600,1);
        b.select(3);b.toggle(4);
        b.begin(3);b.drag(1200,-900);b.end(false);
        assertEquals(1000,b.bounds(b.state).right,.01);
        assertEquals(0,b.bounds(b.state).top,.01);
        b.undo();
        b.setMode(ArrowBoard.Mode.RESIZE);
        b.tap(3);b.tap(11);
        assertEquals(60,b.item(3).box.width(),.01);
        assertEquals(60,b.item(3).box.height(),.01);
    }

    private ArrowLayoutEditor open(boolean rear) {
        ArrowLayoutEditor edit=new ArrowLayoutEditor(activity,rear,rear?360:1000,rear?680:600,1f,()->{});
        edit.show(()->{});
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        return edit;
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void exactMatchRoundLockAndSaveOnRealXboxButtons() throws Exception {
        ArrowLayoutEditor[] editor=new ArrowLayoutEditor[1];
        controller.setEditor(()->editor[0]=open(false));
        gear.performClick();
        ArrowLayoutEditor edit=editor[0];
        assertTrue(edit.dialog.isShowing());
        assertEquals(0,controller.getControllerInputContext().inputMap);
        View root=edit.dialog.findViewById(android.R.id.content);
        layout(root,860,780);
        find(root,"Resize").performClick();
        ArrowBoard b=edit.board;
        b.begin(3);b.drag(28,1);b.end(false);
        assertEquals(108,b.item(3).box.width(),.01);
        assertEquals(108,b.item(3).box.height(),.01);
        b.tap(4);b.tap(3);
        assertEquals(108,b.item(4).box.width(),.01);
        b.undo();b.undo();
        find(root,"Select").performClick();
        for(String label:new String[]{"A","B","X","Y"})find(root,label).performClick();
        assertEquals(4,b.selection.size());
        layout(root,860,780);
        snapshot(root,"arrow-size-preview");
        b.redo();b.redo();
        find(root,"Save").performClick();
        assertTrue(edit.committed());
        controller.refreshLayout();layout(panel,1000,600);
        assertEquals(108,controller.getElements().get(4).getWidth());
        assertEquals(17,panel.getChildCount());
    }

    @Test public void dragMultipleThroughPreviewWithoutSendingInput(){
        ArrowLayoutEditor edit=open(false);
        ArrowBoard b=edit.board;
        View canvas=edit.canvas;
        layout(canvas,1012,612);
        b.setMode(ArrowBoard.Mode.SELECT);
        tap(canvas,856,288);tap(canvas,936,208);
        assertEquals(2,b.selection.size());
        b.setMode(ArrowBoard.Mode.MOVE);
        touch(canvas,0,856,288);
        touch(canvas,2,850,330);
        touch(canvas,2,850,348);
        touch(canvas,1,850,348);
        assertEquals(1,b.undo.size());
        assertEquals(80,b.item(4).box.left-b.item(3).box.left,.01);
        assertTrue(b.item(3).box.top>290);
        assertEquals(0,controller.getControllerInputContext().inputMap);
        b.undo();assertEquals(242,b.item(3).box.top,.01);
        b.redo();assertTrue(b.item(3).box.top>290);
        b.setMode(ArrowBoard.Mode.RESIZE);
        b.begin(4);b.drag(-40,-40);b.end(false);
        assertEquals(60,b.item(3).box.width(),.01);
        assertEquals(60,b.item(4).box.height(),.01);
        assertEquals(60,b.item(4).box.left-b.item(3).box.left,.01);
        edit.dismiss();
    }

    @Test public void freeResizeAndCancellingDragRestoreOriginal() {
        ArrowToolbarSettings settings=new ArrowToolbarSettings(activity);
        settings.setSnap(false);settings.setLockRound(false);
        ArrowLayoutEditor edit=open(false);
        ArrowBoard b=edit.board;
        b.setMode(ArrowBoard.Mode.RESIZE);
        layout(edit.canvas,1012,612);
        touch(edit.canvas,0,856,288);touch(edit.canvas,2,873,293);touch(edit.canvas,1,873,293);
        assertEquals(97,b.item(3).box.width(),.01);assertEquals(85,b.item(3).box.height(),.01);
        touch(edit.canvas,0,856,288);touch(edit.canvas,2,820,260);touch(edit.canvas,3,820,260);
        assertEquals(97,b.item(3).box.width(),.01);assertEquals(85,b.item(3).box.height(),.01);
        assertEquals(1,b.undo.size());
        edit.dismiss();
    }

    @Test public void alignmentGapsMirrorAndBoundedHistory(){
        ArrowBoard b=new ArrowBoard(activity,false,1000,600,1);
        b.setMode(ArrowBoard.Mode.SELECT);
        b.tap(5);b.tap(6);b.tap(4);
        b.item(6).box.offset(12,0);
        b.arrange(ArrowBoard.Tool.ROW);
        assertEquals(b.item(5).box.centerY(),b.item(6).box.centerY(),.01);
        b.arrange(ArrowBoard.Tool.SPACE_X);
        assertEquals(850,b.item(6).box.centerX(),.01);
        b.arrange(ArrowBoard.Tool.FLIP_X);
        assertEquals(930,b.item(5).box.centerX(),.01);
        b.undo();
        assertEquals(770,b.item(5).box.centerX(),.01);
        b.arrange(ArrowBoard.Tool.COLUMN);
        assertEquals(850,b.item(5).box.centerX(),.01);
        assertTrue(b.redo.isEmpty());
        for(int n=0;n<40;n++)b.edit(()->b.item(4).opacity--);
        assertEquals(30,b.undo.size());
        for(int n=0;n<40;n++)b.undo();
        assertEquals(90,b.item(4).opacity);
        assertTrue(b.dirty());
    }

    @Test public void independentGridAndPeerSnapping(){
        ArrowBoard b=new ArrowBoard(activity,false,1000,600,1);
        ArrowGrid g=b.state.grid;
        g.visible=false;g.grid=true;g.spacing=16;g.centers=g.edges=g.sizes=false;
        b.begin(3);b.drag(-5,27);b.end(false);
        assertEquals(800,b.item(3).box.left,.01);assertEquals(272,b.item(3).box.top,.01);
        g.grid=false;g.centers=true;
        b.begin(3);b.drag(12,8);b.end(false);
        assertEquals(850,b.item(3).box.centerX(),.01);
        g.centers=false;g.edges=true;
        b.begin(3);b.drag(2,-36);b.end(false);
        // The bottom edge of View is at 244, two dp closer than the B button.
        assertEquals(b.item(7).box.bottom,b.item(3).box.top,.01);
        assertEquals(244,b.item(3).box.top,.01);
        b.setMode(ArrowBoard.Mode.RESIZE);
        g.edges=false;g.sizes=true;
        b.begin(3);b.drag(14,0);b.end(false);
        assertEquals(94,b.item(3).box.width(),.01);
        b.begin(3);b.drag(-12,0);b.end(false);
        assertEquals(80,b.item(3).box.width(),.01);
        assertNull(b.save());
        ArrowGrid saved=new ArrowBoard(activity,false,1000,600,1).state.grid;
        assertFalse(saved.visible);assertFalse(saved.grid);assertTrue(saved.sizes);assertEquals(16,saved.spacing);
    }

    @Test public void rearGeometrySavesMirrorsAndKeepsRoundAfterRotation() {
        ArrowCoverLayout profile=new ArrowCoverLayout();
        ArrowCoverLayout.Pad p=profile.pads[0];
        p.round=true;
        p.place(new RectF(20,30,120,130),400,700);
        p.key=Key.A;
        profile.pads[2].shortcut=new ArrowShortcut("Map","Shift+Tab");
        profile.haptics=false;
        profile.save(activity);
        ArrowCoverLayout loaded=ArrowCoverLayout.load(activity);
        assertFalse(loaded.haptics);
        assertEquals("Shift+Tab",loaded.pads[2].shortcut.chord);
        assertEquals(Key.A.mask(),loaded.inputMask(5));
        RectF box=loaded.pads[0].box(400,700,true);
        assertEquals(330,box.centerX(),.01);
        assertEquals(80,box.centerY(),.01);
        assertFalse(loaded.pads[0].contains(box,box.left+1,box.top+1));
        assertTrue(loaded.pads[0].contains(box,330,80));
        RectF rotated=loaded.pads[0].box(700,400,true);
        assertEquals(rotated.width(),rotated.height(),.01);
        assertTrue(rotated.right<=700 && rotated.top>=0);
    }

    @Test public void resizeAndCopyInRearPreview() {
        ArrowBoard b=new ArrowBoard(activity,true,400,400,1);
        b.setMode(ArrowBoard.Mode.RESIZE);
        for(int n=0;n<2;n++)b.item(n).round=b.item(n).lock=true;
        b.begin(0);b.drag(-76,-36);b.end(false);
        RectF r=b.item(0).box;
        assertTrue(r.width()<130);
        assertEquals(r.width(),r.height(),.01);
        b.tap(1);b.tap(0);
        assertEquals(r.width(),b.item(1).box.width(),.01);
        assertNull(b.save());
        b.item(1).box.set(r);
        assertNotNull(b.save());
    }

    static View find(View v,String text) {
        if (v instanceof TextView && text.contentEquals(((TextView)v).getText())) return v;
        if (v instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++) {
                View found=find(group.getChildAt(i),text);
                if(found!=null)return found;
            }
        }
        return null;
    }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public void editorCancelDoesNotPersistButSaveCommits() throws Exception {
        for(boolean save:new boolean[]{false,true}) {
            ArrowLayoutEditor edit=open(true);
            View root=edit.dialog.findViewById(android.R.id.content);
            layout(root,860,780);
            if(!save) snapshot(root,"arrow-editor-preview");
            find(root,"Properties").performClick();
            AlertDialog properties=ShadowAlertDialog.getLatestAlertDialog();
            find(properties.findViewById(android.R.id.content),"Round button").performClick();
            properties.getButton(-1).performClick();
            find(root,"Haptics").performClick();
            ShadowAlertDialog.getLatestAlertDialog().getListView().performItemClick(null,0,0);
            find(root,save?"Save":"Cancel").performClick();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            if(!save && edit.dialog.isShowing()){
                ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
                Shadows.shadowOf(Looper.getMainLooper()).idle();
            }
            assertFalse(edit.dialog.isShowing());
            ArrowCoverLayout saved=ArrowCoverLayout.load(activity);
            assertEquals(save,saved.pads[0].round);
            assertEquals(!save,saved.haptics);
        }
    }

    private static android.widget.EditText field(View v,String label) {
        if(v instanceof android.widget.EditText && label.equals(v.getContentDescription()))return (android.widget.EditText)v;
        if(v instanceof ViewGroup)for(int n=0;n<((ViewGroup)v).getChildCount();n++){
            android.widget.EditText found=field(((ViewGroup)v).getChildAt(n),label);
            if(found!=null)return found;
        }
        return null;
    }

    @Test public void precisionAndGroupMatchSurviveReopen(){
        ArrowLayoutEditor edit=open(false);
        View root=edit.dialog.findViewById(android.R.id.content);
        find(root,"A").performClick();
        find(root,"Properties").performClick();
        AlertDialog properties=ShadowAlertDialog.getLatestAlertDialog();
        View p=properties.findViewById(android.R.id.content);
        field(p,"Width").setText("90");
        assertEquals("90",field(p,"Height").getText().toString());
        find(p,"+").performClick();
        assertEquals("91",field(p,"Height").getText().toString());
        field(p,"X").setText("800");field(p,"Y").setText("251");
        field(p,"Opacity %").setText("76");
        properties.getButton(-1).performClick();
        find(root,"Select").performClick();
        for(String label:new String[]{"A","B","Y"})find(root,label).performClick();
        find(root,"Arrange").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getListView().performItemClick(null,0,0);
        find(root,"Save").performClick();
        ArrowBoard board=new ArrowBoard(activity,false,1000,600,1);
        assertEquals(76,board.item(3).opacity);
        assertEquals(800,board.item(3).box.left,.01);
        assertEquals(251,board.item(3).box.top,.01);
        for(int n:new int[]{3,4,6})assertEquals(91,board.item(n).box.width(),.01);
        assertEquals(80,board.item(5).box.width(),.01);
    }
    @Test public void resetUndoAndDiscardOnProfileSwitch(){
        int[] calls={0};
        ArrowLayoutEditor edit=new ArrowLayoutEditor(activity,false,1000,600,1,()->calls[0]++);
        edit.show(()->{});
        View root=edit.dialog.findViewById(android.R.id.content);
        find(root,"Visibility").performClick();
        find(root,"A").performClick();
        assertFalse(edit.board.item(3).visible);
        find(root,"Reset").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(edit.board.item(3).visible);
        find(root,"Undo").performClick();assertFalse(edit.board.item(3).visible);
        find(root,"Profiles").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(-2).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertTrue(edit.dialog.isShowing());assertEquals(0,calls[0]);
        find(root,"Profiles").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1,calls[0]);assertFalse(edit.committed());
        assertTrue(new ArrowBoard(activity,false,1000,600,1).item(3).visible);
    }
    @Test public void visibilityFitAndEightRearInputs(){
        ArrowLayoutEditor edit=open(true);
        View root=edit.dialog.findViewById(android.R.id.content);
        find(root,"Visibility").performClick();
        for(int n=4;n<8;n++)edit.board.tap(n);
        assertNotNull(edit.board.save());
        find(root,"Fit pads").performClick();
        assertNull(edit.board.save());
        ArrowCoverContacts contacts=new ArrowCoverContacts();
        for(int n=0;n<8;n++)contacts.move(10+n,n);
        assertEquals(255,contacts.mask());
        ArrowCoverLayout saved=ArrowCoverLayout.load(activity);
        assertEquals(Key.LB.mask()|Key.RB.mask()|Key.LT.mask()|Key.RT.mask()|Key.A.mask()|Key.B.mask()|Key.X.mask()|Key.Y.mask(),saved.inputMask(255));
        contacts.up(17);assertEquals(127,contacts.mask());
        for(int n=0;n<8;n++){
            RectF r=saved.pads[n].box(360,680,true);
            assertEquals(n%2==0?270:90,r.centerX(),.1f);
            assertEquals(85+170*(n/2),r.centerY(),.1f);
        }
        edit.dismiss();
    }
}
