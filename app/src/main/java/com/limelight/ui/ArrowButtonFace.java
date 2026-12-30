package com.limelight.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import com.limelight.ui.ArrowCoverLayout.Pad;
import com.limelight.ui.ArrowCoverLayout.Mode;

/** The same translucent control on the cover and the main gamepad. */
final class ArrowButtonFace {
    private final float dp;
    private final Context context;
    private final TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable[] symbols=new Drawable[ArrowActions.SYMBOLS.length];
    ArrowButtonFace(Context c){
        context=c;
        dp=c.getResources().getDisplayMetrics().density;
    }
    void symbol(Canvas canvas,int symbol,float x,float y,float size,int opacity){symbol(canvas,symbol,x,y,size,opacity,ArrowStyle.TEXT);}
    private void symbol(Canvas canvas,int symbol,float x,float y,float size,int opacity,int color){
        Drawable icon=symbols[symbol-1];
        if(icon==null){
            icon=androidx.appcompat.content.res.AppCompatResources.getDrawable(context,ArrowActions.SYMBOLS[symbol-1]);
            if(icon==null)return;
            icon=icon.mutate();
            symbols[symbol-1]=icon;
        }
        icon.setBounds(Math.round(x-size/2),Math.round(y-size/2),Math.round(x+size/2),Math.round(y+size/2));
        icon.setTint(color);
        icon.setAlpha(opacity*255/100);
        icon.draw(canvas);
    }
    void draw(Canvas canvas,Pad pad,RectF r,boolean down,boolean rear){
        boolean toggle=pad.mode()==Mode.TOGGLE;
        // A held or latched button stays visible however transparent it is at rest.
        int opacity=down?Math.max(55,pad.opacity):pad.opacity;
        boolean tinted=pad.color!=ArrowTint.ORIGINAL;
        float shortSide=Math.min(r.width(),r.height());
        float radius=pad.round?r.width()/2:pad.square?2*dp:Math.min(shortSide*.24f,(rear?20:13)*dp);
        paint.setStyle(Paint.Style.FILL);
        // Held is pale. Latched keeps its color and gains an outline and a dot.
        if(tinted)paint.setColor(down?(toggle?0xe6000000|pad.color.rest:0xe6000000|pad.color.pressed):0xb3000000|pad.color.rest);
        else paint.setColor(down?(toggle?0xcc9a406f:0x88f29abb):0x667F7F7F);
        paint.setAlpha(Math.round(paint.getAlpha()*opacity/100f));
        canvas.drawRoundRect(r,radius,radius,paint);
        if(toggle){
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp*(down?2.5f:1));
            paint.setColor(tinted?0xff000000|pad.color.pressed:down?ArrowStyle.ACCENT:0xffdec5db);
            paint.setAlpha(opacity*255/100);
            canvas.drawRoundRect(r,radius,radius,paint);
            paint.setStyle(Paint.Style.FILL);
            if(down)canvas.drawCircle(r.centerX(),r.top+shortSide*.14f,Math.min(dp*3,shortSide*.06f),paint);
        }
        boolean dark=tinted&&down&&!toggle;
        int ink=dark?ArrowStyle.SURFACE:0xffeeeeee;
        paint.setColor(ink);
        paint.setAlpha(255*opacity/100);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        float size=Math.min(dp*52,shortSide*.36f);
        float space=r.width()*.82f;
        boolean hint=r.height()>=dp*84 && r.width()>=dp*72;
        float cy=r.centerY()-(hint?dp*10:0);
        if(pad.symbol>0){
            symbol(canvas,pad.symbol,r.centerX(),cy,Math.min(size*1.24f,shortSide*.48f),opacity,dark?ink:ArrowStyle.TEXT);
        }else{
            paint.setTextSize(size);
            float scale=Math.min(1,space/Math.max(1,paint.measureText(pad.label())));
            paint.setTextSize(Math.min(size,Math.max(dp*10,size*scale)));
            String text=TextUtils.ellipsize(pad.label(),paint,space,TextUtils.TruncateAt.END).toString();
            canvas.drawText(text,r.centerX(),cy-(paint.ascent()+paint.descent())/2,paint);
        }
        if(hint){
            paint.setTypeface(Typeface.DEFAULT);
            paint.setTextSize(dp*12);
            String action=toggle?(down?"ON":"TOGGLE"):pad.mode()==Mode.TAP?"TAP":down?"HELD":"HOLD";
            canvas.drawText(action,r.centerX(),r.centerY()+size/2+dp*12,paint);
        }
    }
}
