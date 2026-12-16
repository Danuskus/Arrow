package com.limelight.ui;

import android.graphics.Color;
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
    public void apply() {
        if(!active) {place(controls,-1,-1,0,0,Gravity.TOP|Gravity.LEFT);return;}
        if(root.getWidth()==0||root.getHeight()==0) return;
        WindowInsetsCompat wi=ViewCompat.getRootWindowInsets(root);
        Insets insets=wi==null?Insets.NONE:wi.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
        int w=Math.max(1,root.getWidth()-insets.left-insets.right);
        int h=Math.max(2,root.getHeight()-insets.top-insets.bottom);
        int video=Math.max(1,h*videoPercent/100);
        place(stream,w,video,insets.top,0,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        place(background,w,video,insets.top,insets.left,Gravity.TOP|Gravity.LEFT);
        place(controls,w,h-video,insets.top+video,insets.left,Gravity.TOP|Gravity.LEFT);
        resetTransform();
    }
    public void resetTransform() {
        stream.setScaleX(1);stream.setScaleY(1);stream.setTranslationX(0);stream.setTranslationY(0);
    }
    public void close() {controls.removeCallbacks(refreshPanel);root.removeOnLayoutChangeListener(rootListener);}
}
