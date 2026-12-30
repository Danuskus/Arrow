package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** A scaled preview. This window never dispatches touches to the stream. */
final class ArrowEditorCanvas extends View {
    final ArrowBoard board;
    private final Runnable changed;
    private final TextPaint pen=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final float dp,slop;
    private final ArrowButtonFace face;
    private float ox,oy,scale=1,downX,downY;
    private int press=-1;
    private boolean dragging,blocked;

    ArrowEditorCanvas(Context context,ArrowBoard board,Runnable changed) {
        super(context);this.board=board;this.changed=changed;
        face=new ArrowButtonFace(context);
        dp=getResources().getDisplayMetrics().density;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setClickable(true);
        setContentDescription("Layout preview. Tap a control or drag in Move and Resize modes.");
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        refit();
    }
    void refit(){
        cancelGesture();
        float[] fit=fit(getWidth(),getHeight(),board,dp);
        scale=fit[0];ox=fit[1];oy=fit[2];
        invalidate();
    }
    /** Scale and position of the panel, shared with Try mode so controls stay where they were. */
    static float[] fit(int w,int h,ArrowBoard board,float dp){
        float scale=Math.max(.001f,Math.min((w-12*dp)/board.w,(h-12*dp)/board.h));
        return new float[]{scale,(w-scale*board.w)/2,(h-scale*board.h)/2};
    }
    private int hit(float x,float y){
        for(int pass=0;pass<2;pass++)for(int i=board.count()-1;i>=0;i--){
            ArrowBoard.Item it=board.item(i);
            if(pass==0&&!board.selection.contains(i))continue;
            if((it.visible||board.mode==ArrowBoard.Mode.VISIBILITY||board.selection.contains(i))&&it.box.contains(x,y))return i;
        }
        return -1;
    }
    void cancelGesture(){
        if(dragging)board.end(true);
        dragging=false;press=-1;blocked=true;
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x=(e.getX()-ox)/scale,y=(e.getY()-oy)/scale;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                blocked=false;press=hit(x,y);downX=x;downY=y;dragging=false;break;
            case MotionEvent.ACTION_MOVE:
                if(blocked||press<0)break;
                float dx=x-downX,dy=y-downY;
                if(!dragging && Math.hypot(dx,dy)*scale>slop){
                    if(board.mode==ArrowBoard.Mode.SELECT||board.mode==ArrowBoard.Mode.VISIBILITY){blocked=true;break;}
                    board.begin(press);dragging=true;
                }
                if(dragging)board.drag(dx,dy);
                break;
            case MotionEvent.ACTION_UP:
                if(!blocked){
                    if(dragging)board.end(false);
                    else {board.tap(press);performClick();}
                    changed.run();
                }
                press=-1;dragging=false;break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:cancelGesture();changed.run();break;
            default: break;
        }
        invalidate();return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override protected void onDetachedFromWindow(){cancelGesture();super.onDetachedFromWindow();}
    private void stroke(int color,float width){
        pen.setStyle(Paint.Style.STROKE);pen.setColor(color);pen.setStrokeWidth(width*dp/scale);
    }
    private void fill(int color){pen.setStyle(Paint.Style.FILL);pen.setColor(color);}
    private void drawItem(Canvas c,int n){
        ArrowBoard.Item it=board.item(n);
        boolean selected=board.selection.contains(n);
        if(!selected&&!it.visible&&board.mode!=ArrowBoard.Mode.VISIBILITY)return;
        RectF b=it.box;
        float unit=dp/scale;
        float radius=it.square?2:it.round?Math.min(b.width(),b.height())/2:Math.min(board.rear?16:12,b.height()/2);
        fill(!it.visible?0x553a1b37:selected?0xff65305a:0xff43243e);
        pen.setAlpha(Math.max(50,pen.getAlpha()*it.opacity/100));
        c.drawRoundRect(b,radius,radius,pen);
        stroke(!it.visible?0xffff858f:selected?ArrowStyle.ACCENT:0xffac88a3,selected?2:1);
        c.drawRoundRect(b,radius,radius,pen);
        if(!board.rear&&(it.id==12||it.id==13)) {
            stroke(selected?ArrowStyle.ACCENT:0xffcba6d9,1);
            c.drawCircle(b.centerX(),b.centerY(),Math.min(b.width(),b.height())*.24f,pen);
        }
        if(selected||n==board.matched){
            stroke(n==board.matched?0xfff3b9c9:ArrowStyle.ACCENT,1.25f);
            float d=3*unit;
            c.drawRoundRect(b.left-d,b.top-d,b.right+d,b.bottom+d,6*unit,6*unit,pen);
        }
        pen.setTextAlign(Paint.Align.CENTER);
        pen.setTypeface(Typeface.DEFAULT_BOLD);
        float size=Math.min(20*unit,Math.min(b.width()*.38f,b.height()*.42f));
        String name=it.label();
        if(!it.visible)name="× "+name;
        if(it.visible && it.symbol>0){
            face.symbol(c,it.symbol,b.centerX(),b.centerY(),Math.min(34*unit,Math.min(b.width(),b.height())*.5f),100);
            return;
        }
        boolean number=board.rear && b.height()>54*unit && b.width()>50*unit;
        if(number){
            fill(selected?ArrowStyle.ACCENT:0xffcba6d9);
            pen.setTextSize(11*unit);
            c.drawText("0"+(n+1),b.centerX(),b.centerY()-8*unit,pen);
        }
        fill(0xfff5edf3);
        pen.setTextSize(size);
        pen.setTextSize(Math.max(Math.min(9*unit,size),Math.min(size,size*.85f*b.width()/Math.max(1,pen.measureText(name)))));
        String text=TextUtils.ellipsize(name,pen,b.width()*.9f,TextUtils.TruncateAt.END).toString();
        c.drawText(text,b.centerX(),b.centerY()+(number?8*unit:0)-(pen.ascent()+pen.descent())/2,pen);
    }
    @Override protected void onDraw(Canvas c) {
        c.save();c.translate(ox,oy);c.scale(scale,scale);
        float unit=dp/scale;
        fill(0xff120d12);
        c.drawRoundRect(0,0,board.w,board.h,10*unit,10*unit,pen);
        ArrowGrid g=board.state.grid;
        if(g.visible)ArrowSnap.grid(c,pen,board.w,board.h,g.spacing,Math.min(g.spacing*.15f,unit*.9f));
        for(int pass=0;pass<2;pass++)for(int i=0;i<board.count();i++)
            if(board.selection.contains(i)==(pass==1))drawItem(c,i);
        if(dragging&&!board.selection.isEmpty()){
            stroke(ArrowStyle.ACCENT,1);
            if(board.guideX>=0)c.drawLine(board.guideX,0,board.guideX,board.h,pen);
            if(board.guideY>=0)c.drawLine(0,board.guideY,board.w,board.guideY,pen);
            RectF b=board.bounds(board.state);
            String size=Math.round(b.width())+" × "+Math.round(b.height())+" dp";
            pen.setTextSize(12*unit);
            float half=pen.measureText(size)/2+8*unit;
            float x=Math.max(half,Math.min(board.w-half,b.centerX()));
            float y=b.top>28*unit?b.top-15*unit:Math.min(board.h-10*unit,b.bottom+16*unit);
            fill(ArrowStyle.ACCENT);
            c.drawRoundRect(x-half,y-10*unit,x+half,y+10*unit,5*unit,5*unit,pen);
            fill(0xff251421);
            c.drawText(size,x,y-(pen.ascent()+pen.descent())/2,pen);
        }
        c.restore();
    }
}
