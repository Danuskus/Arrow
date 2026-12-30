package com.limelight.ui;

import android.content.SharedPreferences;
import android.graphics.Rect;
import android.graphics.RectF;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.Map;
import java.util.TreeMap;

/**
 * Where someone put the video in one layout. Without one, Arrow places it automatically as it always has.
 *
 * <p>The place is a share of the room the picture leaves free in the usable area: 0 is against the left or top
 * edge, .5 the middle and 1 the right or bottom edge. The size is a share of the largest picture that fits.
 * So a picture at an edge stays there in a window of any size, and none of it can end up out of sight.
 *
 * <p>The storage form and the resize solver are adapted from Quiver's Picture and PictureEdits (GPL-3.0, same
 * owner, revision ce6b83b). See docs/picture-placement.md for what changed.
 */
public final class ArrowPicture {
    static final double MIN=.2,THIN=.05,WIDE=20;
    /** Every screen a place can be saved for: unfolded or folded, landscape or portrait. */
    static final String[] SCREENS={"open_land","open_port","closed_land","closed_port"};
    static final String PREFIX="picture_";
    static final int LEFT=1,TOP=2,BODY=-1;

    final double x,y,size;
    /** Picture shape divided by the video's own. 1 keeps the video's proportions. */
    final double stretch;

    ArrowPicture(double x,double y,double size,double stretch){
        if(!in(x,0,1)||!in(y,0,1)||!in(size,MIN,1)||!in(stretch,THIN,WIDE))throw new IllegalArgumentException("Invalid picture");
        this.x=x;this.y=y;this.size=size;this.stretch=stretch;
    }
    private static boolean in(double v,double low,double high){return v>=low && v<=high;}
    private static double clamp(double v,double low,double high){return Math.max(low,Math.min(high,v));}

    boolean same(ArrowPicture p){
        return p!=null && Math.abs(x-p.x)<1e-6 && Math.abs(y-p.y)<1e-6 && Math.abs(size-p.size)<1e-6 && Math.abs(stretch-p.stretch)<1e-6;
    }
    static boolean same(Map<String,ArrowPicture> a,Map<String,ArrowPicture> b){
        if(!a.keySet().equals(b.keySet()))return false;
        for(String k:a.keySet())if(!a.get(k).same(b.get(k)))return false;
        return true;
    }

    JSONObject json() throws JSONException {return new JSONObject().put("X",x).put("Y",y).put("SIZE",size).put("STRETCH",stretch);}
    /** The saved form. */
    String text(){
        try {return json().toString();} catch(JSONException impossible){throw new IllegalStateException(impossible);}
    }
    static ArrowPicture from(JSONObject o) throws JSONException {
        try {return new ArrowPicture(o.getDouble("X"),o.getDouble("Y"),o.getDouble("SIZE"),o.getDouble("STRETCH"));}
        catch(IllegalArgumentException e){throw new JSONException("Invalid picture");}
    }
    /** A missing or damaged entry means automatic placement. Reading never repairs or writes anything. */
    static ArrowPicture load(SharedPreferences front,String screen){
        try {
            String raw=front.getString(PREFIX+screen,null);
            return raw==null?null:from(new JSONObject(raw));
        } catch(JSONException|ClassCastException damaged){return null;}
    }
    static Map<String,ArrowPicture> loadAll(SharedPreferences front){
        Map<String,ArrowPicture> all=new TreeMap<>();
        for(String s:SCREENS){
            ArrowPicture p=load(front,s);
            if(p!=null)all.put(s,p);
        }
        return all;
    }

