package com.limelight.ui;

import android.app.Activity;
import com.limelight.R;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.text.InputFilter;
import android.widget.*;
import com.limelight.preferences.PreferenceConfiguration;
import org.json.JSONException;
import org.json.JSONObject;

/** The profile picker is also available outside a stream for document transfers. */
public final class ArrowProfileMenu extends ArrowStyle {
    interface Files {void read();void write(String id);void edit();}
    private final ArrowProfiles store;
    private final Runnable change;
    private final Files files;
    private AlertDialog picker;
    private Runnable done=()->{};
    public void show(Runnable done){this.done=done;show();}
    public void dismiss(){if(picker!=null)picker.dismiss();}

    public ArrowProfileMenu(Activity context,Runnable change){this(context,change,null);}
    ArrowProfileMenu(Activity context,Runnable change,Files files){
        super(context);this.change=change;this.files=files;store=new ArrowProfiles(context);
    }
    private void iconStyle(ImageButton b,boolean selected){
        b.setBackground(target(selected?ACCENT:TILE,CONTROL));
        b.setColorFilter(selected?SURFACE:TEXT);
        b.setSelected(selected);
    }
    public void show(){
        LinearLayout content=layout(true);
        content.addView(text(files==null?"Tap a profile to switch. The star marks your startup profile.":
                "Tap to select a profile for export. Choose Edit to set the startup profile marked with a star.",14,MUTED));
        for(String id:store.ids()){
            LinearLayout row=layout(false);
            boolean active=store.active().equals(id);
            boolean startup=store.startup().equals(id);
            int ink=active?INK:ACCENT;
            Button name=row(ArrowProfiles.ICONS[store.iconIndex(id)],store.name(id)+(active?"  ·  "+a.getString(R.string.ar_profile_in_use):""),()->{
                store.activate(id);picker.dismiss();change.run();
                if(files!=null)show();else done.run();
            });
            style(name,active);
            name.setCompoundDrawablesRelative(symbol(ArrowProfiles.ICONS[store.iconIndex(id)],ink),null,
                    startup?symbol(R.drawable.ar_star,ink):null,null);
            name.setContentDescription("Use "+store.name(id)+(active?", in use":"")+(startup?", startup profile":""));
            row.addView(name,flex());
            Button edit=button("Edit",()->details(id));edit.setMinHeight(dp(48));edit.setMinimumHeight(dp(48));edit.setContentDescription("Edit "+store.name(id));
            add(row,edit);content.addView(row);
        }
        Button create=row(R.drawable.ar_plus,"New profile",()->details(null));
        add(content,create);
        if(files!=null){
            Button layout=row(R.drawable.ar_edit,a.getString(R.string.ar_edit_layout,store.name(store.active())),files::edit);
            layout.setTag("edit.layout");
            add(content,layout);
            add(content,row(R.drawable.ar_clipboard_down,"Import JSON",files::read));
            add(content,row(R.drawable.ar_clipboard_up,"Export  ·  "+store.name(store.active()),()->files.write(store.active())));
        } else content.addView(text("For JSON import and export, open Arrow settings from the PC list and choose Profiles → Control profiles.",13,MUTED));
        picker=new AlertDialog.Builder(a).setTitle("Control profiles").setView(scroll(content)).setPositiveButton("Done",null).show();
        Runnable exit=files==null?done:a::finish;
        picker.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{picker.dismiss();exit.run();});
        picker.setOnCancelListener(d->exit.run());
    }
    private void refresh(){
        picker.dismiss();change.run();
        if(!a.isFinishing())show();
    }
    private void error(Exception e){
        Toast.makeText(a,e.getMessage()==null?"Could not save profile":e.getMessage(),Toast.LENGTH_LONG).show();
    }
    void importCopy(JSONObject copy,boolean importing){
        LinearLayout body=layout(true);
        EditText name=new EditText(a);name.setSingleLine(true);name.setTextColor(TEXT);name.setHint("Name");
        String base=copy.optString("name","Profile");
        String suffix=importing?" imported":" copy";
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(44)});
        name.setText(base.substring(0,Math.min(base.length(),44-suffix.length()))+suffix);
        name.setSelectAllOnFocus(true);body.addView(name);
        body.addView(text("A new profile keeps the current one intact. Review keyboard shortcuts before using a shared profile.",14,MUTED));
        AlertDialog d=new AlertDialog.Builder(a).setTitle(importing?"Import profile":"Duplicate profile")
                .setView(scroll(body)).setPositiveButton("Create",null).setNegativeButton("Cancel",null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                String id=store.copyIn(copy,name.getText().toString());
                if(!importing)store.activate(id);
                d.dismiss();refresh();
            }catch(JSONException|IllegalArgumentException e){error(e);}
        });
    }
    private void details(String id){
        boolean creating=id==null;
        LinearLayout body=layout(true);
        SharedPreferences settings=creating?null:store.controls(id);
        EditText name=new EditText(a);name.setTextColor(TEXT);name.setHintTextColor(MUTED);name.setSingleLine(true);
        name.setHint("Profile name");name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(44)});
        if(!creating)name.setText(store.name(id));body.addView(name);
        int[] icon={creating?0:store.iconIndex(id)};
        LinearLayout icons=layout(false);ImageButton[] buttons=new ImageButton[ArrowProfiles.ICONS.length];
        for(int i=0;i<buttons.length;i++){
            int n=i;
            buttons[i]=new ImageButton(a);
            buttons[i].setTag("symbol-"+i);
            buttons[i].setImageResource(ArrowProfiles.ICONS[i]);
            buttons[i].setMinimumWidth(dp(48));
            buttons[i].setMinimumHeight(dp(48));
            buttons[i].setOnClickListener(v->{
                iconStyle(buttons[icon[0]],false);icon[0]=n;iconStyle(buttons[n],true);
            });
            buttons[i].setContentDescription(new String[]{"Gamepad","Arrow","Car","Arcade","Desktop","Star","Rocket","Race","Dice","Couch"}[i]);
            iconStyle(buttons[i],i==icon[0]);add(icons,buttons[i]);
        }
        body.addView(strip(icons));
        body.addView(section(creating?"Starting layout":"Layout"));
        boolean xbox=creating||settings.getBoolean("xbox_preset",false);
        RadioGroup templates=new RadioGroup(a);
        RadioButton classic=new RadioButton(a),handheld=new RadioButton(a);
        for(RadioButton b:new RadioButton[]{handheld,classic}){
            b.setId(android.view.View.generateViewId());b.setTextColor(TEXT);
            b.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));templates.addView(b);
        }
        classic.setText("Classic overlay");handheld.setText("Xbox handheld  ·  Video above controls");
        templates.check(xbox?handheld.getId():classic.getId());body.addView(templates);
        TextView split=text("",14,MUTED);body.addView(split);
        SeekBar percent=new SeekBar(a);percent.setMax(25);percent.setProgress(creating?10:settings.getInt("video_percent",50)-40);
        percent.setContentDescription("Video percentage");body.addView(percent);
        Runnable label=()->{split.setText("Video space  ·  "+(40+percent.getProgress())+"%");
            percent.setEnabled(handheld.isChecked());spoken(percent,(40+percent.getProgress())+"%");split.setAlpha(handheld.isChecked()?1:FADED);};
        templates.setOnCheckedChangeListener((group,checked)->label.run());
        percent.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int p,boolean user){label.run();}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });label.run();
        CheckBox enabled=check("Show on-screen gamepad",creating||settings.getBoolean("pad_enabled",PreferenceConfiguration.readPreferences(a).onscreenController));
        CheckBox startup=check("Use at stream start",!creating&&id.equals(store.startup()));
        // The same star as in the list.
        startup.setCompoundDrawablesRelative(null,null,symbol(R.drawable.ar_star,ACCENT),null);
        startup.setCompoundDrawablePadding(dp(8));
        if(startup.isChecked())startup.setEnabled(false);
        body.addView(enabled);body.addView(startup);
        Button duplicate=button("Duplicate profile",()->{}),remove=button("Delete profile",()->{});
        if(!creating){add(body,duplicate);if(store.ids().size()>1){danger(remove);add(body,remove);}}
        AlertDialog d=new AlertDialog.Builder(a).setTitle(creating?"New profile":a.getString(R.string.ar_edit_label,store.name(id)))
                .setView(scroll(body)).setPositiveButton(creating?"Create & use":"Save",null).setNegativeButton("Cancel",null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                String target=id;
                if(creating)target=store.create(name.getText().toString(),icon[0],handheld.isChecked());
                else store.rename(id,name.getText().toString(),icon[0]);
                store.controls(target).edit().putBoolean("xbox_preset",handheld.isChecked())
                    .putInt("video_percent",percent.getProgress()+40).putBoolean("pad_enabled",enabled.isChecked()).apply();
                if(startup.isChecked())store.setStartup(target);
                if(creating)store.activate(target);
                d.dismiss();refresh();
            }catch(IllegalArgumentException e){name.setError(e.getMessage());}
        });
        duplicate.setOnClickListener(v->{
            try {JSONObject copy=store.export(id);d.dismiss();importCopy(copy,false);}
            catch(JSONException|IllegalArgumentException e){error(e);}
        });
        remove.setOnClickListener(v->ArrowConfirm.danger(new AlertDialog.Builder(a).setTitle("Delete "+store.name(id)+"?")
                .setMessage("This removes its saved controls and shortcuts.")
                .setPositiveButton("Delete",(dlg,which)->{store.delete(id);d.dismiss();refresh();})
                .setNegativeButton("Cancel",null).show()));
    }
}
