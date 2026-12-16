package com.limelight;

import android.app.Application;
import android.os.Looper;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class CommitTextQueueTest {
    private final ArrayList<String> sent = new ArrayList<>();
    private final CommitTextQueue queue = new CommitTextQueue(sent::add);

    @Test public void largeFirstPasteAndLaterKeystrokesDrainInOrder() {
        String prefix = new String(new char[511]).replace('\0', 'a');
        String paste = prefix + "🏹" + prefix + "日é";
        queue.add(paste);
        queue.add("!");
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1, sent.size());
        assertEquals(prefix, sent.get(0));
        shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS);
        assertEquals(4, sent.size());
        assertTrue(sent.get(1).startsWith("🏹"));
        for (String s : sent) {
            byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
            assertTrue(bytes.length <= 512);
            assertEquals(s, new String(bytes, StandardCharsets.UTF_8));
        }
        assertEquals(paste + "!", android.text.TextUtils.join("", sent));
    }

    @Test public void disconnectDropsUnsentChunksAndNextSessionCanStart() {
        queue.add("");
        String full = new String(new char[256]).replace('\0', 'é');
        queue.add(full + "must not carry over");
        shadowOf(Looper.getMainLooper()).idle();
        queue.clear();
        queue.add("new session");
        shadowOf(Looper.getMainLooper()).idleFor(100, TimeUnit.MILLISECONDS);
        assertEquals(java.util.Arrays.asList(full, "new session"), sent);
    }
}
