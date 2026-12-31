package com.limelight.ui;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;
import com.limelight.preferences.PreferenceConfiguration;

/** How the phone holds a stream. Play and the offline editor both use it, so they get the same window. */
public final class StreamShape {
    public final int orientation,width,height;

    private StreamShape(int orientation,int width,int height){
        this.orientation=orientation;this.width=width;this.height=height;
    }
    public static StreamShape of(PreferenceConfiguration prefs,Display display,int current){
        int orientation=prefs.autoOrientation?current:Configuration.ORIENTATION_LANDSCAPE;
        // The on-screen gamepad turns a nearly square screen to landscape below. Ask the PC
        // for the same shape, or a small portrait picture ends up inside a landscape window.
        if(prefs.onscreenController && PreferenceConfiguration.isSquarishScreen(display) &&
                !PreferenceConfiguration.isNativeResolution(prefs.width,prefs.height))
            orientation=Configuration.ORIENTATION_LANDSCAPE;
        boolean invert=orientation==Configuration.ORIENTATION_PORTRAIT && prefs.autoInvertVideoResolution;
        return new StreamShape(orientation,invert?prefs.height:prefs.width,invert?prefs.width:prefs.height);
    }

    /** The orientation to request. A nearly square screen has more freedom than a phone. */
    public static int request(PreferenceConfiguration prefs,Display display,int width,int height,int current){
        if(!PreferenceConfiguration.isSquarishScreen(display))
            return current==Configuration.ORIENTATION_LANDSCAPE?ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE:
                    ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT;
        // For native resolution, lock the orientation that matches the resolution.
        if(PreferenceConfiguration.isNativeResolution(prefs.width,prefs.height))
            return width>height?ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT;
        // The on-screen gamepad doesn't properly support portrait here, so don't use it by default.
        return prefs.onscreenController?ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE:
                ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
    }

    /** The window a stream would open here, for pictures of a layout. The real one can lose a little to a camera. */
    static ArrowPlayLayout.Screen screen(Activity activity,boolean split,int percent){
        PreferenceConfiguration prefs=PreferenceConfiguration.readPreferences(activity);
        prefs.onscreenController=true;
        Display display=activity.getWindowManager().getDefaultDisplay();
        StreamShape shape=of(prefs,display,activity.getResources().getConfiguration().orientation);
        Point size=new Point();
        display.getRealSize(size);
        boolean wide=PreferenceConfiguration.isSquarishScreen(display)?
                shape.width>shape.height:shape.orientation==Configuration.ORIENTATION_LANDSCAPE;
        int w=wide?Math.max(size.x,size.y):Math.min(size.x,size.y),h=wide?Math.min(size.x,size.y):Math.max(size.x,size.y);
        double aspect=(double)shape.width/shape.height;
        boolean stretch=prefs.videoScaleMode==PreferenceConfiguration.ScaleMode.STRETCH;
        return ArrowPlayLayout.screen(activity,w,h,new Rect(0,0,w,h),split,percent,aspect,stretch?0:aspect,
                prefs.videoScaleMode==PreferenceConfiguration.ScaleMode.FILL,prefs.alignDisplayTopCenter);
    }

    /** Lets the window reach under the camera for stretched and full-screen native streams. */
    public static void cutout(Window window,PreferenceConfiguration prefs,Display display,int width,int height){
        if(prefs.videoScaleMode!=PreferenceConfiguration.ScaleMode.STRETCH && !matchesDisplay(display,width,height))return;
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.R)
            window.getAttributes().layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        else if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.P)
            window.getAttributes().layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
    }
    private static boolean matchesDisplay(Display display,int width,int height){
        // Never ignore insets for non-native resolutions
        if(!PreferenceConfiguration.isNativeResolution(width,height) || Build.VERSION.SDK_INT<Build.VERSION_CODES.M)return false;
        for(Display.Mode mode:display.getSupportedModes()){
            if((width==mode.getPhysicalWidth() && height==mode.getPhysicalHeight()) ||
                    (height==mode.getPhysicalWidth() && width==mode.getPhysicalHeight()))return true;
        }
        return false;
    }
}
