package com.limelight.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import androidx.core.util.Consumer;
import com.limelight.binding.input.virtual_controller.VirtualController;
import java.util.List;

/** The real controls, built from the draft and scaled like the preview. There is no stream behind them. */
final class ArrowTryPanel extends FrameLayout {
    private final ArrowBoard board;
    private final Consumer<List<String>> held;
    final FrameLayout front;
    final ArrowCoverPad cover;
    final VirtualController pad;

    ArrowTryPanel(Context context,ArrowBoard board,Consumer<List<String>> held){
        super(context);
        this.board=board;this.held=held;
        setBackgroundColor(ArrowStyle.BG);
        // Touches beside the controls stop here.
        setClickable(true);
        int width=board.pixels(board.w),height=board.pixels(board.h);
        View panel;
        if(board.rear){
            front=null;pad=null;
            ArrowCoverPad[] made=new ArrowCoverPad[1];
            made[0]=new ArrowCoverPad(context,(mask,events,most)->{if(made[0]!=null)held.accept(made[0].held());},
                    shortcut->{},board.coverDraft(),new ArrowKeySender((key,direction,modifiers)->{}),false);
            panel=cover=made[0];
        }else{
            cover=null;
            front=new FrameLayout(context);
            // As in play: black only while the video has its own space above the pad.
            if(board.screen==null || board.screen.split && board.picture()==null)front.setBackgroundColor(0xff000000);
            front.setMotionEventSplittingEnabled(true);
            front.layout(0,0,width,height);
            pad=new VirtualController(null,front,context);
            pad.preview(board.tryDraft(),()->held.accept(pad().held()));
            // The same finger rules as play. There is no video to touch.
            panel=new ArrowTouchHost(context,front,new View(context));
        }
        if(board.screen!=null)addView(world(panel,width,height),at(0,0,board.pixels(board.view().width()),board.pixels(board.view().height())));
        else addView(panel,new LayoutParams(width,height,android.view.Gravity.TOP|android.view.Gravity.LEFT));
        getChildAt(0).setPivotX(0);getChildAt(0).setPivotY(0);
    }
    /** The part of the window the preview shows, in play's own pixels: the video behind the real controls. */
    private View world(View panel,int width,int height){
        android.graphics.RectF view=board.view(),box=board.pictureBox();
        FrameLayout world=new FrameLayout(getContext());
        world.setBackgroundColor(0xff000000);
        world.setMotionEventSplittingEnabled(true);
        View picture=new View(getContext()){
            final android.graphics.Paint pen=new android.graphics.Paint();
            @Override protected void onDraw(android.graphics.Canvas c){
                ArrowPicture.draw(c,pen,new android.graphics.RectF(0,0,getWidth(),getHeight()),0,false);
            }
        };
        picture.setTag("picture");
        int left=board.pixels(view.left),top=board.pixels(view.top);
        world.addView(picture,at(board.pixels(box.left)-left,board.pixels(box.top)-top,board.pixels(box.width()),board.pixels(box.height())));
        world.addView(panel,at(-left,-top,width,height));
        return world;
    }
    private static LayoutParams at(int left,int top,int width,int height){
        LayoutParams p=new LayoutParams(width,height,android.view.Gravity.TOP|android.view.Gravity.LEFT);
        p.leftMargin=left;p.topMargin=top;
        return p;
    }
    private VirtualController pad(){return pad;}
    void release(){
        if(pad!=null)pad.releaseInput();
        if(cover!=null)cover.release();
        held.accept(java.util.Collections.emptyList());
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        if(ow>0)release();
        float[] fit=ArrowEditorCanvas.fit(w,h,board,getResources().getDisplayMetrics().density);
        View panel=getChildAt(0);
        // The preview scales dp and the real controls are laid out in pixels.
        panel.setScaleX(fit[0]/board.density);panel.setScaleY(fit[0]/board.density);
        android.graphics.RectF view=board.view();
        panel.setTranslationX(fit[1]+fit[0]*view.left);panel.setTranslationY(fit[2]+fit[0]*view.top);
    }
    @Override public boolean onTouchEvent(MotionEvent e){super.onTouchEvent(e);return true;}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused)release();}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(visibility!=VISIBLE)release();
    }
    @Override protected void onDetachedFromWindow(){release();super.onDetachedFromWindow();}
}
