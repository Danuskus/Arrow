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
