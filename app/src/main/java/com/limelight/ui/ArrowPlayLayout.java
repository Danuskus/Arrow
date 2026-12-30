package com.limelight.ui;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Resizes the existing video surface in place, keeping controller touches in their own panel. */
public final class ArrowPlayLayout {
    private final FrameLayout root, controls;
    private final StreamView stream;
    private final View background;
    private final FrameLayout.LayoutParams originalStream, originalBackground;
    private boolean active;
    private final Runnable refreshPanel;
    private int videoPercent=50;

    private final View.OnLayoutChangeListener rootListener=(v,l,t,r,b,ol,ot,or,ob)->apply();
    public ArrowPlayLayout(FrameLayout root,StreamView stream,View background,Runnable panelResized) {
        this.root=root;this.stream=stream;this.background=background;
        originalStream=new FrameLayout.LayoutParams((FrameLayout.LayoutParams)stream.getLayoutParams());
        originalBackground=new FrameLayout.LayoutParams((FrameLayout.LayoutParams)background.getLayoutParams());
        controls=new FrameLayout(root.getContext());
        refreshPanel=()->{
            if(controls.getWidth()>0 && controls.getHeight()>0) {
                panelResized.run();
                controls.requestLayout();
                controls.invalidate();
            }
        };
        controls.setMotionEventSplittingEnabled(true);
        root.addView(controls,root.indexOfChild(stream)+1,new FrameLayout.LayoutParams(-1,-1));
        controls.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            // Replacing children inside a layout pass can leave them unmeasured.
            if(r-l!=or-ol || b-t!=ob-ot) {
                controls.removeCallbacks(refreshPanel);
                controls.post(refreshPanel);
            }
        });
        root.addOnLayoutChangeListener(rootListener);
        // Insets can change while the window keeps its size.
        ViewCompat.setOnApplyWindowInsetsListener(controls,(v,insets)->{v.post(this::apply);return insets;});
    }
    public FrameLayout controls() {return controls;}
    public boolean active() {return active;}
    public void set(boolean active,int videoPercent,double aspect) {
        boolean leaving=this.active&&!active;
        this.active=active;this.videoPercent=Math.max(40,Math.min(65,videoPercent));
        controls.setClickable(active);controls.setBackgroundColor(active?Color.BLACK:Color.TRANSPARENT);
        stream.setViewportAspectRatio(active?aspect:0);
        if(leaving) {
            stream.setLayoutParams(new FrameLayout.LayoutParams(originalStream));
            background.setLayoutParams(new FrameLayout.LayoutParams(originalBackground));
            resetTransform();
        }
        apply();
    }
    private static void place(View view,int width,int height,int top,int left,int gravity) {
        FrameLayout.LayoutParams old=(FrameLayout.LayoutParams)view.getLayoutParams();
        if(old.width==width&&old.height==height&&old.topMargin==top&&old.leftMargin==left&&old.gravity==gravity) return;
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(width,height,gravity);p.topMargin=top;p.leftMargin=left;
        view.setLayoutParams(p);
    }
    /** Space left by the system. A full-screen stream hides the bars, so only a split window counts them. */
    private static Insets insets(View root) {
        WindowInsetsCompat window=ViewCompat.getRootWindowInsets(root);
        if(window==null)return Insets.NONE;
        int types=WindowInsetsCompat.Type.displayCutout();
        if(windowed(root.getContext()))types|=WindowInsetsCompat.Type.systemBars();
        return window.getInsets(types);
    }
    private static boolean windowed(Context context) {
        if(Build.VERSION.SDK_INT<Build.VERSION_CODES.N)return false;
        while(context instanceof ContextWrapper) {
            if(context instanceof Activity)return ((Activity)context).isInMultiWindowMode();
            context=((ContextWrapper)context).getBaseContext();
        }
        return false;
    }
    /** The panel play gives its controls. The editor asks here too, whether or not the gamepad is showing. */
    public static Point controlsSize(View root,boolean split,int videoPercent) {
        if(!split)return new Point(root.getWidth(),root.getHeight());
        Rect area=usable(root);
        return new Point(area.width(),area.height()-videoHeight(area,videoPercent));
    }
    private static Rect usable(View root) {
        Insets in=insets(root);
        int left=in.left,top=in.top;
        return new Rect(left,top,left+Math.max(1,root.getWidth()-left-in.right),top+Math.max(2,root.getHeight()-top-in.bottom));
    }
    private static int videoHeight(Rect area,int percent) {return Math.max(1,area.height()*percent/100);}
    public void apply() {
        if(!active) {place(controls,-1,-1,0,0,Gravity.TOP|Gravity.LEFT);return;}
        if(root.getWidth()==0||root.getHeight()==0) return;
        Rect area=usable(root);
        int w=area.width(),video=videoHeight(area,videoPercent);
        // The picture can be narrower than its area. Center it there, not on a screen with a side camera.
        place(stream,w,video,area.top,area.centerX()-root.getWidth()/2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        place(background,w,video,area.top,area.left,Gravity.TOP|Gravity.LEFT);
        place(controls,w,area.height()-video,area.top+video,area.left,Gravity.TOP|Gravity.LEFT);
        resetTransform();
    }
    public void resetTransform() {
        stream.setScaleX(1);stream.setScaleY(1);stream.setTranslationX(0);stream.setTranslationY(0);
    }
    public void close() {ViewCompat.setOnApplyWindowInsetsListener(controls,null);controls.removeCallbacks(refreshPanel);root.removeOnLayoutChangeListener(rootListener);}
}
