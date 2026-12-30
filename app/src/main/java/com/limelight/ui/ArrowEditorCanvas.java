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
        RectF view=board.view();
        float scale=Math.max(.001f,Math.min((w-12*dp)/view.width(),(h-12*dp)/view.height()));
        return new float[]{scale,(w-scale*view.width())/2-scale*view.left,(h-scale*view.height())/2-scale*view.top};
    }
    /** Which corner a touch takes hold of, the body of the picture, or -2 beside it. */
    private int grab(float x,float y){
        RectF b=board.pictureBox();
        // Corners stay large enough for a finger without covering a small picture.
        float near=24*dp/scale,inside=Math.min(near,Math.min(b.width(),b.height())/3);
        for(int corner=0;corner<4;corner++){
            boolean left=(corner&ArrowPicture.LEFT)!=0,top=(corner&ArrowPicture.TOP)!=0;
            float dx=left?x-b.left:b.right-x,dy=top?y-b.top:b.bottom-y;
            if(dx>=-near && dx<=inside && dy>=-near && dy<=inside)return corner;
        }
        return b.contains(x,y)?ArrowPicture.BODY:-2;
    }
    private boolean placing(){return board.mode==ArrowBoard.Mode.PICTURE;}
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
                blocked=board.editing();press=placing()?grab(x,y):hit(x,y);downX=x;downY=y;dragging=false;break;
            case MotionEvent.ACTION_MOVE:
                if(blocked||(placing()?press<-1:press<0))break;
                float dx=x-downX,dy=y-downY;
                if(!dragging && Math.hypot(dx,dy)*scale>slop){
                    if(board.mode==ArrowBoard.Mode.SELECT||board.mode==ArrowBoard.Mode.VISIBILITY){blocked=true;break;}
                    if(placing())board.beginPicture(press);else board.begin(press);
                    dragging=true;
                }
                if(dragging && placing())board.dragPicture(dx,dy);
                else if(dragging)board.drag(dx,dy);
                break;
            case MotionEvent.ACTION_UP:
                if(!blocked){
                    if(dragging)board.end(false);
                    else {if(!placing())board.tap(press);performClick();}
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
        boolean selected=board.selection.contains(n) && !placing();
        if(!selected&&!it.visible&&board.mode!=ArrowBoard.Mode.VISIBILITY)return;
        RectF b=it.box;
        float unit=dp/scale;
        float radius=it.square?2:it.round?Math.min(b.width(),b.height())/2:Math.min(board.rear?16:12,b.height()/2);
        boolean tinted=it.color!=ArrowTint.ORIGINAL;
        fill(!it.visible?0x553a1b37:tinted?0xff000000|it.color.rest:selected?0xff65305a:0xff43243e);
        // Faint controls stay visible here, so they can still be edited.
        pen.setAlpha(Math.max(50,pen.getAlpha()*it.opacity/100));
        c.drawRoundRect(b,radius,radius,pen);
        stroke(!it.visible?0xffff858f:selected?ArrowStyle.ACCENT:tinted?0xff000000|it.color.pressed:0xffac88a3,selected?2:1);
        c.drawRoundRect(b,radius,radius,pen);
        if(!board.rear&&(it.id==12||it.id==13)) {
            stroke(tinted?0xff000000|it.color.pressed:selected?ArrowStyle.ACCENT:0xffcba6d9,1);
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
    /** Handles, guides and the size in the window's own pixels. */
    private void drawPicture(Canvas c,RectF view,RectF b,float unit){
        fill(ArrowStyle.ACCENT);
        for(int corner=0;corner<4;corner++)
            c.drawCircle((corner&1)!=0?b.left:b.right,(corner&2)!=0?b.top:b.bottom,7*unit,pen);
        if(!dragging)return;
        stroke(ArrowStyle.ACCENT,1);
        if(!Float.isNaN(board.pictureGuideX))c.drawLine(board.pictureGuideX,view.top,board.pictureGuideX,view.bottom,pen);
        if(!Float.isNaN(board.pictureGuideY))c.drawLine(view.left,board.pictureGuideY,view.right,board.pictureGuideY,pen);
        label(c,board.pixels(b.width())+" × "+board.pixels(b.height())+" px",b.centerX(),b.centerY(),unit);
    }
    private void label(Canvas c,String size,float x,float y,float unit){
        pen.setTextSize(12*unit);
        float half=pen.measureText(size)/2+8*unit;
        fill(ArrowStyle.ACCENT);
        c.drawRoundRect(x-half,y-10*unit,x+half,y+10*unit,5*unit,5*unit,pen);
        fill(0xff251421);
        c.drawText(size,x,y-(pen.ascent()+pen.descent())/2,pen);
    }
    @Override protected void onDraw(Canvas c) {
        c.save();c.translate(ox,oy);c.scale(scale,scale);
        float unit=dp/scale;
        RectF view=board.view(),picture=board.pictureBox();
        fill(placing()?0xff000000:0xff120d12);
        c.drawRoundRect(view,10*unit,10*unit,pen);
        if(placing()){
            // The edge of the screen, so it is clear what the picture can line up with.
            stroke(0xff65305a,1);
            c.drawRoundRect(view,10*unit,10*unit,pen);
        }
        if(picture!=null){
            c.save();c.clipRect(view);
            ArrowPicture.draw(c,pen,picture,2*unit,placing());
            c.restore();
        }
        ArrowGrid g=board.state.grid;
        if(g.visible)ArrowSnap.grid(c,pen,board.w,board.h,g.spacing,Math.min(g.spacing*.15f,unit*.9f));
        for(int pass=0;pass<2;pass++)for(int i=0;i<board.count();i++)
            if(board.selection.contains(i)==(pass==1))drawItem(c,i);
        if(placing()){drawPicture(c,view,picture,unit);c.restore();return;}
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
            label(c,size,x,y,unit);
        }
        c.restore();
    }
}
