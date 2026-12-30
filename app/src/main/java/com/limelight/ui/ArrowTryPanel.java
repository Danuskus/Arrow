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
            panel=front=new FrameLayout(context);
            front.setBackgroundColor(0xff000000);
            front.setMotionEventSplittingEnabled(true);
            front.layout(0,0,width,height);
            pad=new VirtualController(null,front,context);
            pad.preview(board.tryDraft(),()->held.accept(pad().held()));
        }
        panel.setPivotX(0);panel.setPivotY(0);
        addView(panel,new LayoutParams(width,height,android.view.Gravity.TOP|android.view.Gravity.LEFT));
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
        panel.setTranslationX(fit[1]);panel.setTranslationY(fit[2]);
    }
    @Override public boolean onTouchEvent(MotionEvent e){super.onTouchEvent(e);return true;}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused)release();}
    @Override protected void onWindowVisibilityChanged(int visibility){
        super.onWindowVisibilityChanged(visibility);
        if(visibility!=VISIBLE)release();
    }
    @Override protected void onDetachedFromWindow(){release();super.onDetachedFromWindow();}
}
