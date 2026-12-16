package com.limelight.ui;

import android.os.Looper;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,application=android.app.Application.class)
public class ArrowKeySenderTest {
    @Test public void chordReleasesInReverseOrderWithCorrectModifierFlags() {
        List<String> sent=new ArrayList<>();ArrowKeySender sender=new ArrowKeySender((k,d,m)->sent.add(k+":"+d+":"+m));
        sender.tap(ArrowShortcut.parse("Ctrl+C"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(35));
        assertEquals(Arrays.asList("162:3:0","67:3:2","67:4:2","162:4:0"),sent);
    }
    @Test public void cancellationReleasesHeldKeysAndDiscardsQueuedShortcut() {
        List<String> sent=new ArrayList<>();ArrowKeySender sender=new ArrowKeySender((k,d,m)->sent.add(k+":"+d+":"+m));
        sender.tap(ArrowShortcut.parse("Alt+Tab"));sender.tap(ArrowShortcut.parse("Ctrl+V"));sender.releaseAll();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
        assertEquals(Arrays.asList("164:3:0","9:3:4","9:4:4","164:4:0"),sent);
    }
    @Test public void rapidTapsAreSentAsSeparateCompleteChords() {
        List<Byte> directions=new ArrayList<>();ArrowKeySender sender=new ArrowKeySender((k,d,m)->directions.add(d));
        sender.tap(ArrowShortcut.parse("Esc"));sender.tap(ArrowShortcut.parse("Tab"));
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(70));
        assertEquals(Arrays.asList((byte)3,(byte)4,(byte)3,(byte)4),directions);
    }
}
