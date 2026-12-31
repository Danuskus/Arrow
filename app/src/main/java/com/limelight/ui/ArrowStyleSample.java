package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;
import android.widget.FrameLayout;
import com.limelight.binding.input.virtual_controller.VirtualController;
import com.limelight.binding.input.virtual_controller.VirtualControllerElement;

/** The first selected control at rest and held, drawn by the same code as play. It never takes a touch. */
final class ArrowStyleSample extends View {
    private ArrowBoard board;
    private final RectF bounds=new RectF();
    private final ArrowButtonFace face;
    private VirtualController pad;
    private VirtualControllerElement element;

    ArrowStyleSample(Context context){
        super(context);
        face=new ArrowButtonFace(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    ArrowStyleSample show(ArrowBoard board){this.board=board;return this;}
    private VirtualControllerElement built(ArrowBoard.Item it){
        if(element!=null && element.controlId()==it.id && element.getWidth()==Math.max(1,board.pixels(it.box.width())))return element;
        if(pad==null || pad.isArrowPreset()!=board.xbox){
            FrameLayout panel=new FrameLayout(getContext());
            panel.layout(0,0,board.pixels(board.w),board.pixels(board.h));
            pad=new VirtualController(null,panel,getContext());
            pad.preview(board.tryDraft(),()->{});
        }
        element=null;
        for(VirtualControllerElement e:pad.getElements())if(e.controlId()==it.id)element=e;
        if(element!=null)element.layout(0,0,Math.max(1,board.pixels(it.box.width())),Math.max(1,board.pixels(it.box.height())));
        return element;
    }
    @Override protected void onDraw(Canvas c){
        if(board==null || board.selection.isEmpty())return;
        ArrowBoard.Item it=board.item(board.first());
        float half=getWidth()/2f,space=Math.min(half,getHeight())*.92f;
        for(int held=0;held<2;held++){
            float w=board.pixels(it.box.width()),h=board.pixels(it.box.height()),scale=Math.min(space/Math.max(w,h),1);
            c.save();
            c.translate(half*held+(half-w*scale)/2,(getHeight()-h*scale)/2);c.scale(scale,scale);
            bounds.set(0,0,w,h);
            if(it.custom)face.draw(c,it.pad(board.w,board.h),bounds,held==1,false);
            else {
                VirtualControllerElement e=built(it);
                if(e!=null){
                    e.setTint(it.color);e.setRestOpacity(it.opacity);e.pose(held==1);
                    // Android applies a view's own transparency outside its drawing.
                    c.saveLayerAlpha(0,0,w,h,Math.round(e.getAlpha()*255));
                    e.draw(c);
                    c.restore();
                    e.pose(false);
                }
            }
            c.restore();
        }
    }
}
