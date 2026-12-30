package com.limelight;

import android.app.Application;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class)
public class PosterProviderTest {
    @Test public void servesOnlyExistingReadOnlyPosters() throws Exception {
        PosterContentProvider provider = Robolectric.buildContentProvider(PosterContentProvider.class)
                .create(PosterContentProvider.AUTHORITY).get();
        File poster = new File(provider.getContext().getCacheDir(), "boxart/test-pc/42.png");
        assertTrue(poster.getParentFile().mkdirs() || poster.getParentFile().isDirectory());
        try (FileOutputStream out = new FileOutputStream(poster)) { out.write(42); }
        Uri good = PosterContentProvider.createBoxArtUri("test-pc", "42");
        try (ParcelFileDescriptor fd = provider.openFile(good, "r")) { assertNotNull(fd); }
        assertThrows(UnsupportedOperationException.class, () -> provider.openFile(good, "w"));
        for (Uri other : new Uri[] {
                PosterContentProvider.createBoxArtUri("test-pc", "unknown"),
                PosterContentProvider.createBoxArtUri("test-pc", "43"),
                PosterContentProvider.createBoxArtUri("unknown", "42"),
                Uri.parse(good.toString().replace("/boxart/", "/other/")) }) {
            assertThrows(FileNotFoundException.class, () -> provider.openFile(other, "r"));
        }
    }
}
