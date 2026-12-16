package com.limelight.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.widget.TextView;
import com.limelight.Game;
import com.limelight.R;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

/** Apollo provides display hotkeys but no current monitor. Track the next request only. */
public final class ArrowMonitorCycle {
    private final SharedPreferences preferences;
    private final String pc;
    private final List<Integer> numbers=new ArrayList<>();
    private int next;
    public ArrowMonitorCycle(Context context,Intent intent){
        preferences=context.getSharedPreferences("arrow_monitor_choices",Context.MODE_PRIVATE);
        String id=intent==null?null:intent.getStringExtra(Game.EXTRA_PC_UUID);
        if(TextUtils.isEmpty(id) && intent!=null)id=intent.getStringExtra(Game.EXTRA_HOST);
        pc=TextUtils.isEmpty(id)?null:UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8)).toString();
        if(pc!=null){
            for(String i:preferences.getString(pc,"").split(",")){
                if(i.matches("[1-9]|1[0-2]") && !numbers.contains(Integer.valueOf(i)))numbers.add(Integer.valueOf(i));
            }
        }
        if(numbers.size()<2){numbers.clear();numbers.add(2);numbers.add(1);}
        int target=pc==null?0:preferences.getInt(pc+"_next",0);
        next=numbers.contains(target)?target:numbers.get(0);
    }
    public int next(){return next;}
    public String order(){return TextUtils.join(" → ",numbers);}
    public void requested(int number){
        next=numbers.get((numbers.indexOf(number)+1)%numbers.size());
        if(pc!=null)preferences.edit().putInt(pc+"_next",next).apply();
    }
    void save(List<Integer> selection){
        List<Integer> valid=new ArrayList<>();
        for(int i:selection){
            if(i<1||i>12||valid.contains(i))throw new IllegalArgumentException("Invalid monitor number");
            valid.add(i);
        }
        if(valid.size()<2)throw new IllegalArgumentException("Select at least two monitors");
        numbers.clear();numbers.addAll(valid);
        next=numbers.get(0);
        if(pc!=null)preferences.edit().putString(pc,TextUtils.join(",",numbers)).putInt(pc+"_next",next).apply();
    }
    public AlertDialog configure(Activity activity,Runnable updated){
        List<Integer> selection=new ArrayList<>(numbers);
        CharSequence[] names=new CharSequence[12];
        boolean[] on=new boolean[12];
        for(int i=0;i<12;i++){
            names[i]=activity.getString(R.string.arrow_monitor_number,i+1);
            on[i]=selection.contains(i+1);
        }
        TextView title=new TextView(activity);
        float dp=activity.getResources().getDisplayMetrics().density;
        title.setPadding(Math.round(22*dp),Math.round(16*dp),Math.round(22*dp),Math.round(8*dp));
        title.setTextSize(15);
        Runnable caption=()->title.setText(activity.getString(R.string.ar_cycle_help,TextUtils.join(" → ",selection)));
        caption.run();
        AlertDialog dialog=new AlertDialog.Builder(activity)
            .setCustomTitle(title)
            .setMultiChoiceItems(names,on,(d,which,selected)->{
                if(selected)selection.add(which+1);else selection.remove(Integer.valueOf(which+1));
                ((AlertDialog)d).getButton(-1).setEnabled(selection.size()>=2);
                caption.run();
            })
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(R.string.ar_apply,(d,w)->{save(selection);updated.run();}).show();
        return dialog;
    }
}
