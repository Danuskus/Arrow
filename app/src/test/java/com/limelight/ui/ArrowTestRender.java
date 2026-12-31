package com.limelight.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import java.io.FileOutputStream;
import org.robolectric.Shadows;
import static org.junit.Assert.assertTrue;

public final class ArrowTestRender {
    private ArrowTestRender() {}

    /** Three profiles. The second is in use and the first one is the startup profile. */
    public static void sampleProfiles(android.content.Context context) {
        ArrowProfiles store=new ArrowProfiles(context);
        if (store.ids().size()>1) return;
        String first=store.ids().get(0),desk=store.create("Desk",4,false);
        store.create("Racing with a long name",7,true);
        store.setStartup(first);
        store.activate(desk);
    }

    public static void render(View v, int w, int h, String name) throws Exception {
        for (int i=0;i<3;i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            v.layout(0,0,w,h);
        }
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);
        canvas.drawColor(ArrowStyle.BG);
        v.draw(canvas);
        try(FileOutputStream f=new FileOutputStream("build/arrow-"+name+".png")) {
            assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,f));
        }
    }
}
