package com.limelight.ui;

import android.os.Handler;
import android.os.Looper;
import com.limelight.binding.input.KeyboardTranslator;
import com.limelight.nvstream.input.KeyboardPacket;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.Map;

/** One main-thread key state for the toolbar and both touch surfaces. */
public final class ArrowKeySender {
    public interface Sink {void send(short key,byte direction,byte modifiers);}
    private final Sink sink;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrayDeque<short[]> queued=new ArrayDeque<>();
    private final Map<Object,short[]> held=new LinkedHashMap<>();
    private final Map<Short,Integer> counts=new HashMap<>();
    private final Object pulse=new Object();
    private byte modifiers;
    private final Runnable releaseNext=()->{release(pulse);startNext();};

    public ArrowKeySender(Sink sink) {this.sink=sink;}

    // A single release must never cancel a modifier still in use on the other screen.
    void press(Object owner,short[] keys) {
        if (keys.length==0 || held.containsKey(owner)) return;
        held.put(owner,keys.clone());
        for(short key:keys) {
            Integer previous=counts.get(key);
            counts.put(key,previous==null?1:previous+1);
            if(previous!=null)continue;
            sink.send(key,KeyboardPacket.KEY_DOWN,modifiers);
            modifiers|=KeyboardTranslator.getModifier(key);
        }
    }
    void release(Object owner) {
        short[] keys=held.remove(owner);
        if(keys==null)return;
        for(int i=keys.length-1;i>=0;i--) {
            short key=keys[i];
            int count=counts.get(key);
            if(count>1){counts.put(key,count-1);continue;}
            counts.remove(key);
            modifiers&=(byte)~KeyboardTranslator.getModifier(key);
            sink.send(key,KeyboardPacket.KEY_UP,modifiers);
        }
    }
    public void tap(short[] keys) {
        if(keys.length==0||queued.size()>=16)return;
        queued.add(keys.clone());
        if(!held.containsKey(pulse))startNext();
    }
    private void startNext() {
        if(queued.isEmpty())return;
        press(pulse,queued.removeFirst());
        handler.postDelayed(releaseNext,35);
    }
    public void releaseAll() {
        handler.removeCallbacks(releaseNext);
        queued.clear();
        Object[] owners=held.keySet().toArray();
        for(int i=owners.length-1;i>=0;i--)release(owners[i]);
    }
}
