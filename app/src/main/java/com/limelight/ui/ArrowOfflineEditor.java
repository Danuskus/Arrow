package com.limelight.ui;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.UiHelper;

/** Edits the selected profile without a PC, in a window shaped like the stream's. */
public final class ArrowOfflineEditor extends Activity {
    private PreferenceConfiguration prefs;
    private StreamShape shape;
    private FrameLayout root;
    ArrowLayoutEditor editor;

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        UiHelper.setLocale(this);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        prefs=PreferenceConfiguration.readPreferences(this);
        prefs.onscreenController=true;
        shape=StreamShape.of(prefs,getWindowManager().getDefaultDisplay(),getResources().getConfiguration().orientation);
        orient();
        StreamShape.cutout(getWindow(),prefs,getWindowManager().getDefaultDisplay(),shape.width,shape.height);
        root=new FrameLayout(this);
        root.setBackgroundColor(ArrowStyle.BG);
        setContentView(root);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->root.post(this::fit));
    }
    private void orient(){
        setRequestedOrientation(StreamShape.request(prefs,getWindowManager().getDefaultDisplay(),
                shape.width,shape.height,shape.orientation));
    }
    private void fit(){
        if(isFinishing()||isDestroyed()||root.getWidth()<2||root.getHeight()<2)return;
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.N && isInPictureInPictureMode())return;
        ArrowToolbarSettings settings=new ArrowToolbarSettings(this);
        // The window has the stream's shape, and the picture the shape Arrow asks the PC for.
        double aspect=(double)shape.width/shape.height;
        boolean stretch=prefs.videoScaleMode==PreferenceConfiguration.ScaleMode.STRETCH;
        ArrowPlayLayout.Screen screen=ArrowPlayLayout.screen(root,settings.xboxPreset(),settings.videoPercent(),aspect,
                stretch?0:aspect,prefs.videoScaleMode==PreferenceConfiguration.ScaleMode.FILL,prefs.alignDisplayTopCenter);
        float density=getResources().getDisplayMetrics().density;
        if(editor==null){
            editor=new ArrowLayoutEditor(this,screen,density,()->{});
            editor.show(this::finish);
        }else editor.retarget(screen,density);
    }
    @Override public void onConfigurationChanged(Configuration changed){
        super.onConfigurationChanged(changed);
        orient();
        root.requestLayout();
    }
    @Override protected void onPause(){if(editor!=null)editor.pause();super.onPause();}
    @Override protected void onDestroy(){if(editor!=null)editor.dismiss();super.onDestroy();}
}
