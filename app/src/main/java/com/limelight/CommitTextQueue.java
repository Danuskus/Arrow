package com.limelight;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayDeque;

/** Paces Android keyboard commits on the main thread without splitting a code point. */
final class CommitTextQueue {
    interface Sink { void send(String text); }

    private static final int MAX_BYTES = 512;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayDeque<String> pending = new ArrayDeque<>();
    private final Sink sink;
    private final Runnable next = this::drain;

    CommitTextQueue(Sink sink) {
        this.sink = sink;
    }

    void add(String text) {
        if (text.isEmpty()) return;
        // Test emptiness before splitting. The very first paste may produce many chunks.
        boolean start = pending.isEmpty();
        int startIndex = 0, bytes = 0;
        for (int i = 0; i < text.length();) {
            int codePoint = text.codePointAt(i);
            int size = codePoint <= 0x7f ? 1 : codePoint <= 0x7ff ? 2 : codePoint <= 0xffff ? 3 : 4;
            if (bytes + size > MAX_BYTES) {
                pending.add(text.substring(startIndex, i));
                startIndex = i;
                bytes = 0;
            }
            bytes += size;
            i += Character.charCount(codePoint);
        }
        pending.add(text.substring(startIndex));
        if (start) handler.post(next);
    }

    private void drain() {
        String chunk = pending.poll();
        if (chunk == null) return;
        if (!pending.isEmpty()) handler.postDelayed(next, 15);
        sink.send(chunk);
    }

    void clear() {
        handler.removeCallbacks(next);
        pending.clear();
    }
}
