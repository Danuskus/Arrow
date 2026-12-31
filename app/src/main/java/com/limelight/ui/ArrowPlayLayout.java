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
    private final ArrowTouchHost host;
    private Places places;
    private double aspect=1;
    private boolean placed;

    /** Saved picture places. Asked on every layout, because folding changes which one applies. */
    public interface Places {
        /** The place for a screen, or null for automatic. */
        ArrowPicture at(String screen);
        /** Whether the picture now has a place of its own. */
        void placed(boolean placed);
    }

    /** One window as play divides it, in pixels from the window's corner. Never changed after creation. */
    public static final class Screen {
        final int width,height;
        /** What the system leaves free. Places are relative to this. */
        final Rect area;
        /** Where the controls are: below the video in Xbox handheld, everywhere in Classic. */
        final Rect panel;
        /** The picture without a place of its own. */
        final Rect automatic;
        final boolean split;
        final double aspect;
        /** Which saved place applies. */
        final String key;
        Screen(int width,int height,Rect area,Rect panel,Rect automatic,boolean split,double aspect,String key){
            this.width=width;this.height=height;this.area=area;this.panel=panel;this.automatic=automatic;
            this.split=split;this.aspect=aspect;this.key=key;
        }
        public boolean usable(){return panel.width()>=2 && panel.height()>=2;}
        boolean same(Screen o){
            return o!=null && width==o.width && height==o.height && area.equals(o.area) && panel.equals(o.panel)
                    && automatic.equals(o.automatic) && split==o.split && aspect==o.aspect && key.equals(o.key);
        }
        Rect picture(ArrowPicture place){return place==null?automatic:place.place(area,aspect);}
    }
    /**
     * Play and both editors get their screen here.
     *
     * @param aspect the video's shape
     * @param fitted the shape Classic keeps, or 0 when it stretches over the window
     */
    public static Screen screen(View root,boolean split,int percent,double aspect,double fitted,boolean fill,boolean top){
        return screen(root.getContext(),root.getWidth(),root.getHeight(),usable(root),split,percent,aspect,fitted,fill,top);
    }
    /** The same for a window that isn't open. */
    static Screen screen(Context context,int w,int h,Rect area,boolean split,int percent,double aspect,double fitted,boolean fill,boolean top){
        Rect panel,automatic;
        if(split){
            int video=videoHeight(area,Math.max(40,Math.min(65,percent)));
            panel=new Rect(area.left,area.top+video,area.right,area.bottom);
            int[] size=StreamView.fitted(area.width(),video,aspect,false);
            // The picture can be narrower than its area. Center it there, not on a screen with a side camera.
            int left=(w-size[0])/2+area.centerX()-w/2,y=area.top;
            automatic=new Rect(left,y,left+size[0],y+size[1]);
        }else{
            panel=new Rect(0,0,w,h);
            int[] size=fitted>0?StreamView.fitted(w,h,fitted,fill):new int[]{w,h};
            int left=(w-size[0])/2,y=top?0:(h-size[1])/2;
            automatic=new Rect(left,y,left+size[0],y+size[1]);
        }
        return new Screen(w,h,area,panel,automatic,split,aspect,key(context));
    }
    /** Unlike the window's size, neither of these changes when a keyboard takes part of it. */
    private static String key(Context context){
        android.view.WindowManager windows=(android.view.WindowManager)context.getSystemService(Context.WINDOW_SERVICE);
        boolean open=com.limelight.preferences.PreferenceConfiguration.isSquarishScreen(windows.getDefaultDisplay());
        boolean portrait=context.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT;
        return (open?"open_":"closed_")+(portrait?"port":"land");
    }

    private final View.OnLayoutChangeListener rootListener=(v,l,t,r,b,ol,ot,or,ob)->relayout();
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
        host=new ArrowTouchHost(root.getContext(),controls,background);
        root.addView(host,root.indexOfChild(stream)+1,new FrameLayout.LayoutParams(-1,-1));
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
    private void relayout() {
        apply();
        // A change made inside a layout pass can be dropped when that pass ends. Ask again after it.
        if(root.isAttachedToWindow() && (stream.isLayoutRequested()||host.isLayoutRequested()||background.isLayoutRequested()))
            root.post(root::requestLayout);
    }
    public FrameLayout controls() {return controls;}
    public boolean active() {return active;}
    public void set(boolean active,int videoPercent,double aspect) {set(active,videoPercent,aspect,null);}
    /** @param places null while the picture is automatic whatever was saved, for example in picture in picture */
    public void set(boolean active,int videoPercent,double aspect,Places places) {
        boolean leaving=this.active&&!active;
        this.active=active;this.videoPercent=Math.max(40,Math.min(65,videoPercent));
        this.aspect=aspect;
        if(places==null && this.places!=null && placed)this.places.placed(false);
        this.places=places;
        stream.setViewportAspectRatio(active?aspect:0);
        if(leaving) {restore();resetTransform();}
        apply();
    }
    private void restore(){
        stream.setLayoutParams(new FrameLayout.LayoutParams(originalStream));
        background.setLayoutParams(new FrameLayout.LayoutParams(originalBackground));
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
        boolean sized=root.getWidth()>0&&root.getHeight()>0;
        Screen screen=sized?screen(root,active,videoPercent,aspect,stream.automaticAspect(),stream.fills(),false):null;
        ArrowPicture place=places==null||!sized?null:places.at(screen.key);
        boolean change=placed!=(place!=null);
        placed=place!=null;
        stream.setPlaced(placed);
        boolean covering=active&&!placed;
        // A new background asks for another layout, so only a real change sets one.
        if(controls.isClickable()!=covering){
            controls.setClickable(covering);controls.setBackgroundColor(covering?Color.BLACK:Color.TRANSPARENT);
        }
        if(change && !placed && !active)restore();
        if(!active)place(controls,-1,-1,0,0,Gravity.TOP|Gravity.LEFT);
        host.guard(null);
        if(placed){
            Rect r=screen.picture(place),area=screen.area,panel=screen.panel;
            place(stream,r.width(),r.height(),r.top,r.left,Gravity.TOP|Gravity.LEFT);
            if(active){
                // The controls keep their panel. A missed button only reaches the video where there is video.
                place(controls,panel.width(),panel.height(),panel.top,panel.left,Gravity.TOP|Gravity.LEFT);
                place(background,area.width(),area.height(),area.top,area.left,Gravity.TOP|Gravity.LEFT);
                host.guard(r);
            }else place(background,-1,-1,0,0,Gravity.TOP|Gravity.LEFT);
        }else if(active){
            if(!sized)return;
            Rect area=screen.area,panel=screen.panel;
            int video=panel.top-area.top;
            place(stream,area.width(),video,area.top,area.centerX()-root.getWidth()/2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
            place(background,area.width(),video,area.top,area.left,Gravity.TOP|Gravity.LEFT);
            place(controls,panel.width(),panel.height(),panel.top,panel.left,Gravity.TOP|Gravity.LEFT);
        }
        if(active)resetTransform();
        if(change && places!=null)places.placed(placed);
    }
    public void resetTransform() {
        stream.setScaleX(1);stream.setScaleY(1);stream.setTranslationX(0);stream.setTranslationY(0);
    }
    public void close() {ViewCompat.setOnApplyWindowInsetsListener(controls,null);controls.removeCallbacks(refreshPanel);root.removeOnLayoutChangeListener(rootListener);}
}
