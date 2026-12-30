package com.limelight.ui;

import android.content.Context;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.limelight.utils.PointerSplit;

/**
 * Decides once, when a finger lands, whether it belongs to a control or to the video, and keeps to it.
 * Android alone would hand a finger on the video to the controls as soon as one of them is held.
 */
final class ArrowTouchHost extends FrameLayout {
    private final FrameLayout panel;
    private final View video;
    /** Places in the panel where a missed button must not reach the video, or null. */
    private Rect picture;
    private boolean guarded;
    private int controlFingers,videoFingers;

    ArrowTouchHost(Context context,FrameLayout panel,View video){
        super(context);
        this.panel=panel;this.video=video;
        setMotionEventSplittingEnabled(true);
        addView(panel,new LayoutParams(-1,-1,android.view.Gravity.TOP|android.view.Gravity.LEFT));
    }
    /** With a guard, only the picture's part of the panel lets fingers through to the video. */
    void guard(Rect picture){guarded=picture!=null;this.picture=picture;}

    private static boolean contains(View v,float x,float y){
        return x>=v.getX() && y>=v.getY() && x<v.getX()+v.getWidth() && y<v.getY()+v.getHeight();
    }
    private boolean onControl(float x,float y){
        if(!contains(panel,x,y))return false;
        for(int i=panel.getChildCount()-1;i>=0;i--){
            View v=panel.getChildAt(i);
            float px=x-panel.getX(),py=y-panel.getY();
            if(v.getVisibility()!=VISIBLE || !contains(v,px,py))continue;
            // Android would hand a finger in a round button's empty corner to a control that is already held,
            // and keep that one pressed until this finger lifts too.
            if(!(v instanceof ArrowTouchTarget) || ((ArrowTouchTarget)v).hit(px-v.getX(),py-v.getY()))return true;
        }
        return false;
    }
    private boolean onVideo(float x,float y){
        // A panel that covers the screen keeps missed buttons to itself.
        if(!contains(video,x,y) || panel.isClickable() && contains(panel,x,y))return false;
        return !guarded || !contains(panel,x,y) || picture.contains((int)Math.floor(x),(int)Math.floor(y));
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        boolean first=action==MotionEvent.ACTION_DOWN;
        if(first)controlFingers=videoFingers=0;
        boolean checked=false;
        if(first||action==MotionEvent.ACTION_POINTER_DOWN){
            int i=e.getActionIndex(),bit=1<<e.getPointerId(i);
            float x=e.getX(i),y=e.getY(i);
            controlFingers&=~bit;videoFingers&=~bit;
            if(onControl(x,y)){
                controlFingers|=bit;
                // A control can decline its first finger. Then the video gets it, as it would without this host.
                checked=controlFingers==bit;
                if(checked && !controls(e)){controlFingers=0;if(onVideo(x,y))videoFingers|=bit;}
            }else if(onVideo(x,y))videoFingers|=bit;
        }
        if(!checked)controls(e);
        boolean taken=video(e);
        // Fingers that belong to nobody still end here, so later ones keep arriving.
        return !first || videoFingers==0 || taken;
    }
    private boolean controls(MotionEvent e){
        MotionEvent part=PointerSplit.of(e,controlFingers);
        if(part==null)return true;
        try {return super.dispatchTouchEvent(part);} finally {if(part!=e)part.recycle();}
    }
    private boolean video(MotionEvent e){
        MotionEvent part=PointerSplit.of(e,videoFingers);
        if(part==null)return true;
        float x=video.getX(),y=video.getY();
        part.offsetLocation(-x,-y);
        try {return video.dispatchTouchEvent(part);}
        finally {if(part!=e)part.recycle();else part.offsetLocation(x,y);}
    }
}
