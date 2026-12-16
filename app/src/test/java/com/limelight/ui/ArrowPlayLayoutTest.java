package com.limelight.ui;
import android.app.Application;
import com.limelight.binding.input.virtual_controller.*;
import android.view.View;
import android.widget.FrameLayout;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(shadows={com.limelight.shadows.ShadowMoonBridge.class},sdk=35,application=Application.class)
public class ArrowPlayLayoutTest {
 @Test public void handheldKeepsVideoAboveControlsAndRestoresFullscreen() {
  Application context=RuntimeEnvironment.getApplication();FrameLayout root=new FrameLayout(context);
  View background=new View(context);root.addView(background,new FrameLayout.LayoutParams(-1,-1));
  StreamView stream=new StreamView(context);root.addView(stream,new FrameLayout.LayoutParams(-1,-1));
  ArrowPlayLayout layout=new ArrowPlayLayout(root,stream,background,()->{});
  root.layout(0,0,1000,900);layout.set(true,50,16.0/9);
  FrameLayout.LayoutParams panel=(FrameLayout.LayoutParams)layout.controls().getLayoutParams();
  assertEquals(450,panel.topMargin);assertEquals(450,panel.height);assertTrue(layout.controls().isClickable());
  stream.measure(View.MeasureSpec.makeMeasureSpec(1000,1073741824),View.MeasureSpec.makeMeasureSpec(450,1073741824));
  assertEquals(800,stream.getMeasuredWidth());assertEquals(450,stream.getMeasuredHeight());
  layout.set(false,50,16.0/9);assertEquals(-1,stream.getLayoutParams().height);assertFalse(layout.controls().isClickable());layout.close();
 }

 @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 @Test public void xboxEditsStaySeparateAndFitAfterResize() throws Exception {
  Application context=RuntimeEnvironment.getApplication();
  ArrowToolbarSettings settings=new ArrowToolbarSettings(context);
  settings.setXboxPreset(true);
  FrameLayout panel=new FrameLayout(context);
  panel.layout(0,0,2184,984);
  VirtualController pad=new VirtualController(null,panel,context);
  pad.refreshLayout();
  assertEquals(16,pad.getElements().size());
  panel.measure(View.MeasureSpec.makeMeasureSpec(2184,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(984,View.MeasureSpec.EXACTLY));
  panel.layout(0,0,2184,984);
  android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(1092,492,android.graphics.Bitmap.Config.ARGB_8888);
  android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);
  canvas.drawColor(android.graphics.Color.BLACK);
  canvas.scale(.5f,.5f);
  panel.draw(canvas);
  try(java.io.FileOutputStream file=new java.io.FileOutputStream("build/xbox-preview.png")){
   bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,file);
  }
  ArrowBoard draft=new ArrowBoard(context,false,2184,984,1);
  draft.item(0).box.offsetTo(200,draft.item(0).box.top);
  draft.item(0).visible=false;
  assertNull(draft.save());
  assertTrue(context.getSharedPreferences("OSC",0).getAll().isEmpty());
  panel.layout(0,0,1092,492);
  pad.refreshLayout();
  assertFalse(pad.getElements().get(0).enabled);
  assertEquals(100,((FrameLayout.LayoutParams)pad.getElements().get(0).getLayoutParams()).leftMargin);
  for(View v:pad.getElements()){
   FrameLayout.LayoutParams box=(FrameLayout.LayoutParams)v.getLayoutParams();
   assertTrue(box.leftMargin>=0 && box.leftMargin+box.width<=1092);
   assertTrue(box.topMargin>=0 && box.topMargin+box.height<=492);
  }
 }

 @Test public void firstActivationBuildsVisibleControlsAfterPanelHasBounds() {
  android.app.Activity activity=org.robolectric.Robolectric.buildActivity(android.app.Activity.class).setup().visible().get();
  FrameLayout root=new FrameLayout(activity);
  activity.setContentView(root);
  View background=new View(activity);root.addView(background,new FrameLayout.LayoutParams(-1,-1));
  StreamView stream=new StreamView(activity);root.addView(stream,new FrameLayout.LayoutParams(-1,-1));
  new ArrowToolbarSettings(activity).setXboxPreset(true);
  VirtualController[] pad=new VirtualController[1];
  ArrowPlayLayout split=new ArrowPlayLayout(root,stream,background,()->{pad[0].refreshLayout();pad[0].show();});
  pad[0]=new VirtualController(null,split.controls(),activity);
  split.set(true,50,16.0/9);
  pad[0].refreshLayout();pad[0].show();
  assertTrue(pad[0].getElements().isEmpty());
  for(int percent:new int[]{50,60,45}) {
   split.set(true,percent,16.0/9);
   org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(150,java.util.concurrent.TimeUnit.MILLISECONDS);
   assertEquals(16,pad[0].getElements().size());
   for(View button:pad[0].getElements()){
    assertTrue(button.isShown());
    assertTrue(button.getHeight()>1 && button.getWidth()>1);
    assertTrue(button.getBottom()<=split.controls().getHeight());
   }
  }
  split.close();activity.finish();
 }
}
