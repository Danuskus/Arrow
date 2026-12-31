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
    private AlertDialog picker,form;
    private Screens window;
    private Runnable customize=()->{};
    private Runnable done=()->{};
    public void show(Runnable done){this.done=done;show();}
    public void dismiss(){if(form!=null)form.dismiss();if(picker!=null)picker.dismiss();}

    public ArrowProfileMenu(Activity context,Runnable change){this(context,change,null);}
    ArrowProfileMenu(Activity context,Runnable change,Files files){
        super(context);this.change=change;this.files=files;store=new ArrowProfiles(context);
        window=(split,percent)->StreamShape.screen(a,split,percent);
    }
    /** During play the pictures show the stream's own window, and a Custom profile opens the editor over it. */
    public ArrowProfileMenu during(Screens screens,Runnable customize){
        window=screens;this.customize=customize;
        return this;
    }
    /** The window a stream has, with the video above the controls or not. */
    public interface Screens {ArrowPlayLayout.Screen screen(boolean split,int percent);}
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
        Button create=row(R.drawable.ar_plus,"New profile",this::create);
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
    /** The profile's name, and its icon as a row of buttons. */
    private EditText nameField(String value){
        EditText name=new EditText(a);name.setTextColor(TEXT);name.setHintTextColor(MUTED);name.setSingleLine(true);
        name.setHint("Profile name");name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(44)});
        name.setText(value);
        return name;
    }
    private HorizontalScrollView iconPicker(int[] icon){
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
        return strip(icons);
    }
    private SeekBar videoSpace(int percent,Runnable moved){
        SeekBar bar=new SeekBar(a);bar.setMax(25);bar.setProgress(percent-40);
        bar.setContentDescription("Video percentage");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean user){moved.run();}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        return bar;
    }
    private CheckBox startupBox(boolean on){
        CheckBox startup=check("Use at stream start",on);
        // The same star as in the list.
        startup.setCompoundDrawablesRelative(null,null,symbol(R.drawable.ar_star,ACCENT),null);
        startup.setCompoundDrawablePadding(dp(8));
        return startup;
    }
    private static void reject(EditText name,Exception e){
        name.setError(e.getMessage());
        // It may be scrolled away.
        name.requestFocus();
    }
    /** Everything stays in this window until Create & use. */
    private void create(){
        LinearLayout body=layout(true);
        EditText name=nameField("");body.addView(name);
        int[] icon={0};body.addView(iconPicker(icon));
        body.addView(section(a.getString(R.string.ar_start_title)));
        Runnable[] update={()->{}};
        ArrowStartChooser starts=new ArrowStartChooser(a).show(window,()->update[0].run());
        body.addView(starts);
        TextView note=text("",14,MUTED);note.setTag("start.note");body.addView(note);
        LinearLayout bases=layout(false);bases.setTag("start.bases");
        ArrowStart[] base={ArrowStart.HANDHELD};
        ArrowStart[] offered={ArrowStart.HANDHELD,ArrowStart.FULLSCREEN};
        Button[] choices=new Button[offered.length];
        for(int i=0;i<offered.length;i++){
            ArrowStart from=offered[i];
            choices[i]=button(a.getString(from.title),()->{base[0]=from;update[0].run();});
            choices[i].setTag("base."+from.name());add(bases,choices[i]);
        }
        body.addView(strip(bases));
        TextView split=text("",14,MUTED);body.addView(split);
        SeekBar percent=videoSpace(50,()->update[0].run());percent.setTag("start.video");body.addView(percent);
        CheckBox startup=startupBox(false);body.addView(startup);
        update[0]=()->{
            ArrowStart start=starts.chosen;
            int share=40+percent.getProgress();
            starts.show(base[0],share);
            boolean custom=start==ArrowStart.CUSTOM;
            note.setText(custom?R.string.ar_start_custom_note:R.string.ar_start_desktop_note);
            note.setVisibility(custom||start==ArrowStart.DESKTOP?android.view.View.VISIBLE:android.view.View.GONE);
            ((android.view.View)bases.getParent()).setVisibility(custom?android.view.View.VISIBLE:android.view.View.GONE);
            for(int i=0;i<offered.length;i++)style(choices[i],offered[i]==base[0]);
            int adjustable=start.split(base[0])?android.view.View.VISIBLE:android.view.View.GONE;
            split.setVisibility(adjustable);percent.setVisibility(adjustable);
            split.setText(a.getString(R.string.ar_video_space,share));spoken(percent,share+"%");
        };
        update[0].run();
        form=new AlertDialog.Builder(a).setTitle("New profile").setView(scroll(body))
                .setPositiveButton("Create & use",null).setNegativeButton("Cancel",null).show();
        AlertDialog d=form;
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                store.createAndUse(name.getText().toString(),icon[0],starts.chosen,base[0],40+percent.getProgress(),startup.isChecked());
            }catch(IllegalArgumentException e){reject(name,e);return;}
            d.dismiss();
            if(starts.chosen==ArrowStart.CUSTOM)tailor();else refresh();
        });
    }
    /** Continues a Custom profile in the usual editor. It exists by now, so leaving the editor keeps it. */
    private void tailor(){
        if(files!=null){refresh();files.edit();return;}
        picker.dismiss();change.run();done.run();
        customize.run();
    }
    private void details(String id){
        LinearLayout body=layout(true);
        SharedPreferences settings=store.controls(id);
        EditText name=nameField(store.name(id));body.addView(name);
        int[] icon={store.iconIndex(id)};body.addView(iconPicker(icon));
        body.addView(section("Layout"));
        boolean xbox=settings.getBoolean("xbox_preset",false);
        RadioGroup templates=new RadioGroup(a);
        RadioButton classic=new RadioButton(a),handheld=new RadioButton(a);
        for(RadioButton b:new RadioButton[]{handheld,classic}){
            b.setId(android.view.View.generateViewId());b.setTextColor(TEXT);
            b.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));templates.addView(b);
        }
        classic.setText("Classic overlay");handheld.setText("Xbox handheld  ·  Video above controls");
        templates.check(xbox?handheld.getId():classic.getId());body.addView(templates);
        TextView split=text("",14,MUTED);body.addView(split);
        Runnable[] label={()->{}};
        SeekBar percent=videoSpace(settings.getInt("video_percent",50),()->label[0].run());body.addView(percent);
        label[0]=()->{split.setText(a.getString(R.string.ar_video_space,40+percent.getProgress()));
            percent.setEnabled(handheld.isChecked());spoken(percent,(40+percent.getProgress())+"%");split.setAlpha(handheld.isChecked()?1:FADED);};
        templates.setOnCheckedChangeListener((group,checked)->label[0].run());
        label[0].run();
        CheckBox enabled=check("Show on-screen gamepad",settings.getBoolean("pad_enabled",PreferenceConfiguration.readPreferences(a).onscreenController));
        CheckBox startup=startupBox(id.equals(store.startup()));
        if(startup.isChecked())startup.setEnabled(false);
        body.addView(enabled);body.addView(startup);
        Button duplicate=button("Duplicate profile",()->{}),remove=button("Delete profile",()->{});
        add(body,duplicate);if(store.ids().size()>1){danger(remove);add(body,remove);}
        form=new AlertDialog.Builder(a).setTitle(a.getString(R.string.ar_edit_label,store.name(id)))
                .setView(scroll(body)).setPositiveButton("Save",null).setNegativeButton("Cancel",null).show();
        AlertDialog d=form;
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                store.rename(id,name.getText().toString(),icon[0]);
                store.controls(id).edit().putBoolean("xbox_preset",handheld.isChecked())
                    .putInt("video_percent",percent.getProgress()+40).putBoolean("pad_enabled",enabled.isChecked()).apply();
                if(startup.isChecked())store.setStartup(id);
                d.dismiss();refresh();
            }catch(IllegalArgumentException e){reject(name,e);}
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