    /** The widest picture of this shape that fits. */
    private static double widest(Rect area,double shape){return Math.min(area.width(),area.height()*shape);}
    /** Left, top, width and height in window pixels, before any rounding. */
    private double[] exact(Rect area,double aspect){
        double shape=aspect*stretch,w=size*widest(area,shape),h=w/shape;
        return new double[]{area.left+x*(area.width()-w),area.top+y*(area.height()-h),w,h};
    }
    /** Whole pixels, always inside the area. Drawing and input both use this. */
    public Rect place(Rect area,double aspect){
        double[] b=exact(area,aspect);
        int w=(int)clamp(Math.round(b[2]),1,area.width()),h=(int)clamp(Math.round(b[3]),1,area.height());
        int left=(int)clamp(Math.round(b[0]),area.left,area.right-w),top=(int)clamp(Math.round(b[1]),area.top,area.bottom-h);
        return new Rect(left,top,left+w,top+h);
    }
    /** An axis without room keeps what it had, for when it has room again. */
    private static double share(double from,double room,double old){return room<1?old:clamp(from/room,0,1);}
    private static ArrowPicture at(double[] b,ArrowPlayLayout.Screen s,ArrowPicture old){
        double shape=b[2]/b[3],stretch=shape/s.aspect;
        if(Math.abs(stretch-1)<1e-6)stretch=1;
        stretch=clamp(stretch,THIN,WIDE);
        return new ArrowPicture(share(b[0]-s.area.left,s.area.width()-b[2],old==null?.5:old.x),
                share(b[1]-s.area.top,s.area.height()-b[3],old==null?.5:old.y),
                clamp(b[2]/widest(s.area,s.aspect*stretch),MIN,1),stretch);
    }
    /** Where an edit starts. An automatic picture that fills or stretches begins as the video's own shape inside it. */
    private static double[] start(ArrowPicture p,ArrowPlayLayout.Screen s){
        if(p!=null)return p.exact(s.area,s.aspect);
        Rect r=new Rect(s.automatic);
        if(!r.intersect(s.area))r.set(s.area);
        double w=widest(r,s.aspect),h=w/s.aspect;
        return new double[]{r.left+(r.width()-w)/2,r.top+(r.height()-h)/2,w,h};
    }

