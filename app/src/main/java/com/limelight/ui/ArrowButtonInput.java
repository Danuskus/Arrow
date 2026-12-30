package com.limelight.ui;

import android.os.Handler;
import android.os.Looper;
import androidx.core.util.Consumer;
import com.limelight.ui.ArrowCoverLayout.Pad;
import com.limelight.ui.ArrowCoverLayout.Mode;

/** Per-surface edge detector. Touch contacts, latched buttons and output bits are independent. */
final class ArrowButtonInput {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrowKeySender keys;
    private final Consumer<ArrowShortcut> tap;
    private final Runnable changed;
    private final Pad[] pads;
    private final Runnable[] releases;
    private int contacts,active;

    ArrowButtonInput(Pad[] pads,ArrowKeySender keys,Consumer<ArrowShortcut> tap,Runnable changed){
        this.pads=pads;
        this.keys=keys;
        this.tap=tap;
        this.changed=changed;
        releases=new Runnable[pads.length];
        for(int i=0;i<pads.length;i++){
            int n=i;
            releases[i]=()->{set(n,false);changed.run();};
        }
    }
    boolean active(int n){return (active & (1<<n))!=0;}
    java.util.List<String> held(){
        java.util.List<String> names=new java.util.ArrayList<>();
        for(int i=0;i<pads.length;i++)if(active(i))names.add(pads[i].label());
        return names;
    }
    int mask(){
        int result=0;
        for(int i=0;i<pads.length;i++)
            if(active(i) && pads[i].shortcut==null)result|=pads[i].key.mask();
        return result;
    }
    void touch(int n,boolean down){
        int bit=1<<n;
        if(((contacts&bit)!=0)==down)return;
        Pad p=pads[n];
        contacts=down?contacts|bit:contacts&~bit;
        if(!p.enabled())return;
        switch(p.mode()){
            case HOLD:set(n,down);break;
            case TOGGLE:if(down)set(n,!active(n));break;
            case TAP:
                if(down){
                    if(p.shortcut!=null)tap.accept(p.shortcut);
                    handler.removeCallbacks(releases[n]);
                    if(active(n) && p.shortcut==null){set(n,false);changed.run();}
                    set(n,true);
                    handler.postDelayed(releases[n],55);
                }
                break;
        }
    }
    private void set(int n,boolean pressed){
        if(active(n)==pressed)return;
        active=pressed?active|(1<<n):active&~(1<<n);
        Pad p=pads[n];
        if(p.shortcut!=null && keys!=null && p.mode()!=Mode.TAP){
            if(pressed)keys.press(p,p.shortcut.keys());else keys.release(p);
        }
    }
    void clear(){
        handler.removeCallbacksAndMessages(null);
        contacts=0;
        for(int i=0;i<pads.length;i++)set(i,false);
    }
}