    /** A new place and the guide lines it snapped to in window pixels, or NaN. */
    static final class Edit {
        final ArrowPicture picture;
        final double guideX,guideY;
        Edit(ArrowPicture picture,double guideX,double guideY){this.picture=picture;this.guideX=guideX;this.guideY=guideY;}
    }
    /** Guide lines on one axis as {position, 1 for a middle}. The top of the pad is an edge too. */
    private static double[][] lines(ArrowPlayLayout.Screen s,ArrowGrid g,int axis){
        java.util.List<double[]> out=new java.util.ArrayList<>();
        Rect a=s.area;
        if(g.centers)out.add(new double[]{axis==0?a.exactCenterX():a.exactCenterY(),1});
        if(g.edges){
            out.add(new double[]{axis==0?a.left:a.top,0});
            out.add(new double[]{axis==0?a.right:a.bottom,0});
            if(axis==1 && s.split)out.add(new double[]{s.panel.top,0});
        }
        return out.toArray(new double[0][]);
    }
    /** Moves from where the gesture began by (dx, dy), in window pixels. */
    static Edit move(ArrowPicture from,ArrowPlayLayout.Screen s,double dx,double dy,double reach,ArrowGrid g){
        double[] b=start(from,s);
        double[] guide={Double.NaN,Double.NaN},delta={dx,dy};
        for(int axis=0;axis<2;axis++){
            double pos=b[axis]+delta[axis],length=b[axis+2],best=reach;
            double low=axis==0?s.area.left:s.area.top,high=(axis==0?s.area.right:s.area.bottom)-length;
            double result=pos;
            for(double[] guideLine:lines(s,g,axis)){
                double line=guideLine[0];
                for(double offset:guideLine[1]==1?new double[]{length/2}:new double[]{0,length}){
                    double away=Math.abs(line-offset-pos);
                    if(away>=best || line-offset<low-.5 || line-offset>high+.5)continue;
                    best=away;result=line-offset;guide[axis]=line;
                }
            }
            b[axis]=clamp(result,low,Math.max(low,high));
        }
        return new Edit(at(b,s,from),guide[0],guide[1]);
    }
    /**
     * Moves one corner and keeps the opposite one still.
     *
     * @param corner {@link #LEFT} and {@link #TOP} bits
     * @param free let width and height change on their own
     */
    static Edit resize(ArrowPicture from,ArrowPlayLayout.Screen s,int corner,double dx,double dy,double reach,ArrowGrid g,boolean free){
        double[] b=start(from,s);
        boolean left=(corner&LEFT)!=0,top=(corner&TOP)!=0;
        double stillX=left?b[0]+b[2]:b[0],stillY=top?b[1]+b[3]:b[1],shape=b[2]/b[3];
        double wide=b[2]+(left?-dx:dx),high=b[3]+(top?-dy:dy);
        double roomX=left?stillX-s.area.left:s.area.right-stillX,roomY=top?stillY-s.area.top:s.area.bottom-stillY;
        double guideX=Double.NaN,guideY=Double.NaN;
        if(free){
            double bestX=reach,bestY=reach,w=wide,h=high;
            for(double[] at:lines(s,g,0)){
                double line=at[0],far=left?stillX-line:line-stillX;
                if(far>0 && Math.abs(far-wide)<bestX){bestX=Math.abs(far-wide);w=far;guideX=line;}
            }
            for(double[] at:lines(s,g,1)){
                double line=at[0],far=top?stillY-line:line-stillY;
                if(far>0 && Math.abs(far-high)<bestY){bestY=Math.abs(far-high);h=far;guideY=line;}
            }
            wide=Math.max(Math.min(MIN*s.area.width(),roomX),Math.min(w,roomX));
            high=Math.max(Math.min(MIN*s.area.height(),roomY),Math.min(h,roomY));
            if(Math.abs(wide-w)>.5)guideX=Double.NaN;
            if(Math.abs(high-h)>.5)guideY=Double.NaN;
        }else{
            // The nearest picture of this shape to the finger, along the diagonal.
            wide=(wide*shape+high)/(shape*shape+1)*shape;
            double pulled=wide,best=reach;
            // Every guide is compared with the original pull, so one can't bring another into range.
            for(int axis=0;axis<2;axis++)for(double[] at:lines(s,g,axis)){
                double line=at[0],still=axis==0?stillX:stillY,per=axis==0?1:shape;
                double far=(axis==0?left:top)?still-line:line-still,away=Math.abs(far-pulled/per);
                if(far<=0||away>=best)continue;
                best=away;wide=far*per;
                guideX=axis==0?line:Double.NaN;guideY=axis==0?Double.NaN:line;
            }
            double kept=Math.max(MIN*widest(s.area,shape),Math.min(wide,Math.min(roomX,roomY*shape)));
            if(Math.abs(kept-wide)>.5)guideX=guideY=Double.NaN; // It didn't get there.
            wide=kept;high=kept/shape;
        }
        return new Edit(at(new double[]{left?stillX-wide:stillX,top?stillY-high:stillY,wide,high},s,from),guideX,guideY);
    }
    /** The video's own shape again, inside the current picture and around its middle. */
    static ArrowPicture unstretched(ArrowPicture p,ArrowPlayLayout.Screen s){
        if(p==null||p.stretch==1)return p;
        double[] b=p.exact(s.area,s.aspect);
        double w=Math.max(MIN*widest(s.area,s.aspect),Math.min(b[2],b[3]*s.aspect)),h=w/s.aspect;
        return at(new double[]{b[0]+(b[2]-w)/2,b[1]+(b[3]-h)/2,w,h},s,p);
    }

    /** The stand-in for the video, the same in the preview and in Try. */
    static void draw(android.graphics.Canvas c,android.graphics.Paint pen,RectF box,float line,boolean selected){
        pen.setStyle(android.graphics.Paint.Style.FILL);
        pen.setColor(0xff30303a);
        c.drawRect(box,pen);
        if(!selected)return;
        pen.setStyle(android.graphics.Paint.Style.STROKE);
        pen.setColor(ArrowStyle.ACCENT);pen.setStrokeWidth(line);
        c.drawRect(box,pen);
    }
}
